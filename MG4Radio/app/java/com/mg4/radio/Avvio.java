// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright © 2026 ernestomicco2026-cell e gli autori dei contributi
package com.mg4.radio;

/**
 * 0.1.7 (issue MG4 Radio #1, SWI133): all'accensione MG4 Radio non fa mai partire il suono da sola. Classe pura, provata
 * sul banco.
 * <p>
 * MG4 Radio non manda mai «play» da sola (lo manda solo un tocco dell'utente). Se allo spegnimento la radio era in pausa
 * e alla prima lettura dopo l'accensione la sta suonando (l'ha fatta ripartire il servizio radio o un launcher vecchio),
 * la rimette in pausa UNA volta, solo nei primi {@link #FINESTRA_MS} dall'accensione, solo se l'utente non ha dato comandi
 * a MG4 Radio e MG4 Voice non è attivo. Il launcher dalla 2.0.2 ricorda la pausa anche lui, quindi non riprende.
 */
final class Avvio {
    static final long FINESTRA_MS = 120_000;
    /** Lo stato salvato vale solo se è stato visto da MG4 Radio poco prima dello spegnimento. */
    static final long FRESCO_MS = 15 * 60_000;

    enum Azione {NIENTE, PAUSA}

    static final class Decisione {
        final Azione azione;
        final String riga;

        Decisione(Azione a, String r) {
            azione = a;
            riga = r;
        }
    }

    private Avvio() {
    }

    /**
     * @param salvato       stato allo spegnimento: null = sconosciuto, true = in onda, false = in pausa
     * @param msDaAccensione tempo dall'accensione dell'infotainment
     * @param suona         la radio sta suonando adesso (prima lettura dopo l'accensione)
     * @param comandoUtente l'utente ha già dato un comando a MG4 Radio in questa accensione
     * @param voce          MG4 Voice attivo
     * @param vistoPrimaMs  quanto prima dello spegnimento MG4 Radio ha visto quello stato (-1 = non si sa)
     */
    static Decisione decidi(Boolean salvato, long msDaAccensione, boolean suona, boolean comandoUtente, boolean voce,
                            long vistoPrimaMs) {
        String prima = salvato == null ? "stato allo spegnimento sconosciuto" : salvato ? "allo spegnimento era in onda" : "allo spegnimento era in pausa";
        if (!suona) return new Decisione(Azione.NIENTE, "suono partito: no · " + prima);
        if (salvato == null || salvato)
            return new Decisione(Azione.NIENTE, "suono partito: sì, non da MG4 Radio (servizio radio o launcher: ripresa della sorgente) · " + prima);
        if (comandoUtente) return new Decisione(Azione.NIENTE, "suono partito: sì, chiesto dall'utente · " + prima);
        if (msDaAccensione > FINESTRA_MS)
            return new Decisione(Azione.NIENTE, "suono in onda dopo " + (msDaAccensione / 1000) + " s dall'accensione: non si tocca · " + prima);
        if (vistoPrimaMs < 0 || vistoPrimaMs > FRESCO_MS)
            return new Decisione(Azione.NIENTE, "suono partito: sì, non da MG4 Radio · pausa salvata troppo vecchia o ora di spegnimento sconosciuta: non si tocca · " + prima);
        if (voce) return new Decisione(Azione.NIENTE, "suono partito: sì, non da MG4 Radio · MG4 Voice attivo: non si tocca · " + prima);
        return new Decisione(Azione.PAUSA, "suono partito: sì, da solo (non da MG4 Radio né dall'utente) · " + prima
                + " · rimesso in pausa una volta");
    }
}
