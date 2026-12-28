// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright © 2026 ernestomicco2026-cell e gli autori dei contributi
package com.mg4.radio;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/**
 * 0.1.9: regole della Radio Fix installata da MG4 Radio, senza Android (provate sul banco).
 * Elenco: radiofix/radiofix.json del repository MG4-Radio (copia della Radio Fix), una voce per versione del servizio radio.
 * Una patch si propone SOLO se modello, pacchetto, versionName E sha256 dell'APK originale in /system combaciano.
 */
final class RadioFixRegole {
    static final class Voce {
        String servizio = "", pacchetto = "", originaleSha = "", apk = "", sha256 = "", fix = "", stato = "", modello = "",
                auto = "", noteIt = "", noteEn = "";
        long size;
        int versionCode, versionCodeOriginale;
        boolean incluso;
        List<String> saltate = new ArrayList<>();

        boolean provata() {
            return "provata".equalsIgnoreCase(stato.trim());
        }
    }

    enum Azione {NON_DISPONIBILE, INSTALLA, AGGIORNA, INSTALLATA, TOLTA_PER_SICUREZZA}

    private RadioFixRegole() {
    }

    private static boolean eq(String a, String b) {
        return a != null && b != null && !a.trim().isEmpty() && a.trim().equalsIgnoreCase(b.trim());
    }

    /** Il modello dell'auto è tra quelli della voce («SWI69, SWI132»); voce senza modello = vale per tutti. */
    static boolean perModello(Voce v, String modello) {
        if (v.modello == null || v.modello.trim().isEmpty() || modello == null) return true;
        for (String m : v.modello.split("[,;/ ]+")) if (m.trim().equalsIgnoreCase(modello.trim())) return true;
        return false;
    }

    /** Voce per questa auto: versione del servizio E sha256 dell'originale devono combaciare. Più voci: fix più nuova. */
    static Voce scegli(List<Voce> voci, String modello, String pacchetto, String servizio, String shaOriginale) {
        Voce best = null;
        if (voci == null) return null;
        for (Voce v : voci) {
            if (!eq(v.pacchetto, pacchetto) || !eq(v.servizio, servizio) || !eq(v.originaleSha, shaOriginale)) continue;
            if (!perModello(v, modello) || v.apk.trim().isEmpty() || v.sha256.trim().isEmpty()) continue;
            if (best == null || piuNuova(v, best)) best = v;
        }
        return best;
    }

    /** Voce che corrisponde all'APK installato (sha256 della patch). */
    static Voce perSha(List<Voce> voci, String shaInstallato) {
        if (voci == null) return null;
        for (Voce v : voci) if (eq(v.sha256, shaInstallato)) return v;
        return null;
    }

    static boolean piuNuova(Voce a, Voce b) {
        int c = confronta(a.fix, b.fix);
        return c != 0 ? c > 0 : a.versionCode > b.versionCode;
    }

    /**
     * Cosa proporre.
     * @param disp       voce per questa auto (null = nessuna)
     * @param installato c'è un aggiornamento del servizio radio installato (Radio Fix, anche vecchia da chiavetta)
     * @param inst       voce della patch installata (null = sconosciuta o nessuna)
     * @param fixTolta   fix tolta per sicurezza su questa auto (null = nessuna)
     */
    static Azione azione(Voce disp, boolean installato, Voce inst, String fixTolta) {
        if (disp == null) return installato ? Azione.INSTALLATA : Azione.NON_DISPONIBILE;
        if (installato) {
            if (inst != null && eq(inst.sha256, disp.sha256)) return Azione.INSTALLATA;
            if (inst != null && !piuNuova(disp, inst)) return Azione.INSTALLATA;
            return Azione.AGGIORNA;   // vecchia da chiavetta (sconosciuta) o fix più nuova
        }
        if (fixTolta != null && !fixTolta.isEmpty() && confronta(disp.fix, fixTolta) <= 0) return Azione.TOLTA_PER_SICUREZZA;
        return Azione.INSTALLA;
    }

    // ---- ritorno automatico all'originale -----------------------------------------------------------------------

    static final int MAX_CHIUSURE = 2;
    static final long ATTESA_MS = 60_000;

    /** Dopo un'installazione o a un'accensione con la patch: si toglie se il servizio si chiude 2 volte o non risponde. */
    static String daTogliere(int chiusure, boolean risposto, long attesaMs) {
        if (chiusure >= MAX_CHIUSURE) return "il servizio radio si è chiuso " + chiusure + " volte";
        if (!risposto && attesaMs >= ATTESA_MS) return "il servizio radio non risponde da " + (attesaMs / 1000) + " s";
        return null;
    }

    /** Il ritorno (e ogni installazione automatica) si fa solo ad auto ferma in P; in marcia si aspetta la sosta. */
    static boolean adesso(boolean fermaInP) {
        return fermaInP;
    }

    /** Firmware cambiato: la patch installata era per un altro originale (versione o sha256 diversi). */
    static boolean firmwareCambiato(Voce inst, String servizio, String shaOriginale) {
        if (inst == null) return false;   // patch sconosciuta (vecchia da chiavetta): non si sa per quale originale era
        return !eq(inst.servizio, servizio) || !eq(inst.originaleSha, shaOriginale);
    }

    /** Fine dell'officina: si rimette solo se era installata e c'è ancora una voce che combacia con l'originale. */
    static boolean rimettere(boolean eraInstallata, Voce disp) {
        return eraInstallata && disp != null;
    }

    /** Confronta versioni tipo «1.8» e «1.10» numero per numero. */
    static int confronta(String a, String b) {
        int[] x = numeri(a), y = numeri(b);
        for (int i = 0; i < Math.max(x.length, y.length); i++) {
            int p = i < x.length ? x[i] : 0, q = i < y.length ? y[i] : 0;
            if (p != q) return p < q ? -1 : 1;
        }
        return 0;
    }

    private static int[] numeri(String v) {
        String[] parts = (v == null ? "" : v.toLowerCase(Locale.ROOT).replaceAll("[^0-9.]", "")).split("\\.");
        int[] out = new int[parts.length];
        for (int i = 0; i < parts.length; i++) {
            try {
                out[i] = Integer.parseInt(parts[i]);
            } catch (NumberFormatException e) {
                out[i] = 0;
            }
        }
        return out;
    }

    /** Prime 12 cifre di uno sha256 (per i log). */
    static String corto(String sha) {
        return sha == null || sha.length() < 12 ? (sha == null ? "-" : sha) : sha.substring(0, 12);
    }
}
