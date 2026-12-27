// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright © 2026 ernestomicco2026-cell e gli autori dei contributi
package com.mg4.radio;

import java.io.InterruptedIOException;
import java.net.ConnectException;
import java.net.NoRouteToHostException;
import java.net.PortUnreachableException;
import java.net.SocketException;
import java.net.SocketTimeoutException;
import java.net.UnknownHostException;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * 0.1.5: come leggere l'esito di un controllo aggiornamenti. Classe pura (niente Android), provata sul banco.
 * <ul>
 * <li>rete presente ma internet no (nome non risolto, connessione rifiutata, tempo scaduto...): «rinviato: senza
 * internet», niente ✗, si riprova al prossimo controllo;</li>
 * <li>errori veri (risposta del server sbagliata, file non valido, firma o sha256 diversi): ✗.</li>
 * </ul>
 * Nel log al massimo una riga al giorno per lo stesso motivo (regola di tutte le app MG4).
 */
final class EsitoAggiornamento {
    enum Tipo {OK, SENZA_RETE, SENZA_INTERNET, ERRORE}

    private EsitoAggiornamento() {
    }

    /** Tipo di un errore: guarda anche le cause annidate. */
    static Tipo diErrore(Throwable e) {
        for (Throwable t = e; t != null; t = t.getCause()) {
            if (t instanceof UnknownHostException || t instanceof ConnectException || t instanceof SocketTimeoutException
                    || t instanceof NoRouteToHostException || t instanceof PortUnreachableException)
                return Tipo.SENZA_INTERNET;
            if (t instanceof InterruptedIOException) return Tipo.SENZA_INTERNET;   // tempo scaduto in lettura
            if (t instanceof SocketException) {   // "Network is unreachable", "Connection reset", "Software caused connection abort"
                String m = String.valueOf(t.getMessage()).toLowerCase(java.util.Locale.US);
                if (m.contains("unreachable") || m.contains("reset") || m.contains("abort") || m.contains("failed to connect")
                        || m.contains("timed out") || m.contains("enetunreach"))
                    return Tipo.SENZA_INTERNET;
            }
            String m = String.valueOf(t.getMessage());
            if (m.startsWith("Unable to resolve host") || m.startsWith("Failed to connect")) return Tipo.SENZA_INTERNET;
            if (t.getCause() == t) break;
        }
        return Tipo.ERRORE;
    }

    private static final Pattern VERSION = Pattern.compile("\"version\"\\s*:\\s*\"([0-9][0-9A-Za-z.\\-]*)\"");
    private static final Pattern APK = Pattern.compile("\"apk\"\\s*:\\s*\"([^\"]+\\.apk)\"");
    private static final Pattern SHA = Pattern.compile("\"sha256\"\\s*:\\s*\"([0-9a-fA-F]{64})\"");

    /**
     * Risposta del server: solo HTTP 200 con un latest.json valido (version, apk e sha256 alla radice) è OK; tutto il
     * resto è un errore vero.
     * @return null se va bene, altrimenti il motivo
     */
    static String rispostaSbagliata(int http, String body) {
        if (http != 200) return "risposta del server HTTP " + http;
        if (body == null || body.trim().isEmpty()) return "latest.json vuoto";
        if (!body.trim().startsWith("{")) return "latest.json non valido (non è JSON)";
        if (!VERSION.matcher(body).find()) return "latest.json non valido (manca version)";
        Matcher apk = APK.matcher(body);
        if (!apk.find()) return "latest.json non valido (manca apk)";
        if (!SHA.matcher(body).find()) return "latest.json non valido (manca sha256)";
        return null;
    }

    /** Riga da scrivere nel log al massimo una volta al giorno per lo stesso motivo. */
    static final class Giornaliera {
        /** Ultimo giorno e motivo già scritti (persistiti dall'app). */
        String day = "", reason = "";

        /** @return true se oggi per questo motivo non è ancora stata scritta una riga (e la segna come scritta) */
        boolean registra(String oggi, Tipo motivo) {
            String r = motivo.name();
            if (oggi.equals(day) && r.equals(reason)) return false;
            day = oggi;
            reason = r;
            return true;
        }

        String salva() {
            return day + "|" + reason;
        }

        static Giornaliera da(String saved) {
            Giornaliera g = new Giornaliera();
            if (saved == null) return g;
            int i = saved.indexOf('|');
            g.day = i < 0 ? saved : saved.substring(0, i);   // la 0.1.4 salvava solo il giorno
            g.reason = i < 0 ? "" : saved.substring(i + 1);
            return g;
        }
    }

    /**
     * 0.1.9: «Salta questa versione» di MG4 Store: Settings.Global «mg4_salta_com.mg4.radio» = versione saltata (testo).
     * Se è proprio la versione nuova, niente installazione automatica e niente proposta; un obbligo («minima») vince.
     */
    static boolean saltata(String chiave, String nuova, boolean obbligatoria) {
        if (obbligatoria || chiave == null || nuova == null) return false;
        String k = chiave.trim();
        return !k.isEmpty() && k.equals(nuova.trim());
    }
}
