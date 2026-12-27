// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright © 2026 ernestomicco2026-cell e gli autori dei contributi
package com.mg4.radio;

/**
 * 0.1.9 (Regola Tema dal launcher): scelta della fonte del tema, senza Android (provata sul banco).
 * Il launcher MG4 «c'è» quando Settings.Global «mg4_tema» vale «giorno» o «notte»: allora decide lui, anche sopra la
 * scelta salvata nell'app (che resta salvata). Vuota o valore strano = come prima (scelta dell'app o sistema).
 */
final class TemaFonte {
    static final String CHIAVE = "mg4_tema";

    private TemaFonte() {
    }

    /** Tema del launcher: TRUE = giorno, FALSE = notte, null = il launcher non decide. */
    static Boolean launcher(String valore) {
        if (valore == null) return null;
        String v = valore.trim();
        if ("giorno".equals(v)) return Boolean.TRUE;
        if ("notte".equals(v)) return Boolean.FALSE;
        return null;
    }

    /** Il launcher decide (la scelta del tema dell'app si nasconde). */
    static boolean dalLauncher(String valore) {
        return launcher(valore) != null;
    }
}
