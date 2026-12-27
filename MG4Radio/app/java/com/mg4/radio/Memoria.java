// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright © 2026 ernestomicco2026-cell e gli autori dei contributi
package com.mg4.radio;

import android.content.Context;
import android.content.SharedPreferences;
import android.os.Build;
import android.os.UserManager;

import java.util.Map;
import java.util.Set;

/**
 * 0.1.8 (crash all'accensione della 0.1.7): preferenze dell'app nella memoria protetta del dispositivo, leggibile anche
 * prima dello sblocco. Le preferenze che la 0.1.7 teneva nella memoria cifrata («officina», «novita», «mg4radio_tema»)
 * si spostano una volta sola, appena l'utente è sbloccato. Ogni accesso alla memoria cifrata passa da {@link #cifrata}:
 * prima dello sblocco si rifiuta e si annota (verifica.avvioBloccato).
 */
final class Memoria {
    private static final String P = "mg4radio_memoria";
    private static final String K_ACCESSI = "accessi_cifrata", K_BLOCCATO = "avvio_bloccato";

    private Memoria() {
    }

    static boolean sbloccato(Context c) {
        if (Build.VERSION.SDK_INT < 24) return true;
        try {
            UserManager um = (UserManager) c.getSystemService(Context.USER_SERVICE);
            return um == null || um.isUserUnlocked();
        } catch (Throwable e) {
            return false;   // nel dubbio: bloccato (si rimanda, niente crash)
        }
    }

    private static Context dp(Context c) {
        Context a = c.getApplicationContext();
        if (a == null) a = c;
        return a.createDeviceProtectedStorageContext();
    }

    private static SharedPreferences mine(Context c) {
        return dp(c).getSharedPreferences(P, Context.MODE_PRIVATE);
    }

    /** Preferenze nella memoria protetta, con lo spostamento una tantum di quelle vecchie quando si è sbloccati. */
    static synchronized SharedPreferences prefs(Context c, String name) {
        SharedPreferences de = dp(c).getSharedPreferences(name, Context.MODE_PRIVATE);
        SharedPreferences m = mine(c);
        if (Sblocco.spostaVecchie(sbloccato(c), m.getBoolean("spostato_" + name, false))) {
            int n = 0;
            try {
                Context ce = c.getApplicationContext();
                SharedPreferences old = ce.getSharedPreferences(name, Context.MODE_PRIVATE);
                Map<String, Object> move = Sblocco.daSpostare(old.getAll(), de.getAll());
                SharedPreferences.Editor ed = de.edit();
                for (Map.Entry<String, Object> e : move.entrySet()) {
                    Object v = e.getValue();
                    if (v instanceof Long) ed.putLong(e.getKey(), (Long) v);
                    else if (v instanceof Integer) ed.putInt(e.getKey(), (Integer) v);
                    else if (v instanceof Boolean) ed.putBoolean(e.getKey(), (Boolean) v);
                    else if (v instanceof Float) ed.putFloat(e.getKey(), (Float) v);
                    else if (v instanceof String) ed.putString(e.getKey(), (String) v);
                    else if (v instanceof Set) {
                        @SuppressWarnings("unchecked") Set<String> s = (Set<String>) v;
                        ed.putStringSet(e.getKey(), s);
                    } else continue;
                    n++;
                }
                ed.commit();
                if (!old.getAll().isEmpty()) old.edit().clear().commit();
                ce.deleteSharedPreferences(name);
                m.edit().putBoolean("spostato_" + name, true).apply();
                if (n > 0) Store.event(c, "memoria: «" + name + "» spostata nella memoria protetta (" + n + " valori)");
            } catch (Throwable e) {
                Store.event(c, "memoria: spostamento di «" + name + "» non riuscito " + e.getClass().getSimpleName() + ", si riprova");
            }
        }
        return de;
    }

    /**
     * Si può toccare la memoria cifrata (file e cache dell'app)? Prima dello sblocco no: si annota cosa l'ha chiesto,
     * così verifica.avvioBloccato lo mostra.
     */
    static boolean cifrata(Context c, String cosa) {
        if (Sblocco.memoriaCifrata(sbloccato(c))) return true;
        SharedPreferences m = mine(c);
        String now = m.getString(K_ACCESSI, "");
        if (!Sblocco.elenco(now).contains(cosa)) m.edit().putString(K_ACCESSI, now.isEmpty() ? cosa : now + "|" + cosa).apply();
        return false;
    }

    /**
     * All'avvio (ricevitore o servizio): a un nuovo avvio del sistema si azzera l'elenco degli accessi; si annota se
     * questo avvio è passato prima dello sblocco.
     */
    static synchronized void avvio(Context c) {
        boolean locked = !sbloccato(c);
        long boot = System.currentTimeMillis() - android.os.SystemClock.elapsedRealtime();
        SharedPreferences m = mine(c);
        SharedPreferences.Editor ed = m.edit();
        if (!Sblocco.stessoAvvio(boot, m.getLong("accensione", 0)))
            ed.putLong("accensione", boot).putString(K_ACCESSI, "").putBoolean(K_BLOCCATO, locked);
        else if (locked) ed.putBoolean(K_BLOCCATO, true);
        ed.commit();
    }

    /** verifica.avvioBloccato */
    static String riga(Context c) {
        SharedPreferences m = mine(c);
        return Sblocco.riga(m.getBoolean(K_BLOCCATO, false), Sblocco.elenco(m.getString(K_ACCESSI, "")));
    }

    static boolean ok(Context c) {
        return Sblocco.elenco(mine(c).getString(K_ACCESSI, "")).isEmpty();
    }
}
