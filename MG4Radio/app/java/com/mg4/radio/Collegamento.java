// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright © 2026 ernestomicco2026-cell e gli autori dei contributi
package com.mg4.radio;

import android.content.ContentProvider;
import android.content.ContentValues;
import android.content.Context;
import android.database.Cursor;
import android.database.MatrixCursor;
import android.net.Uri;
import android.os.Handler;
import android.os.Looper;
import android.os.ParcelFileDescriptor;
import android.os.SystemClock;

import java.io.File;
import java.io.FileNotFoundException;
import java.text.SimpleDateFormat;
import java.util.Date;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

/**
 * 0.1.9: collegamento con il launcher MG4 (MG4 Radio è la fonte). ContentProvider esportato e protetto dal permesso
 * «signature» com.mg4.radio.permission.COLLEGAMENTO (solo app firmate con la stessa chiave: i launcher MG4).
 * <ul>
 *   <li>/stato: una riga (banda, frequenza, id DAB, nome già pulito, testo RDS/DLS, in riproduzione, preferita, logo,
 *       genere);</li>
 *   <li>/preferite: nell'ordine di MG4 Radio;</li>
 *   <li>/logo/&lt;chiave&gt;: il file del logo, sola lettura, con lo stesso abbinamento della schermata.</li>
 * </ul>
 * notifyChange su /stato e /preferite a ogni cambio, al più ogni 250 ms. Chi legge fa leggere la radio anche a schermata
 * chiusa per 60 s (decisione di Ernesto del 27/12): senza launcher che legge, nessuna lettura in più. Niente dati personali.
 * Contratto in docs/collegamento-launcher.md. Il provider gira anche prima dello sblocco: nessuna memoria cifrata (i
 * loghi arrivano solo dopo lo sblocco).
 */
public final class Collegamento extends ContentProvider {
    static final Uri BASE = Uri.parse("content://" + CollegamentoRegole.AUTHORITY);
    static final Uri STATO = Uri.withAppendedPath(BASE, "stato"), PREFERITE = Uri.withAppendedPath(BASE, "preferite");
    static final String[] COL_STATO = {"banda", "frequenza", "sid", "eid", "indice", "canale", "nome", "testo",
            "in_riproduzione", "preferita", "logo", "genere", "pty", "pronta"};
    static final String[] COL_PREF = {"posizione", "nome", "banda", "frequenza", "sid", "eid", "indice", "canale", "logo"};
    private static final long REMOTE_MS = 60_000;
    private static final Handler MAIN = new Handler(Looper.getMainLooper());

    private static volatile long lastNotify, lastNotifyWall;
    private static volatile String lastSig = "", lastFavSig = "";
    private static volatile boolean pending;
    private static final Map<String, Long> firstRead = new HashMap<>();
    private static volatile String lastReader = "";
    /** Ultime stazioni viste, per trovare il logo dalla chiave. */
    private static final Map<String, Stazione> byKey = new HashMap<>();

    @Override
    public boolean onCreate() {
        return true;   // niente memoria cifrata qui: il provider parte con il processo, anche prima dello sblocco
    }

    private static String day() {
        return new SimpleDateFormat("yyyy-MM-dd", Locale.US).format(new Date());
    }

    private void reader(Context c, String what) {
        String pkg = getCallingPackage();
        if (pkg == null) pkg = "?";
        lastReader = pkg;
        synchronized (firstRead) {
            if (!firstRead.containsKey(pkg)) {
                firstRead.put(pkg, System.currentTimeMillis());
                Store.event(c, "collegamento.launcher = " + pkg + " · prima lettura (" + what + ")");
            }
        }
        Radio.get(c).remote(REMOTE_MS);   // letture solo finché un launcher legge
    }

    @Override
    public Cursor query(Uri uri, String[] projection, String selection, String[] args, String sort) {
        Context c = getContext();
        if (c == null) return null;
        String p = uri.getPath() == null ? "" : uri.getPath();
        Radio r = Radio.get(c);
        Radio.Stato s = r.state();
        if (p.startsWith("/stato")) {
            reader(c, "stato");
            MatrixCursor m = new MatrixCursor(COL_STATO, 1);
            Stazione cur = s.current;
            if (cur != null) {
                remember(cur);
                m.addRow(new Object[]{cur.dab() ? "DAB" : "FM", cur.dab() ? 0 : cur.khz, cur.sid, cur.eid, cur.index, cur.channel,
                        cur.name, cur.text == null ? "" : cur.text, s.playing ? 1 : 0, r.isFavorite(cur) ? 1 : 0, logoUri(c, cur),
                        CollegamentoRegole.genere(cur.genre()), cur.pty, s.why == Radio.OK ? 1 : 0});
            } else {
                m.addRow(new Object[]{"", 0, 0, 0, 0, 0, "", "", s.playing ? 1 : 0, 0, "", "", 0, s.why == Radio.OK ? 1 : 0});
            }
            m.setNotificationUri(c.getContentResolver(), STATO);
            return m;
        }
        if (p.startsWith("/preferite")) {
            reader(c, "preferite");
            MatrixCursor m = new MatrixCursor(COL_PREF);
            List<Stazione> fav = s.favorites;
            int i = 0;
            for (Stazione f : fav) {
                remember(f);
                m.addRow(new Object[]{i++, f.name, f.dab() ? "DAB" : "FM", f.dab() ? 0 : f.khz, f.sid, f.eid, f.index, f.channel,
                        logoUri(c, f)});
            }
            m.setNotificationUri(c.getContentResolver(), PREFERITE);
            return m;
        }
        return null;
    }

    private static void remember(Stazione s) {
        synchronized (byKey) {
            if (byKey.size() > 300) byKey.clear();
            byKey.put(s.logoKey(), s);
        }
    }

    /** uri del logo (vuoto se la stazione non ha logo o prima dello sblocco). */
    private static String logoUri(Context c, Stazione s) {
        if (!Memoria.sbloccato(c)) return "";   // prima dello sblocco niente file (e niente Loghi)
        try {
            return Loghi.get(c).fileFor(s) == null ? "" : Uri.withAppendedPath(BASE, "logo/" + Uri.encode(s.logoKey())).toString();
        } catch (Throwable e) {
            return "";
        }
    }

    @Override
    public ParcelFileDescriptor openFile(Uri uri, String mode) throws FileNotFoundException {
        Context c = getContext();
        if (c == null || !"r".equals(mode)) throw new FileNotFoundException("solo lettura");
        String p = uri.getPath() == null ? "" : uri.getPath();
        if (!p.startsWith("/logo/")) throw new FileNotFoundException(p);
        if (!Memoria.sbloccato(c)) throw new FileNotFoundException("prima dello sblocco");
        Stazione s;
        synchronized (byKey) {
            s = byKey.get(uri.getLastPathSegment());
        }
        File f = s == null ? null : Loghi.get(c).fileFor(s);
        if (f == null || !f.isFile()) throw new FileNotFoundException("nessun logo");
        return ParcelFileDescriptor.open(f, ParcelFileDescriptor.MODE_READ_ONLY);
    }

    @Override
    public String getType(Uri uri) {
        String p = uri.getPath() == null ? "" : uri.getPath();
        if (p.startsWith("/logo/")) return "image/*";
        return "vnd.android.cursor." + (p.startsWith("/preferite") ? "dir" : "item") + "/vnd.com.mg4.radio." + (p.startsWith("/preferite") ? "preferite" : "stato");
    }

    @Override
    public Uri insert(Uri uri, ContentValues values) {
        return null;   // sola lettura
    }

    @Override
    public int delete(Uri uri, String selection, String[] args) {
        return 0;
    }

    @Override
    public int update(Uri uri, ContentValues values, String selection, String[] args) {
        return 0;
    }

    // ---- notifiche -------------------------------------------------------------------------------------------------

    /** Da Radio.refreshNow: se /stato o /preferite cambiano, notifyChange (al più ogni 250 ms). */
    static void changed(Context c, Radio.Stato s) {
        Context app = c.getApplicationContext();
        Stazione cur = s.current;
        String sig = (cur == null ? "-" : cur.band + "|" + cur.khz + "|" + cur.sid + "|" + cur.name + "|" + cur.text + "|" + cur.pty)
                + "|" + s.playing + "|" + s.why + "|" + (cur != null && Radio.peek() != null && Radio.peek().isFavorite(cur));
        StringBuilder fb = new StringBuilder();
        for (Stazione f : s.favorites) fb.append(f.band).append(f.khz).append(f.sid).append(f.name).append(';');
        boolean st = !sig.equals(lastSig), fav = !fb.toString().equals(lastFavSig);
        if (!st && !fav) return;
        lastSig = sig;
        lastFavSig = fb.toString();
        long wait = CollegamentoRegole.ritardo(lastNotify, SystemClock.uptimeMillis());
        if (wait == 0) notifyNow(app, st, fav);
        else if (!pending) {
            pending = true;
            MAIN.postDelayed(() -> {
                pending = false;
                notifyNow(app, true, true);
            }, wait);
        }
    }

    private static void notifyNow(Context c, boolean st, boolean fav) {
        lastNotify = SystemClock.uptimeMillis();
        lastNotifyWall = System.currentTimeMillis();
        try {
            if (st) c.getContentResolver().notifyChange(STATO, null);
            if (fav) c.getContentResolver().notifyChange(PREFERITE, null);
        } catch (Throwable ignored) {
        }
    }

    /** verifica.collegamento */
    @SuppressWarnings("deprecation")
    static String line(Context c) {
        boolean reg = false, perm = false;
        try {
            reg = c.getPackageManager().resolveContentProvider(CollegamentoRegole.AUTHORITY, 0) != null;
        } catch (Throwable ignored) {
        }
        try {
            android.content.pm.PermissionInfo pi = c.getPackageManager().getPermissionInfo(CollegamentoRegole.PERMESSO, 0);
            perm = pi != null && (pi.protectionLevel & android.content.pm.PermissionInfo.PROTECTION_MASK_BASE)
                    == android.content.pm.PermissionInfo.PROTECTION_SIGNATURE;
        } catch (Throwable ignored) {
        }
        String last = lastNotifyWall == 0 ? "mai" : new SimpleDateFormat("dd/MM HH:mm:ss", Locale.US).format(new Date(lastNotifyWall));
        return (reg && perm ? Controlli.SI : Controlli.NO) + " provider " + (reg ? "registrato" : "NON registrato") + " · permesso "
                + (perm ? "signature" : "non trovato") + " · ultimo notifyChange " + last
                + " · ultimo launcher " + (lastReader.isEmpty() ? "nessuno" : lastReader) + " · " + Comandi.countLine(c);
    }
}
