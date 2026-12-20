// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright © 2026 ernestomicco2026-cell e gli autori dei contributi
package com.mg4.radio;

import android.content.Context;
import android.util.Base64;

import org.json.JSONObject;

import java.io.ByteArrayOutputStream;
import java.io.File;
import java.io.FileInputStream;
import java.io.FileOutputStream;
import java.io.InputStream;
import java.io.OutputStream;
import java.net.HttpURLConnection;
import java.net.URL;
import java.text.SimpleDateFormat;
import java.util.Arrays;
import java.util.Date;
import java.util.Locale;

/**
 * Invio della diagnostica nel repository privato dei log:
 *   RADIO-<modello>/<codice installazione>/<aaaa-mm-gg>/<hh-mm-ss>-<motivo>.txt   (UNK00 se il modello non è riconosciuto)
 * Il ponte deve accettare le cartelle RADIO-SWI68, RADIO-SWI69, RADIO-SWI132, RADIO-SWI133 e RADIO-UNK00 (le aggiunge
 * Ernesto): finché non le accetta l'invio risponde con un errore e il file resta in coda; gli invii automatici sono al
 * massimo uno al giorno ({@link #daily}), niente invii a raffica.
 * Come MG4 Launcher 1.0.7 i log passano dal ponte Cloudflare (Worker "mg4-log-ponte"), che imita l'API "contents" di
 * GitHub: nell'app non c'è nessun token GitHub. Chiave e indirizzo del ponte non sono nel codice: build.sh genera
 * LogConfig da tools/log-token.txt e tools/log-relay.txt (esclusi da git).
 * Esiti: 201 inviato, 422 già presente (= inviato), 401/403 chiave rifiutata, 413 troppo grande (tolto dalla coda),
 * altro: resta in coda (al massimo 20) e parte con l'invio successivo.
 */
public final class LogSend {
    private static final String REPO = "ernestomicco2026-cell/mg4-launcher-logs";
    private static final int MAX_QUEUE = 20;

    private LogSend() {
    }

    public static boolean configured() {
        return LogConfig.token().length() > 10 && LogConfig.relay().startsWith("https://");
    }

    /** Errore HTTP del ponte, con il codice. */
    static final class RelayError extends Exception {
        private static final long serialVersionUID = 1L;
        final int code;

        RelayError(int code) {
            super("HTTP " + code);
            this.code = code;
        }
    }

    /** Invia la diagnostica attuale (in un thread a parte). done riceve "ok" o l'errore; può essere null. */
    /**
     * Il ponte dei log non accetta ancora le cartelle RADIO- (prompt della fase 2): se rifiuta la cartella, gli invii
     * automatici si fermano fino al giorno dopo e la riga nel log è una sola al giorno; niente coda (niente raffiche).
     * Gli invii automatici sono comunque al massimo uno ogni 10 minuti. "Invia" dalle impostazioni prova sempre.
     */
    private static final long AUTO_GAP_MS = 10 * 60_000L;
    private static volatile long lastAuto = -AUTO_GAP_MS;

    private static android.content.SharedPreferences sp(Context c) {
        return c.createDeviceProtectedStorageContext().getSharedPreferences("mg4radio_log", Context.MODE_PRIVATE);
    }

    private static String today() {
        return new SimpleDateFormat("yyyy-MM-dd", Locale.US).format(new Date());
    }

    /** 0.1.1: un invio alla volta; "Invia" ignora i tocchi per 30 s dopo l'invio (i tocchi ripetuti mandavano 3 log uguali). */
    private static volatile boolean sending;
    private static volatile long manualAt = -60_000;
    private static volatile long sentSeq;
    private static volatile String lastResult = "";
    static final long MANUAL_GAP_MS = 30_000;

    /** "Invia" appena usato (per 30 s il pulsante dice "Inviato"). */
    static boolean recentlySent() {
        return sending || android.os.SystemClock.elapsedRealtime() - manualAt < MANUAL_GAP_MS;
    }

    static String stateLine() {
        return lastResult.isEmpty() ? "… nessun invio in questa accensione" : lastResult.startsWith("ok") ? "✓ " + lastResult : "✗ " + lastResult;
    }

    public static void send(Context c, String why, java.util.function.Consumer<String> done) {
        Context ctx = c.getApplicationContext();
        if ("a-mano".equals(why)) {
            if (recentlySent()) {
                Store.event(ctx, "log: tocco ripetuto su Invia ignorato");
                if (done != null) done.accept("già inviato");
                return;
            }
            manualAt = android.os.SystemClock.elapsedRealtime();
        }
        boolean auto = !"a-mano".equals(why) && !"controllo".equals(why);   // i due invii chiesti a mano partono sempre
        if (auto) {
            String skip = null;
            if (today().equals(sp(ctx).getString("rifiutoGiorno", ""))) skip = "ponte: cartella " + Model.logFolder(ctx)
                    + " non ancora accettata, riprovo domani";
            else if (android.os.SystemClock.elapsedRealtime() - lastAuto < AUTO_GAP_MS) skip = "invio automatico rinviato (uno ogni 10 minuti)";
            if (skip != null) {
                if (done != null) done.accept(skip);
                return;
            }
            lastAuto = android.os.SystemClock.elapsedRealtime();
        }
        boolean shortLog = "a-mano".equals(why) || "giornaliero".equals(why);
        long upTo = Store.lastSeq();
        String text = Store.text(ctx, shortLog ? sentSeq : 0);
        boolean manual = "a-mano".equals(why);
        if (manual) sending = true;   // solo l'invio a mano blocca il pulsante
        new Thread(() -> {
            String r;
            if (!configured()) r = "invio log non configurato in questa versione";
            else {
                String day = new SimpleDateFormat("yyyy-MM-dd", Locale.US).format(new Date());
                String time = new SimpleDateFormat("HH-mm-ss", Locale.US).format(new Date());
                String path = Model.logFolder(ctx) + "/" + Store.installId(ctx) + "/" + day + "/" + time + "-" + why + ".txt";
                byte[] data;
                try {
                    data = text.getBytes("UTF-8");
                } catch (Exception e) {
                    data = text.getBytes();
                }
                try {
                    put(path, data);
                    r = "ok";
                    flush(ctx);
                } catch (RelayError e) {
                    if (e.code == 413) r = "troppo grande per il ponte: non inviato";
                    else if (e.code == 403 || e.code == 404) {
                        // cartella non accettata dal ponte (RADIO- non ancora aggiunta): una riga al giorno, nessuna coda
                        r = "ponte: cartella " + Model.logFolder(ctx) + " non accettata (HTTP " + e.code + "), riprovo domani";
                        if (!today().equals(sp(ctx).getString("rifiutoGiorno", ""))) {
                            sp(ctx).edit().putString("rifiutoGiorno", today()).apply();
                            Store.event(ctx, r);
                        }
                    } else {
                        r = (e.code == 401 ? "chiave del ponte rifiutata" : "non inviato (" + e.getMessage() + ")")
                                + ", riprovo al prossimo invio";
                        enqueue(ctx, path, data);
                    }
                } catch (Exception e) {
                    r = "non inviato (" + e.getMessage() + "), riprovo al prossimo invio";
                    enqueue(ctx, path, data);
                }
            }
            if ("ok".equals(r)) sentSeq = Math.max(sentSeq, upTo);
            lastResult = r + " · " + why + " alle " + new SimpleDateFormat("HH:mm:ss", Locale.US).format(new Date());
            if (manual) {
                sending = false;
                manualAt = android.os.SystemClock.elapsedRealtime();   // i 30 s partono dalla fine dell'invio
            }
            android.util.Log.i("MG4Radio", "log: " + r);
            if (done != null) done.accept(r);
        }, "mg4-radio-log").start();
    }

    /** Invio automatico: al massimo uno al giorno (dal Guardiano, ogni minuto si controlla). */
    static void daily(Context c) {
        String day = new SimpleDateFormat("yyyy-MM-dd", Locale.US).format(new Date());
        if (day.equals(Store.autoLogDay(c))) return;
        if (android.os.SystemClock.elapsedRealtime() < 5 * 60_000L) return;   // dopo 5 minuti dall'avvio
        Store.setAutoLogDay(c, day);
        send(c, "giornaliero", null);
    }

    private static File queueDir(Context c) {
        File d = new File(c.createDeviceProtectedStorageContext().getFilesDir(), "log-coda");
        //noinspection ResultOfMethodCallIgnored
        d.mkdirs();
        return d;
    }

    private static void enqueue(Context c, String path, byte[] data) {
        File dir = queueDir(c);
        File[] old = dir.listFiles();
        if (old != null && old.length >= MAX_QUEUE) {
            Arrays.sort(old, (a, b) -> a.getName().compareTo(b.getName()));
            for (int i = 0; i <= old.length - MAX_QUEUE; i++) //noinspection ResultOfMethodCallIgnored
                old[i].delete();
        }
        try (OutputStream o = new FileOutputStream(new File(dir, path.replace('/', '~')))) {
            o.write(data);
        } catch (Exception ignored) {
        }
    }

    private static void flush(Context c) {
        File[] files = queueDir(c).listFiles();
        if (files == null) return;
        Arrays.sort(files, (a, b) -> a.getName().compareTo(b.getName()));
        for (File f : files) {
            try {
                put(f.getName().replace('~', '/'), readAll(new FileInputStream(f)));
                //noinspection ResultOfMethodCallIgnored
                f.delete();
            } catch (RelayError e) {
                if (e.code != 413) return;
                //noinspection ResultOfMethodCallIgnored
                f.delete();   // troppo grande: non passerà mai
            } catch (Exception e) {
                return;
            }
        }
    }

    private static void put(String path, byte[] data) throws Exception {
        JSONObject body = new JSONObject();
        body.put("message", "log " + path);
        body.put("content", Base64.encodeToString(data, Base64.NO_WRAP));
        HttpURLConnection c = (HttpURLConnection) new URL(LogConfig.relay() + "/repos/" + REPO + "/contents/" + path).openConnection();
        c.setRequestMethod("PUT");
        c.setConnectTimeout(15000);
        c.setReadTimeout(30000);
        c.setDoOutput(true);
        c.setRequestProperty("Authorization", "Bearer " + LogConfig.token());
        c.setRequestProperty("Accept", "application/vnd.github+json");
        c.setRequestProperty("User-Agent", "MG4Radio");
        c.setRequestProperty("Content-Type", "application/json; charset=utf-8");
        try (OutputStream o = c.getOutputStream()) {
            o.write(body.toString().getBytes("UTF-8"));
        }
        int code = c.getResponseCode();
        c.disconnect();
        if (code == 422) return;   // già presente
        if (code != 200 && code != 201) throw new RelayError(code);
    }

    private static byte[] readAll(InputStream in) throws Exception {
        try (InputStream i = in) {
            ByteArrayOutputStream bo = new ByteArrayOutputStream();
            byte[] buf = new byte[16384];
            int n;
            while ((n = i.read(buf)) > 0) bo.write(buf, 0, n);
            return bo.toByteArray();
        }
    }
}
