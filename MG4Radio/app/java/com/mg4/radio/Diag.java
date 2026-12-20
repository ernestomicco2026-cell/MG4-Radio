// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright © 2026 ernestomicco2026-cell e gli autori dei contributi
package com.mg4.radio;

import android.content.Context;

/** Righe di diagnostica (nome = valore), scritte negli eventi solo quando il valore cambia. */
final class Diag {
    private static volatile Context ctx;
    private static final java.util.Map<String, String> LAST = new java.util.concurrent.ConcurrentHashMap<>();

    private Diag() {
    }

    static void init(Context c) {
        ctx = c.getApplicationContext();
    }

    static void put(String key, String value) {
        if (value == null || value.equals(LAST.put(key, value))) return;   // solo quando cambia
        Context c = ctx;
        if (c != null) Store.event(c, key + " = " + value);
    }

    static void error(String key, String value) {
        put(key, "errore " + value);
    }
}
