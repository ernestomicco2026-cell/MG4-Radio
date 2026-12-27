// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright © 2026 ernestomicco2026-cell e gli autori dei contributi
package com.mg4.radio;

import android.app.PendingIntent;
import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;
import android.content.IntentFilter;
import android.content.pm.PackageInfo;
import android.content.pm.PackageInstaller;
import android.os.Handler;
import android.os.HandlerThread;
import android.os.Looper;

import org.json.JSONObject;

import java.io.ByteArrayOutputStream;
import java.io.File;
import java.io.FileInputStream;
import java.io.FileOutputStream;
import java.io.InputStream;
import java.io.OutputStream;
import java.net.HttpURLConnection;
import java.net.URL;

/**
 * Aggiornamenti di MG4 Radio, come MG4 Energia e i launcher: legge releases/latest.json del repository GitHub MG4-Radio
 * (un solo APK per tutti i modelli), scarica l'APK, controlla dimensione, SHA-256, pacchetto, versione e firma, e lo
 * installa con PackageInstaller (firma di piattaforma: nessuna conferma).
 * <p>
 * Regola di tutte le app MG4 (06/12): in Wi-Fi le nuove versioni si scaricano e installano da sole (con la schermata
 * chiusa e nessuna verifica in corso); con la connessione dati dell'auto prima si chiede l'ok, dicendo il peso e che
 * l'auto ha pochi MB di dati, anche per gli aggiornamenti obbligatori ("minima").
 */
final class Updater {
    private static final String REPO = "ernestomicco2026-cell/MG4-Radio";
    private static final String API = "https://api.github.com/repos/" + REPO + "/contents/";
    private static final String RAW = "https://raw.githubusercontent.com/" + REPO + "/main/";
    private static final String ACTION_RESULT = "com.mg4.radio.UPDATE_RESULT";

    static final class Release {
        /** minima (1.4.2): versione più vecchia ammessa; sotto si aggiorna da soli ad auto ferma (vedi Remote). */
        String version = "", notes = "", apk = "", sha256 = "", minima = "";
        long size;
        boolean newer;
    }

    interface Listener {
        /** Sul thread principale. busy = operazione in corso. */
        void status(String text, Release r, boolean busy);
    }

    private static Updater instance;
    private final Context ctx;
    private final Handler bg, main = new Handler(Looper.getMainLooper());
    private Listener listener;
    private volatile boolean busy;
    private String lastText = "";
    private Release last;

    static synchronized Updater get(Context c) {
        if (instance == null) instance = new Updater(c.getApplicationContext());
        return instance;
    }

    private Updater(Context c) {
        ctx = c;
        HandlerThread t = new HandlerThread("mg4-radio-update");
        t.start();
        bg = new Handler(t.getLooper());
    }

    void setListener(Listener l) {
        listener = l;
    }

    boolean busy() {
        return busy;
    }

    String lastText() {
        return lastText;
    }

    Release last() {
        return last;
    }

    private void status(String s, Release r, boolean b) {
        busy = b;
        lastText = s;
        main.post(() -> {
            if (listener != null) listener.status(s, r, b);
        });
    }

    // ---- controllo automatico --------------------------------------------------------------------------------------
    // Dal servizio di accessibilità (sempre attivo): primo controllo 2 minuti dopo, poi ogni 6 ore; anche all'apertura
    // della schermata se l'ultimo controllo è più vecchio di 6 ore.

    private static final long FIRST_MS = 2 * 60_000L, EVERY_MS = 6 * 3600_000L, RETRY_MS = 10 * 60_000L;
    private boolean autoStarted;
    private volatile long autoAt;
    private volatile String autoState = "non ancora controllato";
    /** La schermata è in primo piano (niente installazione automatica sotto gli occhi). */
    static volatile boolean screenOpen;
    /** Con la connessione dati: versione da proporre all'apertura (peso in MB). */
    volatile Release offer;
    /** Chiamato sul thread principale quando c'è una versione da proporre. */
    Runnable onNewer;

    synchronized void startAuto() {
        if (autoStarted) return;
        autoStarted = true;
        bg.postDelayed(new Runnable() {
            @Override
            public void run() {
                autoCheck();
                bg.postDelayed(this, EVERY_MS);
            }
        }, FIRST_MS);
    }

    /** All'apertura della schermata: controllo subito se l'ultimo è più vecchio di 6 ore. */
    void checkIfOld() {
        if (System.currentTimeMillis() - autoAt > EVERY_MS) bg.post(this::autoCheck);
    }

    static final String SKIP_PREFIX = "mg4_salta_";

    /** 0.1.9: chiave «Salta questa versione» scritta da MG4 Store (null se assente). */
    static String skipKey(Context c) {
        try {
            return android.provider.Settings.Global.getString(c.getContentResolver(), SKIP_PREFIX + c.getPackageName());
        } catch (Throwable e) {
            return null;
        }
    }

    String autoState() {
        return autoState;
    }

    /** Sul thread di sfondo. */
    private void autoCheck() {
        autoAt = System.currentTimeMillis();
        if (!Memoria.sbloccato(ctx)) {   // 0.1.8: lo scaricamento usa la cache dell'app (memoria cifrata)
            autoState = "controllo automatico rimandato: prima dello sblocco";
            return;
        }
        if (Officina.active(ctx)) {   // 0.1.7: in officina niente aggiornamenti automatici (riprende da solo alla scadenza)
            autoState = "controllo automatico sospeso: modalità officina fino al " + Officina.date(Officina.until(ctx));
            offer = null;
            return;
        }
        String when = new java.text.SimpleDateFormat("dd/MM HH:mm", java.util.Locale.US).format(new java.util.Date(autoAt));
        int net0 = Rete.kind(ctx);
        Diag.put("aggiornamento.rete", Rete.name(net0));
        if (net0 == Rete.NONE) {   // 0.1.1: senza rete niente richiesta e niente errore ripetuto
            autoState = "controllo alle " + when + " rinviato: senza rete";
            autoKind = EsitoAggiornamento.Tipo.SENZA_RETE;
            oncePerDay(EsitoAggiornamento.Tipo.SENZA_RETE);
            return;
        }
        try {
            Release r = latest();
            autoOk = true;
            autoKind = EsitoAggiornamento.Tipo.OK;
            lastOkWhen = when;
            String mine = BuildInfo.version(ctx);
            boolean forced = !r.minima.isEmpty() && compare(mine, r.minima) < 0;
            String base = "controllato alle " + when + " · installata " + mine + " · ultima " + (r.version.isEmpty() ? "-" : r.version)
                    + (r.minima.isEmpty() ? "" : " · minima " + r.minima);
            if (!r.newer || r.apk.isEmpty()) {
                autoState = base + " · aggiornata";
                offer = null;
                return;
            }
            if (!busy) last = r;
            String skip = skipKey(ctx);
            if (EsitoAggiornamento.saltata(skip, r.version, forced)) {   // 0.1.9: «Salta questa versione» dello Store
                autoState = base + " · versione " + r.version + " saltata in MG4 Store: niente installazione automatica né proposta";
                offer = null;
                return;
            }
            int net = Rete.kind(ctx);
            Diag.put("aggiornamento.rete", Rete.name(net) + " · nuova " + r.version + " (" + Rete.mb(r.size) + " MB) · "
                    + (net == Rete.WIFI ? "si installa da sola a schermata chiusa" : "si chiede prima, col peso"));
            if (net == Rete.WIFI) {
                if (screenOpen || Verifica.running() || busy) {
                    autoState = base + " · nuova versione in Wi-Fi: la installo a schermata chiusa (riprovo tra 10 minuti)";
                    bg.postDelayed(this::autoCheck, RETRY_MS);
                    return;
                }
                int tries = Store.forcedTries(ctx, r.version);
                if (tries >= 3) {
                    autoState = base + " · installazione automatica ferma dopo 3 tentativi: resta il pulsante in Impostazioni";
                    return;
                }
                Store.setForcedTries(ctx, r.version, tries + 1);
                autoState = base + " · Wi-Fi: installazione automatica (tentativo " + (tries + 1) + "/3)" + (forced ? " · obbligatoria" : "");
                Store.event(ctx, "aggiornamenti: " + autoState);
                main.post(() -> install(r));
                return;
            }
            // connessione dati dell'auto: si chiede prima, col peso (anche se obbligatoria)
            offer = r;
            autoState = base + " · nuova versione con la connessione dati: si chiede all'apertura (" + Rete.mb(r.size) + " MB)"
                    + (forced ? " · obbligatoria" : "");
            main.post(() -> {
                if (onNewer != null) onNewer.run();
            });
        } catch (Exception e) {
            // 0.1.5: la rete c'è ma internet no (nome non risolto, connessione rifiutata, tempo scaduto): niente ✗,
            // si riprova al prossimo controllo. ✗ solo per gli errori veri (server, file, firma, sha256).
            EsitoAggiornamento.Tipo t = EsitoAggiornamento.diErrore(e);
            autoKind = t;
            if (t == EsitoAggiornamento.Tipo.SENZA_INTERNET) {
                autoState = "controllo alle " + when + " rinviato: senza internet (" + msg(e) + ")";
            } else {
                autoOk = false;
                autoState = "controllo alle " + when + " non riuscito: " + msg(e);
            }
            oncePerDay(t);
        }
    }

    /** 0.1.5: esito dell'ultimo controllo automatico (null = non ancora fatto) e ora dell'ultimo riuscito. */
    volatile EsitoAggiornamento.Tipo autoKind;
    volatile String lastOkWhen;

    /** Ultimo controllo automatico riuscito (null = non ancora fatto). Per i Controlli. */
    volatile Boolean autoOk;

    /** Rete assente, internet assente o errore: nel log al massimo una riga al giorno per lo stesso motivo. */
    private void oncePerDay(EsitoAggiornamento.Tipo t) {
        String day = new java.text.SimpleDateFormat("yyyy-MM-dd", java.util.Locale.US).format(new java.util.Date(autoAt));
        EsitoAggiornamento.Giornaliera g = EsitoAggiornamento.Giornaliera.da(Store.updateErrorDay(ctx));
        if (g.registra(day, t)) {
            Store.setUpdateErrorDay(ctx, g.salva());
            Store.event(ctx, "aggiornamenti: " + autoState + " (per questo motivo la prossima riga domani)");
        }
    }

    /** Controlla se c'è una versione nuova. */
    void check() {
        if (busy) return;
        status(L.s(R.string.u_checking), null, true);
        bg.post(() -> {
            try {
                Diag.put("aggiornamento.rete", Rete.name(Rete.kind(ctx)) + " (controllo a mano)");
                Release r = latest();
                last = r;
                autoOk = true;
                autoAt = System.currentTimeMillis();
                if (r.apk.isEmpty()) status(L.s(R.string.u_none), r, false);
                else if (r.newer) status(L.f(R.string.u_available, r.version), r, false);
                else status(L.f(R.string.u_latest, BuildInfo.version(ctx)), r, false);
                Store.event(ctx, "aggiornamenti: ultima " + (r.version.isEmpty() ? "nessuna" : r.version) + (r.newer ? " (nuova)" : ""));
            } catch (Exception e) {
                status(L.f(R.string.u_check_failed, msg(e)), null, false);
                // 0.1.5: anche a mano, «senza internet» separato dagli errori veri
                boolean off = EsitoAggiornamento.diErrore(e) == EsitoAggiornamento.Tipo.SENZA_INTERNET;
                Store.event(ctx, "aggiornamenti: controllo a mano " + (off ? "rinviato: senza internet (" + msg(e) + ")" : "non riuscito " + e));
            }
        });
    }

    /** Scarica e installa la versione trovata. */
    void install(Release r) {
        if (busy || r == null || r.apk.isEmpty()) return;
        status(L.s(R.string.u_downloading), r, true);
        bg.post(() -> {
            File f = new File(ctx.getCacheDir(), "aggiornamento.apk");
            try {
                try {
                    download(RAW + r.apk, "application/octet-stream", f, r);
                    if (!good(f, r)) throw new Exception("file diverso");
                } catch (Exception first) {
                    Store.event(ctx, "aggiornamenti: download diretto non riuscito (" + first.getMessage() + "), provo l'API");
                    download(API + r.apk, "application/vnd.github.raw", f, r);
                }
                if (!good(f, r)) throw new Exception(L.s(R.string.u_bad_file));
                PackageInfo pi = ctx.getPackageManager().getPackageArchiveInfo(f.getPath(), 0);
                if (pi == null || !ctx.getPackageName().equals(pi.packageName)) throw new Exception(L.s(R.string.u_not_app));
                if (!sameSignature(f)) throw new Exception(L.s(R.string.u_bad_sign));   // 1.4.2
                status(L.f(R.string.u_installing, pi.versionName), r, true);
                Store.event(ctx, "aggiornamenti: installo " + pi.versionName);
                installApk(f);
            } catch (Exception e) {
                status(L.f(R.string.u_failed, msg(e)), r, false);
                Store.event(ctx, "aggiornamenti: non riuscito " + e);
                //noinspection ResultOfMethodCallIgnored
                f.delete();
            }
        });
    }

    private static boolean good(File f, Release r) {
        if (f.length() < 1024) return false;
        if (r.size > 0 && f.length() != r.size) return false;
        return !r.sha256.isEmpty() && r.sha256.equalsIgnoreCase(sha256(f));   // 0.1.1: SHA-256 sempre obbligatorio
    }

    static String sha256(File f) {
        try (InputStream in = new FileInputStream(f)) {
            java.security.MessageDigest md = java.security.MessageDigest.getInstance("SHA-256");
            byte[] buf = new byte[65536];
            int n;
            while ((n = in.read(buf)) > 0) md.update(buf, 0, n);
            StringBuilder sb = new StringBuilder();
            for (byte x : md.digest()) sb.append(String.format(java.util.Locale.ROOT, "%02x", x));
            return sb.toString();
        } catch (Throwable e) {
            return "";
        }
    }

    private static String msg(Exception e) {
        return e.getMessage() == null ? e.getClass().getSimpleName() : e.getMessage();
    }

    private Release latest() throws Exception {
        String json;
        try {
            json = text(API + "releases/latest.json", "application/vnd.github.raw");
        } catch (Exception e) {
            json = text(RAW + "releases/latest.json", "application/json");
        }
        // latest.json come i launcher: campi alla radice (version, apk, size, sha256, notes)
        String bad = EsitoAggiornamento.rispostaSbagliata(200, json);   // 0.1.5: file sbagliato = errore vero
        if (bad != null) throw new Exception(bad);
        JSONObject o = new JSONObject(json);
        return parse(ctx, o);
    }

    /** Campi di latest.json. Campi in più sono ignorati dalle versioni vecchie. */
    static Release parse(Context ctx, JSONObject o) {
        Release r = new Release();
        r.version = o.optString("version", "");
        r.notes = o.optString("notes", "");
        r.apk = o.optString("apk", "");
        r.sha256 = o.optString("sha256", "");
        r.minima = o.optString("minima", "");
        r.size = o.optLong("size", 0);
        r.newer = !r.apk.isEmpty() && compare(r.version, BuildInfo.version(ctx)) > 0;
        return r;
    }

    /** 1.4.2: il file scaricato è firmato con la stessa chiave dell'app installata. */
    @SuppressWarnings("deprecation")
    private boolean sameSignature(File f) {
        try {
            android.content.pm.PackageManager pm = ctx.getPackageManager();
            PackageInfo a = pm.getPackageArchiveInfo(f.getPath(), android.content.pm.PackageManager.GET_SIGNATURES);
            PackageInfo b = pm.getPackageInfo(ctx.getPackageName(), android.content.pm.PackageManager.GET_SIGNATURES);
            if (a == null || b == null || a.signatures == null || b.signatures == null || a.signatures.length == 0) return false;
            return java.util.Arrays.equals(a.signatures, b.signatures);
        } catch (Throwable t) {
            return false;
        }
    }

    private static HttpURLConnection open(String url, String accept) throws Exception {
        HttpURLConnection c = (HttpURLConnection) new URL(url).openConnection();
        c.setConnectTimeout(15000);
        c.setReadTimeout(30000);
        c.setInstanceFollowRedirects(true);
        c.setRequestProperty("Accept", accept);
        c.setRequestProperty("User-Agent", "MG4Radio");
        return c;
    }

    private static String text(String url, String accept) throws Exception {
        HttpURLConnection c = open(url, accept);
        int code = c.getResponseCode();
        if (code != 200) {
            c.disconnect();
            throw new Exception(EsitoAggiornamento.rispostaSbagliata(code, null));
        }
        try (InputStream in = c.getInputStream()) {
            ByteArrayOutputStream bo = new ByteArrayOutputStream();
            byte[] b = new byte[8192];
            int n;
            while ((n = in.read(b)) > 0) bo.write(b, 0, n);
            return bo.toString("UTF-8");
        } finally {
            c.disconnect();
        }
    }

    private void download(String url, String accept, File out, Release r) throws Exception {
        HttpURLConnection c = open(url, accept);
        int code = c.getResponseCode();
        if (code != 200) {
            c.disconnect();
            throw new Exception(code == 404 ? L.s(R.string.u_apk_missing) : "HTTP " + code);
        }
        long total = r.size > 0 ? r.size : c.getContentLengthLong();
        try (InputStream in = c.getInputStream(); OutputStream os = new FileOutputStream(out)) {
            byte[] buf = new byte[65536];
            long done = 0;
            int last = -1, n;
            while ((n = in.read(buf)) > 0) {
                os.write(buf, 0, n);
                done += n;
                if (total > 0) {
                    int pct = (int) Math.min(100, done * 100 / total);
                    if (pct / 10 != last / 10) {
                        last = pct;
                        status(L.f(R.string.u_download_pct, pct), r, true);
                    }
                }
            }
        } finally {
            c.disconnect();
        }
    }

    private void installApk(File f) throws Exception {
        PackageInstaller pi = ctx.getPackageManager().getPackageInstaller();
        PackageInstaller.SessionParams p = new PackageInstaller.SessionParams(PackageInstaller.SessionParams.MODE_FULL_INSTALL);
        p.setAppPackageName(ctx.getPackageName());
        p.setSize(f.length());
        // memoria interna: il firmware MG blocca le app sull'archivio "automatico" (come adb install -r -f)
        p.setInstallLocation(PackageInfo.INSTALL_LOCATION_INTERNAL_ONLY);
        try {
            java.lang.reflect.Field fl = PackageInstaller.SessionParams.class.getField("installFlags");
            fl.setInt(p, fl.getInt(p) | 0x2 | 0x10);
        } catch (Throwable ignored) {
        }
        int id = pi.createSession(p);
        try (PackageInstaller.Session s = pi.openSession(id)) {
            try (InputStream in = new FileInputStream(f); OutputStream os = s.openWrite("base.apk", 0, f.length())) {
                byte[] buf = new byte[65536];
                int n;
                while ((n = in.read(buf)) > 0) os.write(buf, 0, n);
                s.fsync(os);
            }
            ctx.registerReceiver(new BroadcastReceiver() {
                @Override
                public void onReceive(Context c, Intent i) {
                    int st = i.getIntExtra(PackageInstaller.EXTRA_STATUS, PackageInstaller.STATUS_FAILURE);
                    if (st == PackageInstaller.STATUS_PENDING_USER_ACTION) {
                        Intent confirm = i.getParcelableExtra(Intent.EXTRA_INTENT);
                        if (confirm != null) ctx.startActivity(confirm.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK));
                        return;
                    }
                    try {
                        ctx.unregisterReceiver(this);
                    } catch (Throwable ignored) {
                    }
                    String m = i.getStringExtra(PackageInstaller.EXTRA_STATUS_MESSAGE);
                    if (st == PackageInstaller.STATUS_SUCCESS) status(L.s(R.string.u_updated), null, false);
                    else status(L.f(R.string.u_install_failed, m == null ? "status " + st : m), null, false);
                    Store.event(ctx, "aggiornamenti: installazione " + (st == PackageInstaller.STATUS_SUCCESS ? "ok" : "stato " + st + " " + m));
                }
            }, new IntentFilter(ACTION_RESULT));
            PendingIntent cb = PendingIntent.getBroadcast(ctx, id, new Intent(ACTION_RESULT).setPackage(ctx.getPackageName()),
                    PendingIntent.FLAG_UPDATE_CURRENT);
            s.commit(cb.getIntentSender());
        } catch (Exception e) {
            try {
                pi.abandonSession(id);
            } catch (Exception ignored) {
            }
            throw e;
        }
    }

    /** Confronta versioni tipo "1.0.0" e "0.4.3-beta" numero per numero. */
    static int compare(String a, String b) {
        int[] x = nums(a), y = nums(b);
        for (int i = 0; i < Math.max(x.length, y.length); i++) {
            int p = i < x.length ? x[i] : 0, q = i < y.length ? y[i] : 0;
            if (p != q) return p < q ? -1 : 1;
        }
        return 0;
    }

    private static int[] nums(String v) {
        String core = v == null ? "" : v.split("-")[0];
        String[] parts = core.replaceAll("[^0-9.]", "").split("\\.");
        int[] out = new int[parts.length];
        for (int i = 0; i < parts.length; i++) {
            try {
                out[i] = Integer.parseInt(parts[i]);
            } catch (NumberFormatException e) {
                out[i] = 0;
            }
        }
        return out;
    }
}
