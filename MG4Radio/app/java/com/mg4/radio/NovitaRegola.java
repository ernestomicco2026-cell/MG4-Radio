// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright © 2026 ernestomicco2026-cell e gli autori dei contributi
package com.mg4.radio;

import java.util.ArrayList;
import java.util.List;

/**
 * 0.1.7: regole della finestra Novità (regola comune del 20/12), senza Android (provate sul banco). Solo alla prima
 * apertura dopo un aggiornamento (mai alla prima installazione), una volta per versione; mai sopra telecamera,
 * chiamata o in marcia, né in modalità officina: in quei casi si rimanda.
 */
final class NovitaRegola {
    enum Esito {MOSTRA, GIA_VISTA, PRIMA_INSTALLAZIONE}

    static final int MIN_VOCI = 2, MAX_VOCI = 5;

    private NovitaRegola() {
    }

    /**
     * @param versione     versione installata
     * @param ultimaVista  ultima versione di cui si è mostrata (o saltata) la finestra; null = mai
     * @param primaInstall l'app è stata appena installata (non aggiornata)
     */
    static Esito decidi(String versione, String ultimaVista, boolean primaInstall) {
        if (versione.equals(ultimaVista)) return Esito.GIA_VISTA;
        if (primaInstall && ultimaVista == null) return Esito.PRIMA_INSTALLAZIONE;
        return Esito.MOSTRA;
    }

    /** Motivo per rimandare (null = si può mostrare adesso). */
    static String rimanda(boolean officina, boolean fermaInP, boolean chiamata, boolean altroSopra) {
        if (officina) return "modalità officina";
        if (chiamata) return "chiamata in corso";
        if (!fermaInP) return "auto non ferma in P (marcia, telecamera o movimento)";
        if (altroSopra) return "un'altra finestra è aperta";
        return null;
    }

    /** Voci non vuote, al più {@link #MAX_VOCI}. */
    static List<String> voci(String... tutte) {
        List<String> out = new ArrayList<>();
        for (String s : tutte) {
            if (s != null && !s.trim().isEmpty() && out.size() < MAX_VOCI) out.add(s.trim());
        }
        return out;
    }
}
