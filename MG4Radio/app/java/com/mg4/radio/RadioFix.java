// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright © 2026 ernestomicco2026-cell e gli autori dei contributi
package com.mg4.radio;

import android.app.PendingIntent;
import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;
import android.content.IntentFilter;
import android.content.SharedPreferences;
import android.content.pm.ApplicationInfo;
import android.content.pm.PackageInfo;
import android.content.pm.PackageInstaller;
import android.content.pm.PackageManager;
import android.os.Handler;
import android.os.HandlerThread;
import android.os.Looper;
import android.os.SystemClock;

import org.json.JSONArray;
import org.json.JSONObject;

import java.io.ByteArrayOutputStream;
import java.io.File;
import java.io.FileInputStream;
import java.io.FileOutputStream;
import java.io.InputStream;
import java.io.OutputStream;
import java.net.HttpURLConnection;
import java.net.URL;
import java.util.ArrayList;
import java.util.List;

/**
 * 0.1.9: «Correggi la radio originale». La Radio Fix è il servizio radio originale (SWI68/SWI133:
 * com.saicmotor.service.radio; SWI69/SWI132: l'app com.saicmotor.radio) corretto e firmato con la stessa chiave di
 * piattaforma: Android la installa come aggiornamento dell'app di sistema, l'originale resta intatto in /system e si
 * torna indietro disinstallando l'aggiornamento. Si installa SOLO a mano da qui (nessun avviso, nessuna installazione
 * da sola, nessuna notifica), tranne il ritorno automatico all'originale per sicurezza e il ripristino dopo l'officina.
 * <p>
 * Elenco: radiofix/radiofix.json del repository pubblico MG4-Radio (copia di quello privato della Radio Fix, tools/copia-radiofix.py). Per tutti i modelli la patch si scarica a parte
 * (decisione di Ernesto del 27/12: niente patch dentro l'APK di MG4 Radio). Regole pure in {@link RadioFixRegole}.
 * Mai disattivare il servizio radio o l'app radio originale.
 */
final class RadioFix {
    /** Repository PUBBLICO di MG4 Radio: quello della Radio Fix è privato e dall'auto risponde 404 (0.1.10). */
    static final String REPO = "ernestomicco2026-cell/MG4-Radio";
    static final String RAW = "https://raw.githubusercontent.com/" + REPO + "/main/";
    private static final String API = "https://api.github.com/repos/" + REPO + "/contents/";
    static final String LIST = "radiofix/radiofix.json";
    static final String SAIC_SERVICE = "com.saicmotor.service.radio", CAR_APP = "com.saicmotor.radio";
    private static final String ACTION_INSTALL = "com.mg4.radio.RADIOFIX_INSTALL", ACTION_REMOVE = "com.mg4.radio.RADIOFIX_REMOVE";
    /** PackageManager.MATCH_FACTORY_ONLY (API 24, nascosto nell'SDK): la versione in /system, non l'aggiornamento. */
    private static final int MATCH_FACTORY_ONLY = 0x00200000;
    private static final long WATCH_MS = 3 * 60_000L, POLL_MS = 2000;

    interface Listener {
        /** Sul thread principale: qualcosa è cambiato (stato, testo in corso). */
        void changed();
    }

    /** Fotografia dell'auto e della patch, per le impostazioni e i log. */
    static final class Info {
        String modello = "", pacchetto = "", servizio = "", shaOriginale = "", shaInstallato = "";
        long versionCodeInstallato = -1;
        boolean presente, installato;
        RadioFixRegole.Voce disp, inst;
        RadioFixRegole.Azione azione = RadioFixRegole.Azione.NON_DISPONIBILE;
        boolean elencoLetto;
    }

    private static Handler work;
    private static final Handler MAIN = new Handler(Looper.getMainLooper());
    private static volatile List<RadioFixRegole.Voce> voci;
    private static volatile Info info;
    private static volatile String busy;           // testo dell'operazione in corso (null = nessuna)
    private static volatile String lastOutcome = "";
    private static volatile Listener listener;
    private static volatile String listError = "";
    private static volatile long listAt;
    private static volatile String watchState = "nessuna";
    private static volatile boolean responding;

    private RadioFix() {
    }

    private static synchronized Handler work() {
        if (work == null) {
            HandlerThread t = new HandlerThread("mg4-radio-radiofix");
            t.start();
            work = new Handler(t.getLooper());
        }
        return work;
    }

    static void setListener(Listener l) {
        listener = l;
    }

    private static void changed() {
        Listener l = listener;
        if (l != null) MAIN.post(l::changed);
    }

    private static SharedPreferences sp(Context c) {
        return Memoria.prefs(c, "radiofix");   // memoria protetta: le regole di sicurezza valgono anche prima dello sblocco
    }

    static String busy() {
        return busy;
    }

    static String lastOutcome() {
        return lastOutcome;
    }

    static Info info() {
        return info;
    }

    /** Pacchetto da correggere secondo il modello: servizio separato (SWI68/SWI133) o app radio (SWI69/SWI132). */
    static String target(Context c) {
        return Model.saic(c) ? SAIC_SERVICE : CAR_APP;
    }

    // ---- lettura dell'auto -----------------------------------------------------------------------------------------

    /** Sul thread di lavoro: versione, sha256 dell'originale in /system, patch installata, voce dell'elenco. */
    @SuppressWarnings("deprecation")
    static Info read(Context c) {
        Context ctx = c.getApplicationContext();
        Info in = new Info();
        in.modello = Model.get(ctx);
        in.pacchetto = target(ctx);
        PackageManager pm = ctx.getPackageManager();
        try {
            PackageInfo cur = pm.getPackageInfo(in.pacchetto, 0);
            in.presente = true;
            in.installato = (cur.applicationInfo.flags & ApplicationInfo.FLAG_UPDATED_SYSTEM_APP) != 0;
            in.versionCodeInstallato = cur.versionCode;
            PackageInfo fac = factory(pm, in.pacchetto);
            if (fac == null) fac = cur;
            in.servizio = fac.versionName == null ? "" : fac.versionName;
            in.shaOriginale = sha(ctx, fac.applicationInfo.sourceDir);
            if (in.installato) in.shaInstallato = sha(ctx, cur.applicationInfo.sourceDir);
        } catch (Throwable e) {
            in.presente = false;
        }
        List<RadioFixRegole.Voce> v = voci;
        if (v == null) v = cachedList(ctx);
        in.elencoLetto = v != null;
        in.disp = RadioFixRegole.scegli(v, in.modello, in.pacchetto, in.servizio, in.shaOriginale);
        in.inst = in.installato ? RadioFixRegole.perSha(v, in.shaInstallato) : null;
        in.azione = RadioFixRegole.azione(in.disp, in.installato, in.inst, toltaFix(ctx, in));
        info = in;
        return in;
    }

    @SuppressWarnings("WrongConstant")
    private static PackageInfo factory(PackageManager pm, String pkg) {
        try {
            return pm.getPackageInfo(pkg, MATCH_FACTORY_ONLY);
        } catch (Throwable e) {
            return null;
        }
    }

    /** sha256 di un APK, con memoria per percorso, dimensione e data (l'originale non cambia tra un avvio e l'altro). */
    private static String sha(Context c, String path) {
        if (path == null) return "";
        File f = new File(path);
        String key = path + "|" + f.length() + "|" + f.lastModified();
        SharedPreferences p = sp(c);
        if (key.equals(p.getString("sha_chiave_" + path.hashCode(), ""))) return p.getString("sha_" + path.hashCode(), "");
        String s = Updater.sha256(f);
        if (!s.isEmpty()) p.edit().putString("sha_chiave_" + path.hashCode(), key).putString("sha_" + path.hashCode(), s).apply();
        return s;
    }

    private static String toltaFix(Context c, Info in) {
        String key = in.pacchetto + "|" + in.servizio + "|" + in.shaOriginale;
        return key.equals(sp(c).getString("tolta_chiave", "")) ? sp(c).getString("tolta_fix", null) : null;
    }

    // ---- elenco ----------------------------------------------------------------------------------------------------

    /** Ultimo elenco salvato (memoria protetta), null se mai letto. */
    private static List<RadioFixRegole.Voce> cachedList(Context c) {
        String j = sp(c).getString("elenco", null);
        if (j == null) return null;
        try {
            List<RadioFixRegole.Voce> v = parse(j);
            voci = v;
            return v;
        } catch (Throwable e) {
            return null;
        }
    }

    /** Elenco radiofix.json (formato 1: {"formato":1,"fix":"1.8","voci":[…]}). */
    static List<RadioFixRegole.Voce> parse(String json) throws Exception {
        JSONObject o = new JSONObject(json);
        JSONArray a = o.getJSONArray("voci");
        List<RadioFixRegole.Voce> out = new ArrayList<>();
        for (int i = 0; i < a.length(); i++) {
            JSONObject x = a.getJSONObject(i);
            RadioFixRegole.Voce v = new RadioFixRegole.Voce();
            v.servizio = x.optString("servizio", "");
            v.pacchetto = x.optString("pacchetto", "");
            v.originaleSha = x.optString("originale_sha256", "");
            v.versionCodeOriginale = x.optInt("versionCode_originale", 0);
            v.apk = x.optString("apk", "");
            v.size = x.optLong("size", 0);
            v.sha256 = x.optString("sha256", "");
            v.fix = x.optString("fix", o.optString("fix", ""));
            v.versionCode = x.optInt("versionCode", 0);
            v.stato = x.optString("stato", "non provata");
            v.modello = x.optString("modello", "");
            v.auto = x.optString("auto", "");
            v.incluso = x.optBoolean("incluso_in_mg4_radio", false);
            JSONArray s = x.optJSONArray("correzioni_saltate");
            if (s != null) for (int k = 0; k < s.length(); k++) v.saltate.add(s.optString(k));
            JSONObject n = x.optJSONObject("note");
            if (n != null) {
                v.noteIt = n.optString("it", "");
                v.noteEn = n.optString("en", "");
            }
            out.add(v);
        }
        return out;
    }

    /** Rilegge l'elenco da GitHub (pochi KB) e lo stato dell'auto. Sul thread di lavoro della Radio Fix. */
    static void refresh(Context c, boolean network) {
        Context ctx = c.getApplicationContext();
        work().post(() -> {
            if (network && Memoria.sbloccato(ctx) && Rete.kind(ctx) != Rete.NONE) {
                try {
                    String j;
                    try {
                        j = text(RAW + LIST, "application/json");
                    } catch (Exception e) {
                        j = text(API + LIST, "application/vnd.github.raw");
                    }
                    voci = parse(j);
                    sp(ctx).edit().putString("elenco", j).putLong("elenco_alle", System.currentTimeMillis()).apply();
                    listAt = System.currentTimeMillis();
                    listError = "";
                } catch (Throwable e) {
                    listError = EsitoAggiornamento.diErrore(e instanceof Exception ? (Exception) e : new Exception(e))
                            == EsitoAggiornamento.Tipo.SENZA_INTERNET ? "senza internet" : String.valueOf(e.getMessage());
                }
            }
            Info in = read(ctx);
            logState(ctx, in);
            changed();
        });
    }

    private static void logState(Context c, Info in) {
        String line = "radiofix.stato = servizio " + (in.presente ? in.servizio : "assente") + " · originale sha "
                + RadioFixRegole.corto(in.shaOriginale) + " · patch " + (in.disp == null ? "nessuna" : "fix " + in.disp.fix)
                + (in.disp == null ? "" : " · " + (in.disp.provata() ? "provata" : "non provata"))
                + " · installata " + (in.installato ? (in.inst == null ? "sì (sconosciuta, sha " + RadioFixRegole.corto(in.shaInstallato) + ")"
                : "sì (fix " + in.inst.fix + ")") : "no") + " · " + in.azione;
        if (!line.equals(sp(c).getString("ultima_riga", ""))) {   // una riga per cambio
            sp(c).edit().putString("ultima_riga", line).apply();
            Store.event(c, line);
        }
    }

    // ---- installazione ---------------------------------------------------------------------------------------------

    /** Installa (o aggiorna) la patch dell'elenco per questa auto. Solo da un tocco dell'utente, auto ferma. */
    static void install(Context c) {
        Context ctx = c.getApplicationContext();
        if (busy != null) return;
        busy = L.s(R.string.rf_downloading);
        changed();
        work().post(() -> {
            long t0 = SystemClock.uptimeMillis();
            Info in = read(ctx);
            RadioFixRegole.Voce v = in.disp;
            String why = null;
            try {
                if (v == null) throw new Exception("nessuna voce per questa versione");
                if (!Veicolo.get(ctx).parked()) throw new Exception("auto non ferma in P");
                if (!Memoria.cifrata(ctx, "radio fix")) throw new Exception("memoria non ancora sbloccata");
                File f = download(ctx, v);
                checkApk(ctx, f, v);
                Radio r = Radio.peek();
                Stazione was = r == null ? null : r.state().current;
                boolean playing = r != null && r.state().playing;
                busy = L.s(R.string.rf_installing);
                changed();
                int st = session(ctx, f, v.pacchetto);
                if (st != PackageInstaller.STATUS_SUCCESS) throw new Exception("installazione: stato " + st);
                Info after = read(ctx);
                if (!after.installato || !v.sha256.equalsIgnoreCase(after.shaInstallato))
                    throw new Exception("dopo l'installazione la versione letta non è la patch");
                sp(ctx).edit().remove("tolta_chiave").remove("tolta_fix").putString("installata_fix", v.fix)
                        .putLong("installata_alle", System.currentTimeMillis()).apply();
                Store.event(ctx, "radiofix.installa = riuscita · fix " + v.fix + " · " + (SystemClock.uptimeMillis() - t0) / 1000 + " s");
                lastOutcome = L.f(R.string.rf_done, v.fix);
                watch(ctx, "installazione", was, playing);
            } catch (Throwable e) {
                why = e.getMessage() == null ? e.getClass().getSimpleName() : e.getMessage();
                Store.event(ctx, "radiofix.installa = non riuscita (" + why + ") · " + (SystemClock.uptimeMillis() - t0) / 1000 + " s");
                lastOutcome = L.f(R.string.rf_failed, why);
            } finally {
                busy = null;
                read(ctx);
                changed();
            }
        });
    }

    /** File scaricato: memoria interna dell'app (cifrata: solo dopo lo sblocco), tenuto per rimetterlo dopo l'officina. */
    private static File file(Context c, RadioFixRegole.Voce v) {
        File d = new File(c.getFilesDir(), "radiofix");
        //noinspection ResultOfMethodCallIgnored
        d.mkdirs();
        return new File(d, v.sha256.substring(0, Math.min(16, v.sha256.length())) + ".apk");
    }

    /** Il file della patch è già scaricato (dimensione giusta; lo sha256 si ricontrolla prima di installare). */
    static boolean haveFile(Context c, RadioFixRegole.Voce v) {
        if (v == null || v.size <= 0 || !Memoria.sbloccato(c)) return false;
        return file(c, v).length() == v.size;
    }

    private static File download(Context c, RadioFixRegole.Voce v) throws Exception {
        File f = file(c, v);
        if (f.length() == v.size && v.sha256.equalsIgnoreCase(Updater.sha256(f))) return f;   // già scaricato e giusto
        File tmp = new File(f.getPath() + ".part");
        try {
            fetch(RAW + v.apk, "application/octet-stream", tmp, v.size);
        } catch (Exception first) {
            fetch(API + v.apk, "application/vnd.github.raw", tmp, v.size);
        }
        if (v.size > 0 && tmp.length() != v.size) throw new Exception("dimensione sbagliata");
        if (!v.sha256.equalsIgnoreCase(Updater.sha256(tmp))) throw new Exception("sha256 sbagliato");
        if (!tmp.renameTo(f)) throw new Exception("file non salvato");
        return f;
    }

    /** Pacchetto e firma devono essere quelli del servizio radio installato. */
    @SuppressWarnings("deprecation")
    private static void checkApk(Context c, File f, RadioFixRegole.Voce v) throws Exception {
        PackageManager pm = c.getPackageManager();
        PackageInfo a = pm.getPackageArchiveInfo(f.getPath(), PackageManager.GET_SIGNATURES);
        if (a == null || !v.pacchetto.equals(a.packageName)) throw new Exception("non è il servizio radio");
        PackageInfo b = pm.getPackageInfo(v.pacchetto, PackageManager.GET_SIGNATURES);
        if (a.signatures == null || b.signatures == null || a.signatures.length == 0
                || !java.util.Arrays.equals(a.signatures, b.signatures)) throw new Exception("firma diversa dal servizio radio");
    }

    /** PackageInstaller (sessione) come per gli aggiornamenti di MG4 Radio; attende l'esito (al più 2 minuti). */
    private static int session(Context c, File f, String pkg) throws Exception {
        PackageInstaller pi = c.getPackageManager().getPackageInstaller();
        PackageInstaller.SessionParams p = new PackageInstaller.SessionParams(PackageInstaller.SessionParams.MODE_FULL_INSTALL);
        p.setAppPackageName(pkg);
        p.setSize(f.length());
        p.setInstallLocation(PackageInfo.INSTALL_LOCATION_INTERNAL_ONLY);
        try {   // REPLACE_EXISTING | INTERNAL | ALLOW_DOWNGRADE (una Radio Fix vecchia da chiavetta può avere un numero più alto)
            java.lang.reflect.Field fl = PackageInstaller.SessionParams.class.getField("installFlags");
            fl.setInt(p, fl.getInt(p) | 0x2 | 0x10 | 0x80);
        } catch (Throwable ignored) {
        }
        int id = pi.createSession(p);
        final int[] result = {Integer.MIN_VALUE};
        final Object lock = new Object();
        BroadcastReceiver r = new BroadcastReceiver() {
            @Override
            public void onReceive(Context x, Intent i) {
                int st = i.getIntExtra(PackageInstaller.EXTRA_STATUS, PackageInstaller.STATUS_FAILURE);
                if (st == PackageInstaller.STATUS_PENDING_USER_ACTION) {
                    Intent confirm = i.getParcelableExtra(Intent.EXTRA_INTENT);
                    if (confirm != null) c.startActivity(confirm.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK));
                    return;
                }
                synchronized (lock) {
                    result[0] = st;
                    lock.notifyAll();
                }
            }
        };
        c.registerReceiver(r, new IntentFilter(ACTION_INSTALL));
        try (PackageInstaller.Session s = pi.openSession(id)) {
            try (InputStream in = new FileInputStream(f); OutputStream os = s.openWrite("base.apk", 0, f.length())) {
                byte[] buf = new byte[65536];
                int n;
                while ((n = in.read(buf)) > 0) os.write(buf, 0, n);
                s.fsync(os);
            }
            PendingIntent cb = PendingIntent.getBroadcast(c, id, new Intent(ACTION_INSTALL).setPackage(c.getPackageName()),
                    PendingIntent.FLAG_UPDATE_CURRENT);
            s.commit(cb.getIntentSender());
            return await(lock, result, 120_000);
        } catch (Exception e) {
            try {
                pi.abandonSession(id);
            } catch (Exception ignored) {
            }
            throw e;
        } finally {
            try {
                c.unregisterReceiver(r);
            } catch (Throwable ignored) {
            }
        }
    }

    private static int await(Object lock, int[] result, long ms) throws InterruptedException {
        long end = SystemClock.uptimeMillis() + ms;
        synchronized (lock) {
            while (result[0] == Integer.MIN_VALUE && SystemClock.uptimeMillis() < end) lock.wait(Math.max(1, end - SystemClock.uptimeMillis()));
        }
        return result[0] == Integer.MIN_VALUE ? PackageInstaller.STATUS_FAILURE_ABORTED : result[0];
    }

    // ---- ritorno all'originale -------------------------------------------------------------------------------------

    /** «Torna all'originale» a mano (con conferma nelle impostazioni). */
    static void restore(Context c) {
        Context ctx = c.getApplicationContext();
        if (busy != null) return;
        busy = L.s(R.string.rf_restoring);
        changed();
        work().post(() -> {
            try {
                removeNow(ctx, "a mano");
                sp(ctx).edit().remove("officina_ricorda").remove("da_togliere").apply();
            } finally {
                busy = null;
                read(ctx);
                changed();
            }
        });
    }

    /**
     * Disinstalla l'aggiornamento (resta la versione di /system) e controlla che il servizio risponda. Mai
     * disattivare il servizio radio né l'app radio originale. Sul thread di lavoro della Radio Fix.
     */
    private static boolean removeNow(Context ctx, String why) {
        long t0 = SystemClock.uptimeMillis();
        String pkg = target(ctx);
        Info before = read(ctx);
        if (!before.installato) {
            Store.event(ctx, "radiofix.ritorno = " + why + " · niente da togliere (c'è già l'originale)");
            return true;
        }
        Radio r = Radio.peek();
        Stazione was = r == null ? null : r.state().current;
        boolean playing = r != null && r.state().playing;
        final int[] result = {Integer.MIN_VALUE};
        final Object lock = new Object();
        BroadcastReceiver rec = new BroadcastReceiver() {
            @Override
            public void onReceive(Context x, Intent i) {
                int st = i.getIntExtra(PackageInstaller.EXTRA_STATUS, PackageInstaller.STATUS_FAILURE);
                if (st == PackageInstaller.STATUS_PENDING_USER_ACTION) {
                    Intent confirm = i.getParcelableExtra(Intent.EXTRA_INTENT);
                    if (confirm != null) ctx.startActivity(confirm.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK));
                    return;
                }
                synchronized (lock) {
                    result[0] = st;
                    lock.notifyAll();
                }
            }
        };
        boolean ok;
        try {
            ctx.registerReceiver(rec, new IntentFilter(ACTION_REMOVE));
            PendingIntent cb = PendingIntent.getBroadcast(ctx, 8, new Intent(ACTION_REMOVE).setPackage(ctx.getPackageName()),
                    PendingIntent.FLAG_UPDATE_CURRENT);
            ctx.getPackageManager().getPackageInstaller().uninstall(pkg, cb.getIntentSender());
            int st = await(lock, result, 120_000);
            Info after = read(ctx);
            ok = st == PackageInstaller.STATUS_SUCCESS && !after.installato;
            Store.event(ctx, "radiofix.ritorno = " + why + " · " + (ok ? "riuscito" : "non riuscito (stato " + st + ")") + " · "
                    + (SystemClock.uptimeMillis() - t0) / 1000 + " s");
            lastOutcome = ok ? L.s(R.string.rf_restored) : L.f(R.string.rf_failed, "stato " + st);
        } catch (Throwable e) {
            ok = false;
            Store.event(ctx, "radiofix.ritorno = " + why + " · non riuscito (" + e.getClass().getSimpleName() + ")");
            lastOutcome = L.f(R.string.rf_failed, e.getClass().getSimpleName());
        } finally {
            try {
                ctx.unregisterReceiver(rec);
            } catch (Throwable ignored) {
            }
        }
        if (ok) watch(ctx, null, was, playing);   // solo per riprendere la stazione e vedere che risponda
        return ok;
    }

    // ---- sorveglianza dopo l'installazione e a ogni accensione -----------------------------------------------------

    private static volatile boolean watching;

    /**
     * Segue il servizio radio per 3 minuti: se si chiude 2 volte o non risponde entro 60 s, la patch si toglie (alla
     * prima sosta in P). reason = null: solo ritorno all'originale (niente controllo di sicurezza).
     */
    private static void watch(Context ctx, String reason, Stazione resume, boolean resumePlay) {
        if (watching) return;
        watching = true;
        final long start = SystemClock.uptimeMillis();
        final int[] closures = {0};
        final boolean[] seenOk = {false}, lastOk = {false}, resumed = {resume == null};
        watchState = "in corso (" + (reason == null ? "ritorno" : reason) + ")";
        Radio r = Radio.get(ctx);
        r.remote(WATCH_MS + 10_000);
        work().post(new Runnable() {
            @Override
            public void run() {
                Radio.Stato s = r.state();
                boolean ok = s.why == Radio.OK;
                if (s.why == Radio.FRAGILE) closures[0] = Math.max(closures[0], RadioFixRegole.MAX_CHIUSURE);
                if (lastOk[0] && !ok) closures[0]++;
                if (ok) {
                    seenOk[0] = true;
                    responding = true;
                }
                lastOk[0] = ok;
                if (ok && !resumed[0]) {   // la radio suonava: si riprende la stessa stazione (fa parte dell'operazione chiesta)
                    resumed[0] = true;
                    r.tune(resume, err -> {
                        if (resumePlay && !r.state().playing) r.playPause(null);
                    });
                    Store.event(ctx, "radiofix: ripresa la stazione " + resume.logText());
                }
                long waited = SystemClock.uptimeMillis() - start;
                String bad = reason == null ? null : RadioFixRegole.daTogliere(closures[0], seenOk[0], waited);
                if (bad != null) {
                    watching = false;
                    watchState = "patch da togliere: " + bad;
                    responding = seenOk[0] && ok;
                    scheduleRemove(ctx, "sicurezza (" + bad + ")", true);
                    return;
                }
                if (waited >= WATCH_MS) {
                    watching = false;
                    watchState = seenOk[0] ? "servizio radio risponde (" + closures[0] + " chiusure)" : "servizio radio non visto";
                    if (reason != null) Store.event(ctx, "radiofix: controllo dopo " + reason + " ok · " + watchState);
                    return;
                }
                work().postDelayed(this, POLL_MS);
            }
        });
    }

    /** Ritorno all'originale da fare: subito se l'auto è ferma in P, altrimenti alla prima sosta (vedi {@link #tick}). */
    private static void scheduleRemove(Context ctx, String why, boolean safety) {
        SharedPreferences p = sp(ctx);
        SharedPreferences.Editor e = p.edit().putString("da_togliere", why);
        if (safety) {
            Info in = info;
            if (in != null) e.putString("tolta_chiave", in.pacchetto + "|" + in.servizio + "|" + in.shaOriginale)
                    .putString("tolta_fix", in.inst != null ? in.inst.fix : in.disp != null ? in.disp.fix : "");
            e.putBoolean("avviso", true);   // messaggio breve alla prossima apertura
        }
        e.apply();
        Store.event(ctx, "radiofix: ritorno all'originale programmato · " + why);
        work().post(() -> tick(ctx));
    }

    /**
     * Dal controllo di ogni minuto del Guardiano: ritorni rimandati (mai in marcia), firmware cambiato, officina finita.
     * Prima dello sblocco nessuna operazione (servono i file dell'app); le preferenze sono nella memoria protetta.
     */
    static void tick(Context c) {
        Context ctx = c.getApplicationContext();
        work().post(() -> {
            if (busy != null || !Memoria.sbloccato(ctx)) return;
            SharedPreferences p = sp(ctx);
            String pending = p.getString("da_togliere", null);
            if (pending != null) {
                if (!RadioFixRegole.adesso(Veicolo.get(ctx).parked())) return;   // in marcia: alla prima sosta in P
                busy = L.s(R.string.rf_restoring);
                try {
                    if (removeNow(ctx, pending)) p.edit().remove("da_togliere").apply();
                } finally {
                    busy = null;
                    changed();
                }
                return;
            }
            if (p.getBoolean("officina_rimettere", false) && !Officina.active(ctx)) reinstallAfterOfficina(ctx);
        });
    }

    /** Allo sblocco dopo l'accensione: firmware cambiato? patch installata da controllare? */
    static void atBoot(Context c) {
        Context ctx = c.getApplicationContext();
        work().post(() -> {
            Info in = read(ctx);
            logState(ctx, in);
            if (!in.installato) return;
            if (RadioFixRegole.firmwareCambiato(in.inst, in.servizio, in.shaOriginale)) {
                scheduleRemove(ctx, "firmware cambiato", false);
                return;
            }
            if (Officina.active(ctx)) return;
            watch(ctx, "accensione", null, false);
        });
    }

    // ---- officina ----------------------------------------------------------------------------------------------------

    /** Officina accesa: si torna al servizio di fabbrica ricordando la patch; spenta: si rimette se combacia ancora. */
    static void onOfficina(Context c, boolean on) {
        Context ctx = c.getApplicationContext();
        work().post(() -> {
            SharedPreferences p = sp(ctx);
            if (on) {
                Info in = read(ctx);
                if (in.installato && in.inst != null) {
                    p.edit().putBoolean("officina_ricorda", true).putString("officina_fix", in.inst.fix).apply();
                    scheduleRemove(ctx, "officina", false);
                } else if (in.installato) {   // patch sconosciuta (vecchia da chiavetta): si toglie, non si può rimettere
                    scheduleRemove(ctx, "officina", false);
                }
            } else if (p.getBoolean("officina_ricorda", false)) {
                p.edit().remove("officina_ricorda").putBoolean("officina_rimettere", true).apply();
                tick(ctx);
            }
        });
    }

    private static void reinstallAfterOfficina(Context ctx) {
        SharedPreferences p = sp(ctx);
        if (!Veicolo.get(ctx).parked()) return;
        Info in = read(ctx);
        if (in.installato) {
            p.edit().remove("officina_rimettere").apply();
            return;
        }
        if (!RadioFixRegole.rimettere(true, in.disp)) {
            p.edit().remove("officina_rimettere").putString("officina_nota", in.servizio).apply();
            Store.event(ctx, "radiofix.ritorno = officina finita · patch non rimessa: l'originale non combacia più (" + in.servizio + ")");
            return;
        }
        File f = file(ctx, in.disp);
        boolean have = f.length() == in.disp.size && in.disp.sha256.equalsIgnoreCase(Updater.sha256(f));
        if (!have && Rete.kind(ctx) != Rete.WIFI) return;   // con i dati dell'auto non si scarica da soli: si aspetta il Wi-Fi
        busy = L.s(R.string.rf_installing);
        try {
            File got = have ? f : download(ctx, in.disp);
            checkApk(ctx, got, in.disp);
            int st = session(ctx, got, in.disp.pacchetto);
            boolean ok = st == PackageInstaller.STATUS_SUCCESS && read(ctx).installato;
            Store.event(ctx, "radiofix.installa = " + (ok ? "riuscita" : "non riuscita (stato " + st + ")") + " · rimessa dopo l'officina · fix " + in.disp.fix);
            if (ok) {
                p.edit().remove("officina_rimettere").remove("officina_nota").apply();
                watch(ctx, "rimessa dopo l'officina", null, false);
            }
        } catch (Throwable e) {
            Store.event(ctx, "radiofix.installa = non riuscita (" + e.getMessage() + ") · rimessa dopo l'officina");
        } finally {
            busy = null;
            changed();
        }
    }

    /** Per verifica.officina. */
    static String officinaNote(Context c) {
        SharedPreferences p = sp(c);
        if (p.getBoolean("officina_ricorda", false)) return " · Radio Fix tolta per l'officina, si rimette alla fine";
        return "";
    }

    /** Nota per le impostazioni dopo l'officina (versione dell'originale cambiata), null se nessuna. */
    static String officinaNota(Context c) {
        return sp(c).getString("officina_nota", null);
    }

    /** Messaggio breve alla prossima apertura dopo un ritorno per sicurezza (una volta). */
    static boolean takeNotice(Context c) {
        SharedPreferences p = sp(c);
        if (!p.getBoolean("avviso", false)) return false;
        p.edit().putBoolean("avviso", false).apply();
        return true;
    }

    // ---- rete --------------------------------------------------------------------------------------------------------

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
        try {
            if (c.getResponseCode() != 200) throw new Exception("HTTP " + c.getResponseCode());
            try (InputStream in = c.getInputStream()) {
                ByteArrayOutputStream bo = new ByteArrayOutputStream();
                byte[] b = new byte[8192];
                int n;
                while ((n = in.read(b)) > 0) bo.write(b, 0, n);
                return bo.toString("UTF-8");
            }
        } finally {
            c.disconnect();
        }
    }

    private static void fetch(String url, String accept, File out, long size) throws Exception {
        HttpURLConnection c = open(url, accept);
        try {
            if (c.getResponseCode() != 200) throw new Exception("HTTP " + c.getResponseCode());
            long total = size > 0 ? size : c.getContentLengthLong();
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
                            busy = L.f(R.string.rf_download_pct, pct);
                            changed();
                        }
                    }
                }
            }
        } finally {
            c.disconnect();
        }
    }

    // ---- verifica ------------------------------------------------------------------------------------------------------

    /** verifica.radiofix */
    static String line(Context c) {
        Info in = info;
        if (in == null) in = read(c);
        String list = in.elencoLetto ? "elenco letto" + (listAt > 0 ? "" : " (salvato)") : "elenco non letto" + (listError.isEmpty() ? "" : " (" + listError + ")");
        return Controlli.SI + " " + list + " · servizio " + (in.presente ? in.servizio : "assente") + " · combacia "
                + (in.disp != null ? "sì (fix " + in.disp.fix + ", " + (in.disp.provata() ? "provata" : "non provata") + ")" : "no")
                + " · patch installata " + (in.installato ? (in.inst != null ? "sì (fix " + in.inst.fix + ")" : "sì (sconosciuta)") : "no")
                + " · servizio che risponde " + (responding ? "sì" : "non controllato") + " · sorveglianza " + watchState
                + (sp(c).getString("da_togliere", null) != null ? " · ritorno in attesa della sosta in P" : "");
    }
}
