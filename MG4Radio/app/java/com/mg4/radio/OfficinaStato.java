// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright © 2026 ernestomicco2026-cell e gli autori dei contributi
package com.mg4.radio;

/**
 * 0.1.7: regole della modalità officina, senza Android (provate sul banco). Due scadenze in ms (UTC): la propria di
 * MG4 Radio (nelle sue preferenze) e quella comune scritta da MG4 Store in Settings.Global «mg4_officina_fino». Vuota,
 * 0, non numerica o passata = non attiva. MG4 Radio è in officina se una delle due è attiva.
 */
final class OfficinaStato {
    private OfficinaStato() {
    }

    /** Valore testuale della chiave comune → ms; 0 se vuota, non numerica o non positiva. */
    static long leggiComune(String v) {
        if (v == null) return 0;
        String t = v.trim();
        if (t.isEmpty()) return 0;
        try {
            long ms = Long.parseLong(t);
            return ms > 0 ? ms : 0;
        } catch (NumberFormatException e) {
            return 0;
        }
    }

    static boolean attiva(long propria, long comune, long adesso) {
        return propria > adesso || comune > adesso;
    }

    /** Chi la tiene accesa: «Radio», «comune», «Radio e comune», null se nessuna. */
    static String fonte(long propria, long comune, long adesso) {
        boolean p = propria > adesso, c = comune > adesso;
        return p && c ? "Radio e comune" : p ? "Radio" : c ? "comune" : null;
    }

    /** Fine dell'officina (la più lontana delle due attive); 0 se non attiva. */
    static long fine(long propria, long comune, long adesso) {
        long f = 0;
        if (propria > adesso) f = propria;
        if (comune > adesso && comune > f) f = comune;
        return f;
    }

    /** Scadenza della propria officina per un numero di giorni (1, 3 o 7; altri valori = 3). */
    static long scadenza(long adesso, int giorni) {
        int g = giorni == 1 || giorni == 3 || giorni == 7 ? giorni : 3;
        return adesso + g * 24L * 3600_000L;
    }
}
