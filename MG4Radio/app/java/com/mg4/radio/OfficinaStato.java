// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright © 2026 ernestomicco2026-cell e gli autori dei contributi
package com.mg4.radio;

/**
 * 0.1.9 (Regola Officina comune): regole dell'officina comune a tutte le app MG4, senza Android (provate sul banco).
 * Contratto: Settings.Global «mg4_officina_fino» = ora di fine in ms UTC come testo; vuota, «0», non numerica o passata
 * = officina spenta. «mg4_officina_da» = pacchetto che l'ha accesa (solo per i log). Non esiste più l'officina propria.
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

    static boolean attiva(long comune, long adesso) {
        return comune > adesso;
    }

    /** Scadenza per un numero di giorni (1, 3 o 7; altri valori = 3). */
    static long scadenza(long adesso, int giorni) {
        int g = giorni == 1 || giorni == 3 || giorni == 7 ? giorni : 3;
        return adesso + g * 24L * 3600_000L;
    }

    /**
     * Passaggio dalla vecchia officina propria (0.1.7/0.1.8): valore da scrivere nella chiave comune, oppure 0 se non
     * va scritto niente (vecchia scaduta o non più lontana di quella già scritta).
     */
    static long daPassare(long vecchia, long comune, long adesso) {
        if (vecchia <= adesso) return 0;
        return vecchia > comune ? vecchia : 0;
    }

    /** Nel log mentre è attiva: al più una riga al giorno (giorno = «yyyy-MM-dd»). */
    static boolean rigaDelGiorno(String ultimoGiorno, String oggi) {
        return oggi != null && !oggi.equals(ultimoGiorno);
    }
}
