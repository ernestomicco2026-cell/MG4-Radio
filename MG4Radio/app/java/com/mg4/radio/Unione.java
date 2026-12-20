// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright © 2026 ernestomicco2026-cell e gli autori dei contributi
package com.mg4.radio;

import java.util.List;
import java.util.function.BiPredicate;
import java.util.function.UnaryOperator;

/** 0.1.4: unione dei dati salvati nella memoria dell'app dentro i file comuni. Classe pura, provata sul banco. */
final class Unione {
    private Unione() {
    }

    /**
     * Aggiunge a shared le voci di local che mancano (mai togliere, mai doppioni), fino a max voci.
     * @return quante voci sono state aggiunte
     */
    static <T> int unisci(List<T> shared, List<T> local, BiPredicate<T, T> same, UnaryOperator<T> copy, int max) {
        int added = 0;
        for (T l : local) {
            boolean have = false;
            for (T s : shared) if (same.test(s, l)) {
                have = true;
                break;
            }
            if (!have && shared.size() < max) {
                shared.add(copy.apply(l));
                added++;
            }
        }
        return added;
    }
}
