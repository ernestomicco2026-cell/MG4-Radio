// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright © 2026 ernestomicco2026-cell e gli autori dei contributi
package com.mg4.radio;

import android.content.Context;
import android.content.SharedPreferences;
import android.content.pm.PackageManager;
import android.database.ContentObserver;
import android.os.Handler;
import android.os.Looper;
import android.provider.Settings;

import java.text.SimpleDateFormat;
import java.util.Date;
import java.util.Locale;

/**
 * 0.1.9 (Regola Officina comune, sostituisce l'officina propria della 0.1.7): una sola officina per tutte le app MG4.
 * Settings.Global «mg4_officina_fino» (ms UTC come testo) e «mg4_officina_da» (pacchetto, solo per i log). Qualunque
 * app MG4 la accende e la spegne, Store compreso; MG4 Radio la scrive con WRITE_SECURE_SETTINGS (firma platform).
 * Si legge all'avvio e si segue con un ContentObserver (Settings.Global si legge anche prima dello sblocco).
 * In officina: radio originale (niente sostituzione, chiave mg4_radio_attiva a 0), niente aggiornamenti, Novità e
 * avvisi, niente verifica automatica, Radio Fix tolta e rimessa alla fine (vedi {@link RadioFix}).
 */
final class Officina {
    static final String KEY_COMUNE = "mg4_officina_fino", KEY_DA = "mg4_officina_da";
    private static final String P_VECCHIA = "officina_fino", P_GIORNO = "officina_riga_giorno";
    private static final Handler MAIN = new Handler(Looper.getMainLooper());
    private static volatile Boolean lastActive;
    private static volatile boolean observing;
    private static Runnable expiry;

    private Officina() {
    }

    private static SharedPreferences sp(Context c) {
        return Memoria.prefs(c, "officina");   // memoria protetta (leggibile prima dello sblocco)
    }

    static String comuneRaw(Context c) {
        try {
            return Settings.Global.getString(c.getContentResolver(), KEY_COMUNE);
        } catch (Throwable e) {
            return null;
        }
    }

    static String da(Context c) {
        try {
            String s = Settings.Global.getString(c.getContentResolver(), KEY_DA);
            return s == null || s.trim().isEmpty() ? "?" : s.trim();
        } catch (Throwable e) {
            return "?";
        }
    }

    static long comune(Context c) {
        return OfficinaStato.leggiComune(comuneRaw(c));
    }

    static boolean active(Context c) {
        return OfficinaStato.attiva(comune(c), System.currentTimeMillis());
    }

    static long until(Context c) {
        long k = comune(c);
        return k > System.currentTimeMillis() ? k : 0;
    }

    /** Si può scrivere la chiave comune (WRITE_SECURE_SETTINGS concesso alla firma platform). */
    static boolean canWrite(Context c) {
        try {
            return c.checkCallingOrSelfPermission(android.Manifest.permission.WRITE_SECURE_SETTINGS) == PackageManager.PERMISSION_GRANTED;
        } catch (Throwable e) {
            return false;
        }
    }

    /** Data per l'utente (gg/mm). */
    static String date(long ms) {
        return new SimpleDateFormat("dd/MM", Locale.US).format(new Date(ms));
    }

    /** Ora per l'utente (HH:mm). */
    static String time(long ms) {
        return new SimpleDateFormat("HH:mm", Locale.US).format(new Date(ms));
    }

    private static String when(long ms) {
        return new SimpleDateFormat("dd/MM/yyyy HH:mm", Locale.US).format(new Date(ms));
    }

    private static boolean write(Context c, String fino, String why) {
        try {
            Settings.Global.putString(c.getContentResolver(), KEY_COMUNE, fino);
            Settings.Global.putString(c.getContentResolver(), KEY_DA, c.getPackageName());
            return true;
        } catch (Throwable e) {
            Store.event(c, "officina.stato = chiave non scritta (" + why + "): " + e.getClass().getSimpleName() + " · resta «Apri MG4 Store»");
            return false;
        }
    }

    /** Attiva per tutte le app MG4. false se la chiave non si scrive. */
    static boolean start(Context c, int days) {
        long until = OfficinaStato.scadenza(System.currentTimeMillis(), days);
        if (!write(c, String.valueOf(until), "attiva")) return false;
        check(c, "attivata da MG4 Radio per " + days + " giorni");
        return true;
    }

    /** «Termina»: scrive «0» per tutte le app MG4. */
    static boolean stop(Context c) {
        if (!write(c, "0", "Termina")) return false;
        check(c, "Termina");
        return true;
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
                                check(app, "chiave comune cambiata");
                            }
                        });
                observing = true;
            } catch (Throwable e) {
                Store.event(app, "officina.stato = chiave non osservabile (" + e.getClass().getSimpleName() + "), si legge a ogni controllo");
            }
        }
        check(app, "avvio");
    }

    static boolean observing() {
        return observing;
    }

    /** Passaggio dalla vecchia officina propria (una volta): si scrive la sua fine nella chiave comune se è più lontana. */
    private static void migrate(Context app) {
        SharedPreferences sp = sp(app);
        if (!sp.contains(P_VECCHIA)) return;
        long old = sp.getLong(P_VECCHIA, 0), now = System.currentTimeMillis();
        long put = OfficinaStato.daPassare(old, comune(app), now);
        if (put > 0 && write(app, String.valueOf(put), "passaggio dalla vecchia officina"))
            Store.event(app, "officina.stato = vecchia officina di MG4 Radio passata alla comune, fino al " + when(put));
        else Store.event(app, "officina.stato = vecchia officina di MG4 Radio tolta (" + (old <= now ? "già scaduta" : "la comune finisce dopo") + ")");
        sp.edit().remove(P_VECCHIA).apply();
    }

    /** Ricontrolla lo stato: righe di log ai cambi, chiave della radio, Radio Fix e scadenza. */
    static synchronized void check(Context c, String why) {
        Context app = c.getApplicationContext();
        migrate(app);
        long now = System.currentTimeMillis(), k = comune(app);
        boolean on = OfficinaStato.attiva(k, now);
        if (lastActive == null || lastActive != on) {
            if (on) Store.event(app, "officina.stato = accesa da " + da(app) + " fino al " + when(k) + " · " + why);
            else if (lastActive != null) Store.event(app, "officina.stato = spenta (" + (k > 0 ? "scaduta" : "Termina da " + da(app)) + ")");
            lastActive = on;
            Guardiano.updateKey(app, on ? "officina" : "officina finita");
            RadioFix.onOfficina(app, on);
            sp(app).edit().putString(P_GIORNO, day(now)).apply();
        } else if (on && OfficinaStato.rigaDelGiorno(sp(app).getString(P_GIORNO, ""), day(now))) {
            sp(app).edit().putString(P_GIORNO, day(now)).apply();
            Store.event(app, "officina.stato = accesa fino al " + when(k) + " (riga del giorno)");
        }
        if (expiry != null) MAIN.removeCallbacks(expiry);
        expiry = null;
        if (on) {
            long wait = Math.max(1000, k - now + 1000);
            if (wait < 8L * 24 * 3600_000L) {   // la scadenza arriva da sola (in più c'è il controllo di ogni minuto)
                expiry = () -> check(app, "scadenza");
                MAIN.postDelayed(expiry, wait);
            }
        }
    }

    private static String day(long ms) {
        return new SimpleDateFormat("yyyy-MM-dd", Locale.US).format(new Date(ms));
    }

    private static String show(String raw) {
        return raw == null ? "assente" : raw.trim().isEmpty() ? "vuota" : raw.trim();
    }

    /** verifica.officina */
    static String line(Context c) {
        long now = System.currentTimeMillis(), k = comune(c);
        String base = "chiave " + KEY_COMUNE + " = " + show(comuneRaw(c)) + " · scrivere: " + (canWrite(c) ? "sì" : "no")
                + " · osservatore " + (observing ? "registrato" : "non registrato");
        if (!OfficinaStato.attiva(k, now)) return Controlli.SI + " spenta · " + base;
        return Controlli.SI + " accesa da " + da(c) + " fino al " + when(k) + " · " + base
                + " · fatto: radio originale ridata (chiave mg4_radio_attiva = " + Guardiano.keyValue(c) + "), aggiornamenti e avvisi fermi"
                + RadioFix.officinaNote(c);
    }
}
