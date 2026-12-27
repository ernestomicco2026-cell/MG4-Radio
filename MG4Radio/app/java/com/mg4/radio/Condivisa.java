// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright © 2026 ernestomicco2026-cell e gli autori dei contributi
package com.mg4.radio;

import android.content.Context;
import android.content.pm.PackageManager;
import android.os.Environment;

import org.json.JSONArray;
import org.json.JSONObject;

import java.io.File;
import java.io.FileInputStream;
import java.io.FileOutputStream;
import java.io.RandomAccessFile;
import java.nio.channels.FileChannel;
import java.nio.channels.FileLock;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

/**
 * Cartella comune MG4 (blocco 1, decisione di Ernesto del 06/12): /sdcard/MG4/, letta e scritta dal launcher MG4 e da
 * MG4 Radio, così i dati restano anche se una delle due app viene tolta e nessuno scarica due volte.
 * <pre>
 *   MG4/loghi/&lt;CC&gt;/            pacchetto del paese (un file per stazione + alias.txt)
 *   MG4/loghi/indice.json      versione e SHA-256 dei pacchetti presenti
 *   MG4/loghi/_stazioni/       loghi trasmessi dalle stazioni DAB, solo per quelle senza logo nel pacchetto
 *   MG4/radio/preferiti.json   SOLO SWI69/SWI132: preferiti condivisi
 *   MG4/radio/dab-elenco.json  SOLO SWI69/SWI132: elenco DAB delle stazioni ascoltate, condiviso
 * </pre>
 * Regole: file temporaneo nella stessa cartella e rinomina a fine scrittura (mai un file a metà); file di blocco
 * MG4/.lock contro due scritture insieme; unione, non sovrascrittura (si rilegge, si applica la propria modifica e si
 * salva); un file rotto si ignora e si tiene l'ultima copia buona (file .bak). Il permesso di scrittura nella memoria
 * comune la app se lo concede da sola (firma platform, come il launcher per la cartella dei loghi): il controllo
 * {@link #check} scrive, rilegge e cancella un file di prova e mette l'esito nel log (radio.condivisa.permesso).
 * Se la cartella comune non si può usare, preferiti ed elenchi restano nella memoria dell'app (nel log si vede).
 */
final class Condivisa {
    static final int FORMAT = 1;
    private static final String FAV = "preferiti.json", DAB = "dab-elenco.json";

    private static volatile String state = "non controllata";
    private static volatile Boolean usable;
    private static volatile List<Stazione> favCache, dabCache, fmCache;
    private static volatile long favAt, dabAt;

    private Condivisa() {
    }

    static File root() {
        return new File(Environment.getExternalStorageDirectory(), "MG4");
    }

    static String state(Context c) {
        return state;
    }

    /**
     * Cartella comune usabile? La prima volta (nessuna prova ancora) la prova si fa subito, così i loghi e gli elenchi non
     * finiscono nella memoria dell'app per sbaglio. Dopo non si riprova da qui: ci pensano i tentativi programmati.
     */
    static boolean usable(Context c) {
        if (usable == null) check(c, Tentativi.Quando.AVVIO);
        return Boolean.TRUE.equals(usable);
    }

    /** Si concede da solo il permesso della memoria comune (firma platform: GRANT_RUNTIME_PERMISSIONS). */
    static void grant(Context c) {
        for (String perm : new String[]{android.Manifest.permission.READ_EXTERNAL_STORAGE, android.Manifest.permission.WRITE_EXTERNAL_STORAGE}) {
            if (c.checkSelfPermission(perm) == PackageManager.PERMISSION_GRANTED) continue;
            try {
                PackageManager pm = c.getPackageManager();
                pm.getClass().getMethod("grantRuntimePermission", String.class, String.class, android.os.UserHandle.class)
                        .invoke(pm, c.getPackageName(), perm, android.os.Process.myUserHandle());
            } catch (Throwable ignored) {
            }
        }
    }

    // ---- 0.1.4: prova della cartella comune con nuovi tentativi --------------------------------------------------

    private static final Tentativi TRY = new Tentativi();
    private static Boolean grantedAtStart;   // permesso già presente al primo controllo di questo avvio dell'app
    private static boolean timerSet;

    /** Dall'apertura della schermata. */
    static boolean check(Context c) {
        return check(c, Tentativi.Quando.SCHERMATA);
    }

    /**
     * Prova della cartella comune (prima cosa da verificare in auto): memoria pronta, cartelle MG4/radio e MG4/loghi
     * create davvero, file di prova scritto, riletto e cancellato. Se non riesce si riprova da sola (30 s, 2 minuti, poi
     * all'apertura della schermata, al massimo 5 volte per avvio). Esito nel log: radio.condivisa.permesso.
     */
    static synchronized boolean check(Context c, Tentativi.Quando q) {
        if (Boolean.TRUE.equals(usable)) return true;
        if (!Memoria.cifrata(c, "cartella comune")) return false;   // 0.1.8: prima dello sblocco niente prove (né tentativi)
        long now = android.os.SystemClock.elapsedRealtime();
        if (!TRY.mayTry(q, now)) {
            if (usable == null) usable = false;
            return false;
        }
        Context app = c.getApplicationContext();
        if (grantedAtStart == null) grantedAtStart = granted(app);
        grant(app);
        boolean granted = granted(app);
        ProvaCartella.Risultato r = ProvaCartella.run(new RealFs(), root(), app.getPackageName(),
                granted && !grantedAtStart, System.currentTimeMillis());
        long next = TRY.after(r.esito, r.why, now);
        boolean ok = r.esito == Tentativi.Esito.OK;
        state = TRY.line(root().getPath()) + " · permesso " + (granted ? "concesso" : "NON concesso")
                + (grantedAtStart ? "" : granted ? " (in questo avvio)" : "");
        Diag.put("radio.condivisa.permesso", state);   // una riga per esito (Diag scrive solo quando cambia)
        if (ok) {
            usable = true;
            favCache = null;
            dabCache = null;
            mergeLocal(app);   // anche dati rimasti nell'app da avvii precedenti senza cartella comune
        } else {
            usable = false;
            if (next > 0) schedule(app, next);
        }
        return ok;
    }

    private static boolean granted(Context c) {
        return c.checkSelfPermission(android.Manifest.permission.WRITE_EXTERNAL_STORAGE) == PackageManager.PERMISSION_GRANTED;
    }

    private static void schedule(Context app, long delay) {
        if (timerSet) return;
        timerSet = true;
        new android.os.Handler(android.os.Looper.getMainLooper()).postDelayed(() -> {
            synchronized (Condivisa.class) {
                timerSet = false;
            }
            new Thread(() -> check(app, Tentativi.Quando.TIMER), "mg4-radio-cartella").start();
        }, delay);
    }

    /**
     * Appena la cartella comune funziona: quello che nel frattempo è stato salvato nella memoria dell'app (preferiti ed
     * elenco DAB) si unisce ai file comuni con le regole di sempre (blocco, file temporaneo, .bak, unione). Il file
     * dell'app non si cancella: si rinomina in .unito, così non si unisce due volte e niente va perso.
     */
    static void mergeLocal(Context c) {
        int fav = mergeOne(c, FAV, 200), dab = mergeOne(c, DAB, 300);
        if (fav >= 0 || dab >= 0)
            Store.event(c, "cartella comune: uniti ai file comuni " + Math.max(0, fav) + " preferiti e " + Math.max(0, dab)
                    + " stazioni DAB salvati nell'app nel frattempo");
    }

    /** @return voci aggiunte, -1 se nell'app non c'era niente da unire */
    private static int mergeOne(Context c, String name, int max) {
        File local = new File(c.getFilesDir(), name);
        if (!local.exists()) return -1;
        List<Stazione> mine = loadFile(local);
        final int[] added = {0};
        boolean ok = mine.isEmpty() || update(c, name, list -> {
            added[0] = Unione.unisci(list, mine, Stazione::same, x -> {
                Stazione k = x.copy();
                k.text = "";
                return k;
            }, max);
            return added[0] > 0;
        });
        if (!ok) return -1;   // si riprova al prossimo avvio: il file dell'app resta com'è
        //noinspection ResultOfMethodCallIgnored
        local.renameTo(new File(c.getFilesDir(), name + ".unito"));
        //noinspection ResultOfMethodCallIgnored
        new File(c.getFilesDir(), name + ".bak").delete();
        favCache = null;
        dabCache = null;
        return added[0];
    }

    /** Il file system vero per {@link ProvaCartella}. */
    private static final class RealFs implements ProvaCartella.Fs {
        public String storageState() {
            return Environment.getExternalStorageState();
        }

        public boolean mkdirs(File d) {
            return d.mkdirs();
        }

        public boolean isDirectory(File d) {
            return d.isDirectory();
        }

        public boolean exists(File f) {
            return f.exists();
        }

        public boolean canWrite(File f) {
            return f.canWrite();
        }

        public void write(File f, byte[] b) throws Exception {
            try (FileOutputStream o = new FileOutputStream(f)) {
                o.write(b);
            }
        }

        public byte[] read(File f) {
            return Condivisa.read(f);
        }

        public boolean delete(File f) {
            return f.delete();
        }
    }

    // ---- preferiti (SWI69/SWI132) ---------------------------------------------------------------------------------

    static List<Stazione> favorites(Context c) {
        List<Stazione> l = favCache;
        if (l == null || System.currentTimeMillis() - favAt > 10_000) {   // il launcher può averli cambiati
            l = load(c, FAV);
            favCache = l;
            favAt = System.currentTimeMillis();
        }
        return l;
    }

    /** Aggiunge o toglie un preferito, unendo con quello che c'è nel file. */
    static boolean setFavorite(Context c, Stazione s, boolean add) {
        boolean ok = update(c, FAV, list -> {
            for (int i = list.size() - 1; i >= 0; i--) if (list.get(i).same(s)) list.remove(i);
            if (add) list.add(s.copy());
            return true;
        });
        favCache = null;
        return ok;
    }

    // ---- elenco DAB (SWI69/SWI132) -------------------------------------------------------------------------------

    static List<Stazione> dabList(Context c) {
        List<Stazione> l = dabCache;
        if (l == null || System.currentTimeMillis() - dabAt > 30_000) {
            l = load(c, DAB);
            dabCache = l;
            dabAt = System.currentTimeMillis();
        }
        return l;
    }

    /** Stazione DAB ascoltata: entra nell'elenco comune se non c'è già (scrittura solo se nuova). */
    static void rememberDab(Context c, Stazione d) {
        if (d == null || d.name.trim().isEmpty() || d.sid == 0) return;
        for (Stazione x : dabList(c)) if (x.same(d)) return;
        List<Stazione> one = new ArrayList<>();
        one.add(d);
        mergeDab(c, one);
    }

    static void mergeDab(Context c, List<Stazione> found) {
        update(c, DAB, list -> {
            boolean changed = false;
            for (Stazione f : found) {
                if (f.sid == 0 || f.name.trim().isEmpty()) continue;
                boolean have = false;
                for (Stazione x : list) if (x.same(f)) have = true;
                if (!have && list.size() < 300) {
                    Stazione k = f.copy();
                    k.text = "";
                    list.add(k);
                    changed = true;
                }
            }
            return changed;
        });
        dabCache = null;
    }

    // ---- elenco FM (SWI69/SWI132): solo nella memoria dell'app ------------------------------------------------------

    static List<Stazione> fmList(Context c) {
        List<Stazione> l = fmCache;
        if (l == null) {
            l = loadFile(new File(c.getFilesDir(), "fm-elenco.json"));
            fmCache = l;
        }
        return l;
    }

    /** Stazione FM ascoltata con il nome RDS: entra nell'elenco (scrittura solo se nuova). */
    static void rememberFm(Context c, Stazione f) {
        if (f == null || f.name.isEmpty() || !f.valid()) return;
        for (Stazione x : fmList(c)) if (x.same(f) && x.name.equals(f.name)) return;
        List<Stazione> one = new ArrayList<>();
        one.add(f);
        mergeFm(c, one);
    }

    static synchronized void mergeFm(Context c, List<Stazione> found) {
        List<Stazione> l = new ArrayList<>(fmList(c));
        boolean changed = false;
        for (Stazione f : found) {
            if (!f.valid()) continue;
            int at = -1;
            for (int i = 0; i < l.size(); i++) if (l.get(i).same(f)) at = i;
            Stazione k = f.copy();
            k.text = "";
            if (at < 0 && l.size() < 200) {
                l.add(k);
                changed = true;
            } else if (at >= 0 && !f.name.isEmpty() && !f.name.equals(l.get(at).name)) {
                l.set(at, k);
                changed = true;
            }
        }
        if (!changed) return;
        fmCache = l;
        try {
            writeAtomic(new File(c.getFilesDir(), "fm-elenco.json"), toJson(l, new ArrayList<>()));
        } catch (Throwable e) {
            Diag.error("radio.elencoFm", e.getClass().getSimpleName());
        }
    }

    // ---- lettura e scrittura sicure -------------------------------------------------------------------------------

    interface Change {
        /** Modifica la lista; restituisce true se c'è da salvare. */
        boolean apply(List<Stazione> list);
    }

    /** File: nella cartella comune se usabile, altrimenti nella memoria dell'app. */
    private static File file(Context c, String name) {
        if (usable(c)) return new File(new File(root(), "radio"), name);
        return new File(c.getFilesDir(), name);
    }

    private static List<Stazione> load(Context c, String name) {
        return loadFile(file(c, name));
    }

    /** Legge il file; se è rotto prova la copia buona (.bak); se manca tutto, lista vuota. */
    private static List<Stazione> loadFile(File f) {
        List<Stazione> l = parse(read(f));
        if (l == null) l = parse(read(new File(f.getPath() + ".bak")));
        return l == null ? new ArrayList<>() : l;
    }

    private static List<Stazione> parse(byte[] b) {
        if (b == null) return null;
        try {
            JSONObject o = new JSONObject(new String(b, "UTF-8"));
            JSONArray a = o.optJSONArray("stazioni");
            if (a == null) return null;
            List<Stazione> out = new ArrayList<>();
            for (int i = 0; i < a.length(); i++) {
                int band = a.getJSONObject(i).optInt("band", 1);
                if (band != 1 && band != 4) continue;   // 0.1.1: AM del launcher SWI69/132: non nostra, si conserva (others)
                Stazione s = Stazione.fromJson(a.getJSONObject(i));
                if (s.valid() || s.dab() && !s.name.isEmpty()) out.add(s);
            }
            return out;
        } catch (Throwable e) {
            return null;   // file rotto: si ignora
        }
    }

    /** Voci che MG4 Radio non usa (AM del launcher): si riscrivono tali e quali, mai perse. */
    private static List<JSONObject> others(byte[] b) {
        List<JSONObject> out = new ArrayList<>();
        if (b == null) return out;
        try {
            JSONArray a = new JSONObject(new String(b, "UTF-8")).optJSONArray("stazioni");
            if (a != null) for (int i = 0; i < a.length(); i++) {
                JSONObject o = a.optJSONObject(i);
                if (o != null && o.optInt("band", 1) != 1 && o.optInt("band", 1) != 4) out.add(o);
            }
        } catch (Throwable ignored) {
        }
        return out;
    }

    /** 0.1.1: stesso involucro del launcher ({"formato":1,"stazioni":[…]}), più l'app che ha scritto. */
    private static byte[] toJson(List<Stazione> l, List<JSONObject> keep) throws Exception {
        JSONArray a = new JSONArray();
        for (JSONObject o : keep) a.put(o);
        for (Stazione s : l) a.put(s.toJson());
        return new JSONObject().put("formato", FORMAT).put("app", "com.mg4.radio").put("stazioni", a).toString(1).getBytes("UTF-8");
    }

    interface Work {
        void run() throws Exception;
    }

    /** Esegue w tenendo il blocco MG4/.lock (lo stesso dei launcher): pacchetti dei loghi e indice. */
    static synchronized void locked(Context c, Work w) throws Exception {
        File lockFile = usable(c) ? new File(root(), ".lock") : new File(c.getFilesDir(), ".lock");
        try (RandomAccessFile raf = new RandomAccessFile(lockFile, "rw"); FileChannel fc = raf.getChannel()) {
            FileLock lock = null;
            for (int i = 0; i < 50 && lock == null; i++) {   // al massimo 5 s se l'altra app sta scrivendo
                lock = fc.tryLock();
                if (lock == null) Thread.sleep(100);
            }
            if (lock == null) throw new IllegalStateException("cartella comune occupata");
            try {
                w.run();
            } finally {
                lock.release();
            }
        }
    }

    /** Rilegge, applica la modifica e salva, tenendo il blocco MG4/.lock. */
    private static synchronized boolean update(Context c, String name, Change ch) {
        File f = file(c, name);
        File lockFile = usable(c) ? new File(root(), ".lock") : new File(c.getFilesDir(), ".lock");
        try (RandomAccessFile raf = new RandomAccessFile(lockFile, "rw"); FileChannel fc = raf.getChannel()) {
            FileLock lock = null;
            for (int i = 0; i < 20 && lock == null; i++) {   // al massimo 2 s di attesa se l'altra app sta scrivendo
                lock = fc.tryLock();
                if (lock == null) Thread.sleep(100);
            }
            if (lock == null) throw new IllegalStateException("cartella comune occupata");
            try {
                List<Stazione> list = loadFile(f);
                List<JSONObject> keep = others(read(f));
                if (!ch.apply(list)) return true;
                writeAtomic(f, toJson(list, keep));
            } finally {
                lock.release();
            }
            return true;
        } catch (Throwable e) {
            Diag.error("radio.condivisa." + name, e.getClass().getSimpleName() + (e.getMessage() == null ? "" : " " + e.getMessage()));
            return false;
        }
    }

    /** Scrive in un file temporaneo nella stessa cartella, tiene la copia buona e rinomina: mai un file a metà. */
    static void writeAtomic(File f, byte[] data) throws Exception {
        File dir = f.getParentFile();
        if (dir != null) //noinspection ResultOfMethodCallIgnored
            dir.mkdirs();
        File tmp = new File(dir, f.getName() + ".tmp-" + android.os.Process.myPid());
        try (FileOutputStream o = new FileOutputStream(tmp)) {
            o.write(data);
            o.getFD().sync();
        }
        if (f.exists()) {
            File bak = new File(f.getPath() + ".bak");
            //noinspection ResultOfMethodCallIgnored
            bak.delete();
            //noinspection ResultOfMethodCallIgnored
            f.renameTo(bak);
        }
        if (!tmp.renameTo(f)) throw new IllegalStateException("rinomina non riuscita");
    }

    static byte[] read(File f) {
        if (f == null || !f.isFile() || f.length() > 4_000_000) return null;
        try (FileInputStream in = new FileInputStream(f)) {
            byte[] b = new byte[(int) f.length()];
            int off = 0, n;
            while (off < b.length && (n = in.read(b, off, b.length - off)) > 0) off += n;
            return off == b.length ? b : null;
        } catch (Throwable e) {
            return null;
        }
    }

    /** Per la diagnostica: numeri nei file comuni. */
    static String counts(Context c) {
        return "preferiti " + favorites(c).size() + " · elenco DAB " + dabList(c).size() + " · elenco FM (app) " + fmList(c).size();
    }

    static List<Stazione> empty() {
        return Collections.emptyList();
    }
}
