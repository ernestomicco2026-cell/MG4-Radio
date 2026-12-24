// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright © 2026 ernestomicco2026-cell e gli autori dei contributi
package com.mg4.radio;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * 0.1.7: come si sceglie il logo di una stazione (regola del launcher 2.0.2). Classe pura, provata sul banco.
 * <ol>
 * <li>nome ESATTO normalizzato (minuscolo, senza spazi né segni) in uno dei pacchetti;</li>
 * <li>ALIAS del pacchetto (alias.txt, scritto a mano e rigenerato dal launcher);</li>
 * <li>INIZIO parola, solo se sicuro: nome del logo lungo almeno 4 caratteri, che finisce su un confine di parola del nome
 * della stazione, e un solo candidato in tutto (issue SWI68 #81: «90s90s» con il logo di un'altra stazione).</li>
 * </ol>
 * Nessuna corrispondenza «furba» (sigle, «radio» tolto o aggiunto, somiglianze): a decidere sono gli alias.
 */
final class AbbinaLogo {
    enum Fonte {ESATTO, ALIAS, INIZIO}

    /** Un pacchetto visto dall'abbinamento: nomi dei file (normalizzati) e alias (nome normalizzato → file). */
    static final class Pacco {
        final String cc;
        final Set<String> files;
        final Map<String, String> alias;

        Pacco(String cc, Set<String> files, Map<String, String> alias) {
            this.cc = cc;
            this.files = files;
            this.alias = alias;
        }
    }

    static final class Esito {
        final String cc, file;
        final Fonte fonte;

        Esito(String cc, String file, Fonte fonte) {
            this.cc = cc;
            this.file = file;
            this.fonte = fonte;
        }
    }

    static final int MIN_INIZIO = 4;

    private AbbinaLogo() {
    }

    /**
     * @param name   nome della stazione com'è trasmesso (servono le parole per il confine)
     * @param tutti  pacchetti nell'ordine di ricerca (paesi scelti prima)
     * @param scelti pacchetti dei paesi scelti (solo lì vale l'inizio parola)
     */
    static Esito trova(String name, List<Pacco> tutti, List<Pacco> scelti) {
        String norm = Stazione.norm(name);
        if (norm.isEmpty()) return null;   // solo frequenza, nessun nome RDS: niente logo
        for (Pacco p : tutti) if (p.files.contains(norm)) return new Esito(p.cc, norm, Fonte.ESATTO);
        for (Pacco p : tutti) {
            String a = p.alias.get(norm);
            if (a != null && p.files.contains(a)) return new Esito(p.cc, a, Fonte.ALIAS);
        }
        // inizio parola sicuro: i prefissi possibili sono solo le prime N parole intere del nome
        List<String> prefissi = prefissiParole(name);
        Esito unico = null;
        java.util.Set<String> candidati = new java.util.HashSet<>();   // file diversi (lo stesso logo in due pacchetti conta una volta)
        for (Pacco p : scelti) {
            for (String pre : prefissi) {
                if (pre.length() < MIN_INIZIO || pre.equals(norm)) continue;
                if (p.files.contains(pre)) {
                    if (candidati.add(pre)) unico = new Esito(p.cc, pre, Fonte.INIZIO);
                }
            }
        }
        return candidati.size() == 1 ? unico : null;
    }

    /** Prime 1, 2, … parole del nome, normalizzate e unite (es. «RTL 102.5 Traffic» → rtl, rtl1025, rtl1025traffic). */
    static List<String> prefissiParole(String name) {
        List<String> out = new ArrayList<>();
        StringBuilder acc = new StringBuilder();
        for (String w : name.trim().split("[\\s\\-_/|:;()]+")) {
            String n = Stazione.norm(w);
            if (n.isEmpty()) continue;
            acc.append(n);
            out.add(acc.toString());
        }
        return out;
    }
}
