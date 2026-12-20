// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright © 2026 ernestomicco2026-cell e gli autori dei contributi
package com.mg4.radio;

import android.content.Context;
import android.net.ConnectivityManager;
import android.net.Network;
import android.net.NetworkCapabilities;

/**
 * Regola di tutte le app MG4 (06/12): in Wi-Fi aggiornamenti e pacchetti si scaricano da soli; con la connessione dati
 * dell'auto prima si chiede l'ok, dicendo il peso e che l'auto ha pochi MB di dati (anche per gli aggiornamenti
 * obbligatori).
 */
final class Rete {
    static final int NONE = 0, WIFI = 1, DATA = 2;

    private Rete() {
    }

    /** Rete attiva: NONE, WIFI (non a consumo) o DATA (a consumo: connessione dati dell'auto). */
    static int kind(Context c) {
        try {
            ConnectivityManager cm = (ConnectivityManager) c.getSystemService(Context.CONNECTIVITY_SERVICE);
            if (cm == null) return NONE;
            Network n = cm.getActiveNetwork();
            NetworkCapabilities nc = n == null ? null : cm.getNetworkCapabilities(n);
            if (nc == null || !nc.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET)) return NONE;
            boolean wifi = nc.hasTransport(NetworkCapabilities.TRANSPORT_WIFI) || nc.hasTransport(NetworkCapabilities.TRANSPORT_ETHERNET);
            boolean unmetered = nc.hasCapability(NetworkCapabilities.NET_CAPABILITY_NOT_METERED);
            return wifi && unmetered ? WIFI : DATA;
        } catch (Throwable e) {
            return NONE;
        }
    }

    static String name(int k) {
        return k == WIFI ? "Wi-Fi" : k == DATA ? "connessione dati dell'auto" : "nessuna rete";
    }

    /** Peso in MB con una cifra decimale (per le domande con la connessione dati). */
    static String mb(long bytes) {
        return String.format(L.locale(), "%.1f", Math.max(0.1, bytes / 1048576.0));
    }
}
