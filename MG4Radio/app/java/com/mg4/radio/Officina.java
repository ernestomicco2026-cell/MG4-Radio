// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright © 2026 ernestomicco2026-cell e gli autori dei contributi
package com.mg4.radio;

import android.content.Context;
import android.content.SharedPreferences;
import android.database.ContentObserver;
import android.os.Handler;
import android.os.Looper;
import android.provider.Settings;

import java.text.SimpleDateFormat;
import java.util.Date;
import java.util.Locale;

/**
 * 0.1.7: modalità officina (Impostazioni → Sistema, 1 / 3 / 7 giorni e «Termina», come il launcher). In officina si apre
 * la radio originale (nessuna sostituzione, chiave mg4_radio_attiva a 0), niente aggiornamenti automatici, niente avvisi
 * e niente verifica automatica. Alla scadenza torna tutto da solo, anche dopo un riavvio (la scadenza è un'ora UTC).
 * Officina comune con MG4 Store: Settings.Global «mg4_officina_fino», scritta solo dallo Store; MG4 Radio la legge
 * all'avvio e la segue con un ContentObserver. L'officina propria di MG4 Radio non scrive mai quella chiave.
 */
final class Officina {
    static final String KEY_COMUNE = "mg4_officina_fino";
    private static final String P_FINO = "officina_fino";
    private static final Handler MAIN = new Handler(Looper.getMainLooper());
    private static volatile String lastFonte;   // ultimo stato scritto nel log (null = non attiva)
    private static volatile boolean observing, known;
    private static Runnable expiry;

    private Officina() {
    }

    private static SharedPreferences sp(Context c) {
        return Memoria.prefs(c, "officina");   // 0.1.8: memoria protetta (leggibile prima dello sblocco)
    }

    static long propria(Context c) {
        return sp(c).getLong(P_FINO, 0);
    }

    static String comuneRaw(Context c) {
        try {
            return Settings.Global.getString(c.getContentResolver(), KEY_COMUNE);
        } catch (Throwable e) {
            return null;
        }
    }

    static long comune(Context c) {
        return OfficinaStato.leggiComune(comuneRaw(c));
    }

    static boolean active(Context c) {
        return OfficinaStato.attiva(propria(c), comune(c), System.currentTimeMillis());
    }

    static boolean ownActive(Context c) {
        return propria(c) > System.currentTimeMillis();
    }

    static long until(Context c) {
        return OfficinaStato.fine(propria(c), comune(c), System.currentTimeMillis());
    }

    /** Data per l'utente (gg/mm). */
    static String date(long ms) {
        return new SimpleDateFormat("dd/MM", Locale.US).format(new Date(ms));
    }

    private static String when(long ms) {
        return new SimpleDateFormat("dd/MM HH:mm", Locale.US).format(new Date(ms));
    }

    static void start(Context c, int days) {
        long until = OfficinaStato.scadenza(System.currentTimeMillis(), days);
        sp(c).edit().putLong(P_FINO, until).commit();
        Store.event(c, "officina: attivata da MG4 Radio per " + days + " giorni, fino al " + when(until));
        check(c, "attivata a mano");
    }

    static void stop(Context c) {
        sp(c).edit().remove(P_FINO).commit();
        Store.event(c, "officina: terminata a mano (MG4 Radio)" + (comune(c) > System.currentTimeMillis() ? " · resta quella comune di MG4 Store" : ""));
        check(c, "terminata a mano");
    }

    /** All'avvio del servizio: lettura della chiave comune e osservazione dei suoi cambi. */
    static synchronized void observe(Context c) {
        Context app = c.getApplicationContext();
        if (!observing) {
            try {
                app.getContentResolver().registerContentObserver(Settings.Global.getUriFor(KEY_COMUNE), false,
                        new ContentObserver(MAIN) {
                            @Override
                            public void onChange(boolean self) {
                                Store.event(app, "officina: chiave comune " + KEY_COMUNE + " cambiata = " + show(comuneRaw(app)));
                                check(app, "chiave comune cambiata");
                            }
                        });
                observing = true;
            } catch (Throwable e) {
                Store.event(app, "officina: chiave comune non osservabile (" + e.getClass().getSimpleName() + "), si legge a ogni controllo");
            }
        }
        check(app, "avvio");
    }

    private static String show(String raw) {
        return raw == null ? "assente" : raw.trim().isEmpty() ? "vuota" : raw.trim();
    }

    /** Ricontrolla lo stato: scrive nel log i cambi (attivata, finita), rimette la chiave e prepara la scadenza. */
    static synchronized void check(Context c, String why) {
        Context app = c.getApplicationContext();
        long now = System.currentTimeMillis(), p = propria(app), k = comune(app);
        String f = OfficinaStato.fonte(p, k, now);
        if (!known || (f == null ? lastFonte != null : !f.equals(lastFonte))) {
            if (f != null) Store.event(app, "officina: attiva (fonte " + f + ") fino al " + when(OfficinaStato.fine(p, k, now)) + " · " + why);
            else if (known || p > 0) Store.event(app, "officina: non attiva · " + (p > 0 && p <= now ? "scaduta, tutto torna come prima" : why));
            known = true;
            lastFonte = f;
            Guardiano.updateKey(app, f == null ? "officina finita" : "officina");
        }
        if (p > 0 && p <= now) sp(app).edit().remove(P_FINO).apply();   // propria scaduta: si pulisce
        if (expiry != null) MAIN.removeCallbacks(expiry);
        expiry = null;
        if (f != null) {
            long end = OfficinaStato.fine(p, k, now), wait = Math.max(1000, end - now + 1000);
            if (wait < 8L * 24 * 3600_000L) {   // la scadenza arriva da sola anche senza tocchi (e al riavvio con check)
                expiry = () -> check(app, "scadenza");
                MAIN.postDelayed(expiry, wait);
            }
        }
    }

    /** verifica.officina */
    static String line(Context c) {
        long now = System.currentTimeMillis(), p = propria(c), k = comune(c);
        String f = OfficinaStato.fonte(p, k, now);
        String raw = show(comuneRaw(c));
        if (f == null) return Controlli.SI + " non attiva · chiave comune " + KEY_COMUNE + " = " + raw
                + (observing ? " (osservata)" : " (non osservata)");
        return Controlli.SI + " attiva, fonte " + f + " fino al " + when(OfficinaStato.fine(p, k, now))
                + " · radio originale, niente aggiornamenti automatici né avvisi · chiave comune = " + raw
                + " · chiave mg4_radio_attiva = " + Guardiano.keyValue(c);
    }
}
