// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright © 2026 ernestomicco2026-cell e gli autori dei contributi
package com.mg4.radio;

import android.content.Context;
import android.content.SharedPreferences;
import android.os.SystemClock;

import org.json.JSONArray;
import org.json.JSONObject;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

/**
 * 0.1.3: stazioni più ascoltate, per la striscia in basso quando non ci sono preferiti. Si conta solo a schermata aperta
 * (lo stato arriva solo così) e solo con la radio in onda. Restano nella memoria dell'app, non nella cartella comune:
 * nessun altro le legge e nei log non vanno.
 */
final class Ascolti {
    private static final int KEEP = 30, MIN_S = 60;
    private static final long MAX_STEP_MS = 30_000, SAVE_MS = 60_000;

    private static List<Entry> cache;
    private static Stazione lastSt;
    private static long lastAt, lastSave;

    private static final class Entry {
        Stazione st;
        long seconds, at;
    }

    private Ascolti() {
    }

    private static SharedPreferences sp(Context c) {
        return c.getApplicationContext().createDeviceProtectedStorageContext()
                .getSharedPreferences("mg4radio-ascolti", Context.MODE_PRIVATE);
    }

    /** Chiamata a ogni nuovo stato (thread principale). */
    static synchronized void seen(Context c, Stazione cur, boolean playing) {
        long now = SystemClock.uptimeMillis();
        boolean same = cur != null && lastSt != null && cur.same(lastSt);
        if (same && playing && lastAt > 0) {
            long step = Math.min(MAX_STEP_MS, now - lastAt);
            if (step > 0) add(c, cur, step);
        }
        if (!same && lastSt != null) save(c);
        lastSt = playing && cur != null ? cur.copy() : null;
        lastAt = lastSt == null ? 0 : now;
        if (now - lastSave > SAVE_MS) save(c);
    }

    /** Le più ascoltate, dalla più ascoltata (almeno un minuto). */
    static synchronized List<Stazione> top(Context c, int n) {
        List<Entry> l = new ArrayList<>(load(c));
        Collections.sort(l, (a, b) -> Long.compare(b.seconds, a.seconds));
        List<Stazione> out = new ArrayList<>();
        for (Entry e : l) {
            if (e.seconds < MIN_S) continue;
            out.add(e.st);
            if (out.size() >= n) break;
        }
        return out;
    }

    private static void add(Context c, Stazione s, long ms) {
        List<Entry> l = load(c);
        Entry hit = null;
        for (Entry e : l) if (e.st.same(s)) hit = e;
        if (hit == null) {
            hit = new Entry();
            hit.st = s.copy();
            hit.st.text = "";
            hit.st.signal = -1;
            l.add(hit);
        } else if (!s.name.isEmpty()) {
            hit.st.name = s.name;   // nome aggiornato (l'RDS a volte arriva dopo)
        }
        hit.seconds += Math.max(1, ms / 1000);
        hit.at = System.currentTimeMillis();
    }

    private static List<Entry> load(Context c) {
        if (cache != null) return cache;
        cache = new ArrayList<>();
        try {
            JSONArray a = new JSONArray(sp(c).getString("elenco", "[]"));
            for (int i = 0; i < a.length(); i++) {
                JSONObject o = a.getJSONObject(i);
                Entry e = new Entry();
                e.st = Stazione.fromJson(o.getJSONObject("st"));
                e.st.secId = o.optInt("secId");
                e.seconds = o.optLong("s");
                e.at = o.optLong("at");
                if (e.st.valid() || e.st.dab() && !e.st.name.isEmpty()) cache.add(e);
            }
        } catch (Throwable e) {
            cache.clear();
        }
        return cache;
    }

    private static void save(Context c) {
        lastSave = SystemClock.uptimeMillis();
        List<Entry> l = load(c);
        if (l.size() > KEEP) {   // si tengono le più ascoltate
            Collections.sort(l, (a, b) -> Long.compare(b.seconds, a.seconds));
            while (l.size() > KEEP) l.remove(l.size() - 1);
        }
        try {
            JSONArray a = new JSONArray();
            for (Entry e : l) a.put(new JSONObject().put("st", e.st.toJson()).put("secId", e.st.secId).put("s", e.seconds).put("at", e.at));
            sp(c).edit().putString("elenco", a.toString()).apply();
        } catch (Throwable ignored) {
        }
    }

    /** Solo per le prove. */
    static synchronized void reset(Context c) {
        cache = null;
        lastSt = null;
        lastAt = 0;
        sp(c).edit().clear().commit();
    }
}
