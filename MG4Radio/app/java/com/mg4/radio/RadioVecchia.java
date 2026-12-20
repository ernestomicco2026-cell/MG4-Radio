// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright © 2026 ernestomicco2026-cell e gli autori dei contributi
package com.mg4.radio;

import android.app.ActivityManager;
import android.content.Context;
import android.content.SharedPreferences;
import android.os.SystemClock;

import java.io.BufferedReader;
import java.io.InputStreamReader;
import java.text.SimpleDateFormat;
import java.util.Calendar;
import java.util.List;
import java.util.Locale;

/**
 * 0.1.1 (punto 5): protezioni per le radio SAIC, in particolare quelle vecchie (R40-R59, RadioService.*).
 * <ul>
 *   <li>Crash del promemoria DAB (ProgramAlarm.setProgramReminder) nel buffer crash di logcat in QUESTO avvio di Android:
 *   come il launcher (RadioRepair/CrashLog), si legge con READ_LOGS. Se c'è, MG4 Radio non manda nessun comando e non fa la
 *   verifica fino al prossimo avvio. La riparazione (cancellare i dati del servizio) resta SOLO del launcher.</li>
 *   <li>Da quanto tempo è attivo il servizio radio (ActivityManager.getRunningServices): la verifica parte solo dopo
 *   almeno 60 s dall'avvio del servizio.</li>
 * </ul>
 * Solo letture: nessuna chiamata al servizio radio. Thread di lavoro (logcat può metterci un attimo). Riga radio.vecchia.
 */
final class RadioVecchia {
    static final String PKG = "com.saicmotor.service.radio";
    private static final long CHECK_EVERY_MS = 60_000;
    private static volatile long checkedAt = -CHECK_EVERY_MS;
    private static volatile boolean blocked;
    private static volatile String reason = "";

    private RadioVecchia() {
    }

    /** Istante dell'avvio di Android (ora di sistema). */
    static long bootWall() {
        return System.currentTimeMillis() - SystemClock.elapsedRealtime();
    }

    private static SharedPreferences sp(Context c) {
        return c.getApplicationContext().createDeviceProtectedStorageContext().getSharedPreferences("mg4radio_vecchia", Context.MODE_PRIVATE);
    }

    /**
     * true = comandi e verifica fermi fino al prossimo avvio (crash del promemoria DAB in questo avvio). Il blocco resta
     * anche se MG4 Radio si riavvia nello stesso avvio di Android. Solo su SWI68/SWI133.
     */
    static boolean blocked(Context c) {
        if (!Model.saic(c)) return false;
        long boot = bootWall();
        SharedPreferences sp = sp(c);
        if (Math.abs(sp.getLong("avvio", 0) - boot) < 120_000 && sp.getBoolean("fermo", false)) {
            if (!blocked) {
                blocked = true;
                reason = sp.getString("motivo", "crash del promemoria DAB in questo avvio");
            }
            return true;
        }
        if (SystemClock.elapsedRealtime() - checkedAt < CHECK_EVERY_MS) return blocked;
        checkedAt = SystemClock.elapsedRealtime();
        String crash = alarmCrash(boot);
        if (crash != null) {
            blocked = true;
            reason = "crash del promemoria DAB (ProgramAlarm) " + crash;
            sp.edit().putLong("avvio", boot).putBoolean("fermo", true).putString("motivo", reason).apply();
            Diag.put("radio.vecchia", "comandi e verifica fermi fino al prossimo avvio: " + reason
                    + " · la riparazione la fa solo il launcher");
            return true;
        }
        return false;
    }

    static String reason() {
        return reason;
    }

    /** Crash del promemoria DAB del servizio radio in questo avvio ("alle HH:mm:ss"), null se non c'è o non leggibile. */
    private static String alarmCrash(long boot) {
        try {
            Process p = Runtime.getRuntime().exec(new String[]{"logcat", "-d", "-b", "crash", "-v", "time"});
            String found = null;
            try (BufferedReader r = new BufferedReader(new InputStreamReader(p.getInputStream(), "UTF-8"))) {
                String l;
                long stamp = 0;
                boolean radio = false;
                while ((l = r.readLine()) != null) {
                    if (l.contains("FATAL EXCEPTION")) {
                        stamp = parse(l);
                        radio = false;
                    } else if (l.contains("Process: " + PKG + ",") || l.contains("Process: " + PKG + " ")) {
                        radio = true;
                    } else if (radio && l.contains("ProgramAlarm")) {
                        // orologio non impostato ("01-01"): è di questo avvio (il buffer non sopravvive a un riavvio completo)
                        if (stamp == -1 || stamp >= boot - 60_000) {
                            found = stamp <= 0 ? "subito dopo l'avvio" : "alle " + new SimpleDateFormat("HH:mm:ss", Locale.US).format(new java.util.Date(stamp));
                        }
                        radio = false;
                    }
                }
            }
            p.waitFor();
            Diag.put("radio.vecchia.crashlog", "buffer dei crash letto");
            return found;
        } catch (Throwable e) {
            Diag.put("radio.vecchia.crashlog", "buffer dei crash non leggibile (" + e.getClass().getSimpleName() + ")");
            return null;
        }
    }

    /** "MM-dd HH:mm:ss.SSS" di logcat -v time → ms; -1 con l'orologio non impostato (01-01); 0 se non si legge. */
    static long parse(String l) {
        try {
            if (l.length() < 18 || l.charAt(2) != '-' || l.charAt(5) != ' ') return 0;
            if (l.startsWith("01-01")) return -1;
            Calendar c = Calendar.getInstance();
            int year = c.get(Calendar.YEAR);
            java.util.Date d = new SimpleDateFormat("yyyy-MM-dd HH:mm:ss.SSS", Locale.US).parse(year + "-" + l.substring(0, 18));
            if (d == null) return 0;
            long t = d.getTime();
            if (t > System.currentTimeMillis() + 86_400_000L) {   // dicembre letto a gennaio: anno prima
                c.setTime(d);
                c.add(Calendar.YEAR, -1);
                t = c.getTimeInMillis();
            }
            return t;
        } catch (Throwable e) {
            return 0;
        }
    }

    /** Secondi da quando il servizio radio è attivo; -1 se non si sa (servizio non trovato). */
    @SuppressWarnings("deprecation")
    static long serviceUpSeconds(Context c) {
        try {
            ActivityManager am = (ActivityManager) c.getSystemService(Context.ACTIVITY_SERVICE);
            List<ActivityManager.RunningServiceInfo> l = am.getRunningServices(200);
            if (l == null) return -1;
            long since = -1;
            for (ActivityManager.RunningServiceInfo i : l) {
                if (i.service != null && PKG.equals(i.service.getPackageName()) && i.activeSince > 0) {
                    if (since < 0 || i.activeSince < since) since = i.activeSince;
                }
            }
            return since < 0 ? -1 : (SystemClock.elapsedRealtime() - since) / 1000;
        } catch (Throwable e) {
            return -1;
        }
    }
}
