// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright © 2026 ernestomicco2026-cell e gli autori dei contributi
package com.mg4.radio;

/**
 * 0.1.4: quando rifare la prova della cartella comune. Classe pura (niente Android), provata sul banco.
 * <p>
 * Al massimo {@link #MAX} prove per avvio dell'app: la prima all'avvio, poi dopo 30 s, dopo 2 minuti e infine
 * all'apertura della schermata (non più spesso di una volta al minuto). Niente raffiche: mentre si aspetta un timer
 * l'apertura della schermata non fa partire altre prove. Se il permesso è stato concesso solo in questo avvio e la
 * scrittura non va, si smette: il permesso vale dal prossimo avvio dell'app.
 */
final class Tentativi {
    static final int MAX = 5;
    static final long[] DELAYS = {30_000, 120_000};
    static final long SCREEN_GAP = 60_000;

    enum Esito {OK, RIMANDATA, FALLITA, PERMESSO_NUOVO}

    enum Quando {AVVIO, TIMER, SCHERMATA, CONTROLLO}

    /** Prossimo passo dopo un esito: timer (ms > 0), attesa della schermata (0), fine (-1). */
    static final long ASPETTA_SCHERMATA = 0, FINE = -1;

    int count;
    Esito last;
    String why = "";
    long nextAt = -1;   // istante del prossimo timer, -1 se nessuno
    long lastAt;
    private boolean waitScreen;

    boolean ok() {
        return last == Esito.OK;
    }

    /** Finito senza riuscire (tentativi esauriti o permesso da rinnovare al prossimo avvio). */
    boolean givenUp() {
        return !ok() && last != null && (count >= MAX || last == Esito.PERMESSO_NUOVO);
    }

    /** Si può fare una prova adesso? */
    boolean mayTry(Quando q, long now) {
        if (ok() || givenUp()) return false;
        if (count == 0) return true;   // la prima, da qualunque parte arrivi
        switch (q) {
            case TIMER:
                return nextAt > 0 && now >= nextAt - 1_000;
            case SCHERMATA:
            case CONTROLLO:
                return waitScreen && now - lastAt >= SCREEN_GAP;
            default:
                return false;
        }
    }

    /** Registra l'esito di una prova e dice cosa fare dopo. */
    long after(Esito e, String reason, long now) {
        count++;
        last = e;
        why = reason == null ? "" : reason;
        lastAt = now;
        nextAt = -1;
        waitScreen = false;
        if (e == Esito.OK || e == Esito.PERMESSO_NUOVO || count >= MAX) return FINE;
        if (count - 1 < DELAYS.length) {
            long d = DELAYS[count - 1];
            nextAt = now + d;
            return d;
        }
        waitScreen = true;
        return ASPETTA_SCHERMATA;
    }

    /** Riga per il log e per la verifica nel sistema. */
    String line(String root) {
        if (last == null) return "…" + " non ancora controllata";
        if (ok()) return "✓" + " " + why + " · tentativo " + count + " di " + MAX;
        if (last == Esito.PERMESSO_NUOVO)
            return "✗" + " " + why + " · permesso concesso in questo avvio: vale dal prossimo avvio dell'app"
                    + " · preferiti ed elenchi nella memoria dell'app per ora";
        if (count >= MAX)
            return "✗" + " " + why + " · " + MAX + " tentativi su " + MAX + " non riusciti"
                    + " · preferiti ed elenchi nella memoria dell'app";
        String head = last == Esito.RIMANDATA ? "rimandata (memoria non pronta)" : "non riuscita";
        String next = nextAt > 0 ? "fra " + ((nextAt - lastAt) / 1000) + " s" : "all'apertura della schermata";
        return "…" + " " + head + ": " + why + " · nuovo tentativo " + (count + 1) + " di " + MAX + " " + next;
    }
}
