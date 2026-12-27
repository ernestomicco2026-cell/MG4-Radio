// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright © 2026 ernestomicco2026-cell e gli autori dei contributi
package com.mg4.radio;

import android.content.Context;
import android.content.SharedPreferences;
import android.util.Log;

import java.io.File;
import java.io.FileOutputStream;
import java.text.SimpleDateFormat;
import java.util.ArrayDeque;
import java.util.Date;
import java.util.Locale;

/**
 * Impostazioni (in device-protected storage, leggibili anche prima dello sblocco) e diagnostica su file
 * (Android/data/com.mg4.radio/files/diagnostica.txt), come MG4 Clima ed MG4 Energia.
 * Nei log niente dati personali: né telaio, né posizione, né indirizzi o contatti.
 */
public final class Store {
    private static final String TAG = "MG4Radio";

    private Store() {
    }

    private static SharedPreferences sp(Context c) {
        return c.getApplicationContext().createDeviceProtectedStorageContext()
                .getSharedPreferences("mg4radio", Context.MODE_PRIVATE);
    }

    // ---- sostituzione dell'app radio originale --------------------------------------------------------------------

    /** Aprire MG4 Radio al posto dell'app radio originale (solo dopo la verifica riuscita). Di serie accesa. */
    public static boolean replace(Context c) {
        return sp(c).getBoolean("sostituisci", true);
    }

    public static void setReplace(Context c, boolean on) {
        sp(c).edit().putBoolean("sostituisci", on).apply();
    }

    /** Combinazioni "app radio | servizio radio" verificate su quest'auto (verifica riuscita). */
    public static boolean isVerified(Context c, String key) {
        return key != null && ("|" + sp(c).getString("verificate", "") + "|").contains("|" + key.replace('|', '/') + "|");
    }

    public static void addVerified(Context c, String key) {
        if (key == null || key.isEmpty() || isVerified(c, key)) return;
        String k = key.replace('|', '/');
        String old = sp(c).getString("verificate", "");
        sp(c).edit().putString("verificate", old.isEmpty() ? k : old + "|" + k).apply();
    }

    /** Ultimo esito della verifica (testo per le impostazioni e per i log). */
    public static String verifyResult(Context c) {
        return sp(c).getString("esitoVerifica", "");
    }

    public static void setVerifyResult(Context c, String s) {
        sp(c).edit().putString("esitoVerifica", s == null ? "" : s).putLong("verificaAlle", System.currentTimeMillis()).apply();
    }

    public static long verifyAt(Context c) {
        return sp(c).getLong("verificaAlle", 0);
    }

    /** Tentativi automatici della verifica per la combinazione attuale (al massimo 3, poi solo a mano). */
    public static int verifyTries(Context c, String key) {
        return sp(c).getInt("tentativi:" + key, 0);
    }

    public static void setVerifyTries(Context c, String key, int n) {
        sp(c).edit().putInt("tentativi:" + key, n).apply();
    }

    /** Per un po' l'app originale non viene coperta (aperta apposta). */
    public static void bypass(Context c, long ms) {
        sp(c).edit().putLong("bypassFinoA", System.currentTimeMillis() + ms).apply();
    }

    public static boolean bypassed(Context c) {
        return System.currentTimeMillis() < sp(c).getLong("bypassFinoA", 0);
    }

    // ---- radio ----------------------------------------------------------------------------------------------------

    /** Filtro dell'elenco a destra: 0 Preferiti, 1 FM, 2 DAB. */
    public static int listFilter(Context c) {
        return sp(c).getInt("filtro", 0);
    }

    public static void setListFilter(Context c, int f) {
        sp(c).edit().putInt("filtro", f).apply();
    }

    // ---- aspetto ------------------------------------------------------------------------------------------------

    /** Tema: Automatico (come il launcher), Chiaro, Scuro. */
    public static final int THEME_AUTO = 0, THEME_LIGHT = 1, THEME_DARK = 2;

    public static int themeMode(Context c) {
        return sp(c).getInt("temaScelto", THEME_AUTO);
    }

    public static void setThemeMode(Context c, int m) {
        sp(c).edit().putInt("temaScelto", m).apply();
    }

    /** Lingua: "auto" = quella dell'auto, altrimenti il codice scelto. */
    public static String language(Context c) {
        return sp(c).getString("lingua", L.AUTO);
    }

    public static void setLanguage(Context c, String code) {
        sp(c).edit().putString("lingua", code).apply();
    }

    /** Modello scelto a mano ("" = riconosciuto in automatico). Per ora non si sceglie dalle impostazioni. */
    public static String model(Context c) {
        return sp(c).getString("modello", "");
    }

    /** Codice anonimo di questa installazione (per la cartella dei log). */
    public static String installId(Context c) {
        String id = sp(c).getString("id", "");
        if (id.isEmpty()) {
            id = java.util.UUID.randomUUID().toString().substring(0, 8);
            sp(c).edit().putString("id", id).apply();
        }
        return id;
    }

    // ---- aggiornamenti e log ----------------------------------------------------------------------------------------

    public static int forcedTries(Context c, String version) {
        return sp(c).getInt("aggObbligatorio:" + version, 0);
    }

    public static void setForcedTries(Context c, String version, int n) {
        sp(c).edit().putInt("aggObbligatorio:" + version, n).apply();
    }

    /** Giorno (yyyy-MM-dd) dell'ultima riga di errore del controllo aggiornamenti nel registro. */
    public static String updateErrorDay(Context c) {
        return sp(c).getString("aggErroreGiorno", "");
    }

    public static void setUpdateErrorDay(Context c, String d) {
        sp(c).edit().putString("aggErroreGiorno", d).apply();
    }

    /** Versione già proposta con l'avviso all'apertura (per non riproporla a ogni apertura). */
    public static String updateOffered(Context c) {
        return sp(c).getString("aggProposta", "");
    }

    public static void setUpdateOffered(Context c, String v) {
        sp(c).edit().putString("aggProposta", v).apply();
    }

    /** Giorno dell'ultimo invio automatico dei log (al massimo uno al giorno). */
    public static String autoLogDay(Context c) {
        return sp(c).getString("logGiorno", "");
    }

    public static void setAutoLogDay(Context c, String d) {
        sp(c).edit().putString("logGiorno", d).apply();
    }

    // ---- diagnostica ---------------------------------------------------------------------------------------------

    private static final ArrayDeque<String> EVENTS = new ArrayDeque<>();
    /** 0.1.1: numero progressivo degli eventi (per mandare solo quelli dall'ultimo invio). */
    private static final ArrayDeque<Long> SEQ = new ArrayDeque<>();
    private static long seq;
    private static long lastWrite;

    public static void event(Context c, String what) {
        L.ensure(c);   // 0.1.6: testi pronti anche senza la schermata aperta
        String line;
        synchronized (Store.class) {
            line = new SimpleDateFormat("HH:mm:ss", Locale.US).format(new Date()) + "  " + what;
            EVENTS.addLast(line);
            SEQ.addLast(++seq);
            while (EVENTS.size() > 400) {
                EVENTS.removeFirst();
                SEQ.removeFirst();
            }
        }
        Log.i(TAG, what);
        write(c, true);
    }

    /** Numero dell'ultimo evento (per LogSend). */
    static synchronized long lastSeq() {
        return seq;
    }

    /** Testo completo della diagnostica (quello che va nei log). */
    public static String text(Context c) {
        return text(c, 0);
    }

    /**
     * 0.1.1: log più corti. In cima il riepilogo (stato e controlli, una volta sola), poi gli eventi dopo il numero
     * since (0 = tutti); quelli già mandati si contano soltanto.
     */
    public static String text(Context c, long since) {
        StringBuilder sb = new StringBuilder();
        sb.append("MG4 Radio ").append(BuildInfo.version(c)).append(" · ")
                .append(new SimpleDateFormat("dd/MM/yyyy HH:mm:ss", Locale.US).format(new Date())).append('\n');
        sb.append("modello: ").append(Model.get(c)).append(" (riconosciuto: ").append(Model.how(c)).append(")")
                .append(" · software ").append(Model.software().isEmpty() ? "?" : Model.software()).append('\n');
        sb.append(Radio.get(c).diagLines());
        sb.append("lingua: ").append(language(c)).append(" · tema = ").append(Tema.stateText(c)).append('\n');
        sb.append("app radio originale: ").append(Guardiano.originalLine(c)).append('\n');
        sb.append("sostituzione: ").append(replace(c) ? "accesa" : "spenta").append(bypassed(c) ? " (sospesa: originale aperta apposta)" : "")
                .append(" · accessibilità: ").append(Guardiano.enabledState(c))
                .append(" · chiave ").append(Guardiano.KEY).append(" = ").append(Guardiano.keyValue(c)).append('\n');
        sb.append("verifica: ").append(verifyResult(c).isEmpty() ? "mai fatta" : verifyResult(c)).append('\n');
        sb.append("cartella comune: ").append(Condivisa.state(c)).append('\n');
        // 0.1.8: prima dello sblocco i loghi non si toccano (file dell'app nella memoria cifrata)
        sb.append("loghi: ").append(Memoria.sbloccato(c) ? Loghi.get(c).stateLine() : "rimandati allo sblocco").append('\n');
        sb.append("aggiornamenti: ").append(Updater.get(c).autoState()).append('\n');
        sb.append("\n== CONTROLLI ==\n").append(Controlli.lines(c)).append('\n');
        synchronized (Store.class) {
            int old = 0, n = 0;
            java.util.Iterator<Long> it = SEQ.iterator();
            StringBuilder ev = new StringBuilder();
            for (String e : EVENTS) {
                long k = it.next();
                if (k <= since) old++;
                else {
                    ev.append(e).append('\n');
                    n++;
                }
            }
            sb.append("\n== EVENTI").append(since > 0 ? " dall'ultimo invio (" + n + "; " + old + " già mandati prima)" : "").append(" ==\n");
            sb.append(ev);
        }
        return sb.toString();
    }

    private static void write(Context c, boolean log) {
        long now = System.currentTimeMillis();
        synchronized (Store.class) {
            if (now - lastWrite < 2000) return;   // al massimo un file ogni 2 s: gli eventi restano in memoria
            lastWrite = now;
        }
        if (!Memoria.sbloccato(c)) return;   // 0.1.8: memoria dell'utente non pronta: gli eventi restano in memoria
        try {
            File dir = c.getApplicationContext().getExternalFilesDir(null);
            if (dir == null) return;
            String t = text(c);
            try (FileOutputStream o = new FileOutputStream(new File(dir, "diagnostica.txt"))) {
                o.write(t.getBytes("UTF-8"));
            }
        } catch (Throwable e) {
            if (log) Log.w(TAG, "diagnostica: " + e);
        }
    }

    // ---- 0.1.7: suono allo spegnimento (in onda / in pausa), per non ripartire da soli all'accensione ----------------

    static Boolean lastSound(Context c) {
        SharedPreferences p = sp(c);
        return p.contains("suono_ultimo") ? p.getBoolean("suono_ultimo", false) : null;
    }

    static void setLastSound(Context c, boolean playing) {
        SharedPreferences p = sp(c);
        long now = System.currentTimeMillis();
        // si scrive al cambio, altrimenti al più una volta al minuto (serve l'ora dell'ultima volta che lo si è visto)
        if (!p.contains("suono_ultimo") || p.getBoolean("suono_ultimo", false) != playing || now - p.getLong("suono_quando", 0) > 60_000)
            p.edit().putBoolean("suono_ultimo", playing).putLong("suono_quando", now).apply();
    }

    /** Spegnimento: si annota l'ora (ACTION_SHUTDOWN). */
    static void noteShutdown(Context c) {
        sp(c).edit().putLong("spento_quando", System.currentTimeMillis()).commit();
    }

    /** Quanto prima dello spegnimento è stato visto lo stato del suono; -1 se non si sa. */
    static long lastSoundBeforeOff(Context c) {
        SharedPreferences p = sp(c);
        long seen = p.getLong("suono_quando", 0), off = p.getLong("spento_quando", 0);
        if (seen <= 0 || off <= 0 || off < seen) return -1;
        return off - seen;
    }
}
