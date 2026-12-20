// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright © 2026 ernestomicco2026-cell e gli autori dei contributi
package com.mg4.radio;

/** Impostazioni del servizio radio (SWI68/SWI133): stesso ordine dei codici setFm…Config / getFm…Config. */
final class Impostazioni {
    /** Frequenze alternative, annunci sul traffico, RDS regionale, altre reti (EON), collegamento DAB-FM. */
    static final int AF = 0, TA = 1, REG = 2, EON = 3, LINK = 4;
    static final int[] ALL = {AF, TA, REG, EON, LINK};

    private Impostazioni() {
    }

    static String name(int id) {
        switch (id) {
            case AF: return "AF";
            case TA: return "TA";
            case REG: return "regionale";
            case EON: return "EON";
            default: return "DAB-FM";
        }
    }
}
