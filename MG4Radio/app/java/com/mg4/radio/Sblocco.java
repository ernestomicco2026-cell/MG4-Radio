// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright © 2026 ernestomicco2026-cell e gli autori dei contributi
package com.mg4.radio;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * 0.1.8: regole dell'avvio prima dello sblocco dell'utente, senza Android (provate sul banco).
 * L'app è directBootAware: con LOCKED_BOOT_COMPLETED gira prima che la memoria cifrata (credential encrypted) sia
 * disponibile. Lì si usa solo la memoria protetta del dispositivo; tutto il resto si rimanda allo sblocco.
 */
final class Sblocco {
    /** Lavori che toccano la memoria cifrata: prima dello sblocco si rimandano. */
    static final List<String> DA_RIMANDARE = Collections.unmodifiableList(Arrays.asList(
            "spostamento delle preferenze vecchie", "cartella comune", "aggiornamenti automatici", "loghi",
            "verifica automatica"));

    private Sblocco() {
    }

    /** Si può toccare la memoria cifrata (preferenze e file dell'app) solo dopo lo sblocco. */
    static boolean memoriaCifrata(boolean sbloccato) {
        return sbloccato;
    }

    /** Cosa si rimanda adesso (vuoto se sbloccato). */
    static List<String> rimandati(boolean sbloccato) {
        return sbloccato ? Collections.<String>emptyList() : DA_RIMANDARE;
    }

    /**
     * Le preferenze (officina compresa) si leggono sempre dalla memoria protetta; quelle vecchie della memoria cifrata
     * (0.1.7) si leggono solo da sbloccati, per spostarle una volta sola.
     */
    static boolean spostaVecchie(boolean sbloccato, boolean giaSpostate) {
        return sbloccato && !giaSpostate;
    }

    /** Stesso avvio del sistema? (ora di accensione calcolata, con 30 s di tolleranza.) */
    static boolean stessoAvvio(long accensione, long salvata) {
        return salvata > 0 && Math.abs(accensione - salvata) < 30_000;
    }

    /**
     * Spostamento una tantum: i valori della memoria cifrata che la memoria protetta non ha ancora. Se una chiave c'è in
     * tutte e due, vince la memoria protetta (è stata scritta dopo, dalla 0.1.8). Valori null saltati.
     */
    static Map<String, Object> daSpostare(Map<String, ?> cifrata, Map<String, ?> protetta) {
        Map<String, Object> out = new LinkedHashMap<>();
        if (cifrata == null) return out;
        for (Map.Entry<String, ?> e : cifrata.entrySet()) {
            if (e.getKey() == null || e.getValue() == null) continue;
            if (protetta != null && protetta.containsKey(e.getKey())) continue;
            out.put(e.getKey(), e.getValue());
        }
        return out;
    }

    /** Riga per verifica.avvioBloccato. */
    static String riga(boolean avvioBloccatoVisto, List<String> accessiCifrata) {
        if (accessiCifrata != null && !accessiCifrata.isEmpty())
            return "✗ all'ultimo avvio accesso alla memoria cifrata prima dello sblocco: " + String.join(", ", accessiCifrata);
        return "✓ nessun accesso alla memoria cifrata prima dello sblocco"
                + (avvioBloccatoVisto ? " (ultimo avvio passato prima dello sblocco)" : " (ultimo avvio già sbloccato)");
    }

    static List<String> elenco(String salvato) {
        List<String> l = new ArrayList<>();
        if (salvato == null) return l;
        for (String s : salvato.split("\\|")) if (!s.trim().isEmpty()) l.add(s.trim());
        return l;
    }
}
