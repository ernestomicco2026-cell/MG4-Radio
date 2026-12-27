// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright © 2026 ernestomicco2026-cell e gli autori dei contributi
package com.mg4.radio;

import java.util.Locale;

/**
 * 0.1.9: regole del collegamento con il launcher MG4 (MG4 Radio è la fonte), senza Android (provate sul banco).
 * Contratto completo in docs/collegamento-launcher.md.
 */
final class CollegamentoRegole {
    static final String AUTHORITY = "com.mg4.radio.collegamento";
    static final String PERMESSO = "com.mg4.radio.permission.COLLEGAMENTO";
    static final String AZIONE_COMANDO = "com.mg4.radio.action.COMANDO", AZIONE_ESITO = "com.mg4.radio.action.ESITO";
    static final int VERSIONE = 1;
    static final long NOTIFICA_MS = 250;

    enum Cmd {PLAY, PAUSA, AVANTI, INDIETRO, CERCA_SU, CERCA_GIU, PREFERITA_SUCC, PREFERITA_PREC, SINTONIZZA}

    static final String RIUSCITO = "riuscito", RIFIUTATO = "rifiutato", NON_PRONTA = "non_pronta";

    private CollegamentoRegole() {
    }

    /** Extra «cmd» → comando; null se sconosciuto. */
    static Cmd comando(String s) {
        if (s == null) return null;
        try {
            return Cmd.valueOf(s.trim().toUpperCase(Locale.ROOT));
        } catch (IllegalArgumentException e) {
            return null;
        }
    }

    /** play/pausa: serve cambiare? (comando idempotente: play con la radio che suona non fa niente) */
    static boolean serveCambio(Cmd c, boolean suona) {
        return c == Cmd.PLAY ? !suona : c != Cmd.PAUSA || suona;
    }

    /** Indice della preferita successiva / precedente nell'ordine di MG4 Radio (giro circolare); -1 se non ci sono. */
    static int preferita(int quante, int attuale, boolean succ) {
        if (quante <= 0) return -1;
        if (attuale < 0) return succ ? 0 : quante - 1;
        return succ ? (attuale + 1) % quante : (attuale - 1 + quante) % quante;
    }

    /** Si notifica adesso? (cambio vero e almeno 250 ms dall'ultima notifica) */
    static long ritardo(long ultima, long adesso) {
        long d = adesso - ultima;
        return d >= NOTIFICA_MS ? 0 : NOTIFICA_MS - d;
    }

    /** Conteggio giornaliero dei comandi: il giorno è cambiato? (allora si scrive la riga del giorno prima) */
    static boolean nuovoGiorno(String giorno, String oggi) {
        return giorno != null && !giorno.isEmpty() && !giorno.equals(oggi);
    }

    /** Genere come parola fissa per il launcher (dal codice PTY), «» se la stazione non lo manda. */
    static String genere(int g) {
        switch (g) {
            case Stazione.G_NEWS: return "notizie";
            case Stazione.G_SPORT: return "sport";
            case Stazione.G_TALK: return "parlato";
            case Stazione.G_POP: return "pop";
            case Stazione.G_ROCK: return "rock";
            case Stazione.G_CLASSIC: return "classica";
            case Stazione.G_JAZZ: return "jazz";
            case Stazione.G_MUSIC: return "musica";
            case Stazione.G_TRAFFIC: return "traffico";
            default: return "";
        }
    }
}
