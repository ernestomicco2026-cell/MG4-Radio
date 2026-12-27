// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright © 2026 ernestomicco2026-cell e gli autori dei contributi
package com.mg4.radio;

import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;

/** All'accensione (e dopo un aggiornamento) riattiva il Guardiano: la sostituzione resta legata alla verifica. */
public final class BootReceiver extends BroadcastReceiver {
    @Override
    public void onReceive(Context c, Intent i) {
        L.ensure(c);   // 0.1.6
        Diag.init(c);
        Memoria.avvio(c);   // 0.1.8: prima di tutto (solo memoria protetta)
        Guardiano.ensureEnabled(c);
        String a = i == null ? "?" : i.getAction();
        if (Intent.ACTION_SHUTDOWN.equals(a)) {   // 0.1.7: ora dello spegnimento, per la pausa da rispettare
            Store.noteShutdown(c);
            Store.event(c, "spegnimento: suono " + (Boolean.FALSE.equals(Store.lastSound(c)) ? "in pausa" : Boolean.TRUE.equals(Store.lastSound(c)) ? "in onda" : "sconosciuto"));
            return;
        }
        boolean locked = !Memoria.sbloccato(c);
        Store.event(c, "avvio: " + a);
        Store.event(c, "radio.avvio: prima dello sblocco: " + (locked ? "sì · rimandati allo sblocco: "
                + String.join(", ", Sblocco.rimandati(false)) : "no"));
        Officina.check(c, "avvio del sistema");   // 0.1.7: la scadenza vale anche dopo un riavvio (0.1.8: memoria protetta)
    }
}
