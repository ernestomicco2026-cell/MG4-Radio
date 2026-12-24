// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright © 2026 ernestomicco2026-cell e gli autori dei contributi
package com.mg4.radio;

import android.app.PendingIntent;
import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;
import android.content.IntentFilter;
import android.content.pm.PackageInstaller;
import android.os.Handler;
import android.os.Looper;

/**
 * 0.1.7 (issue SWI133 #6): disinstallazione con la stessa strada di MG4 Store (PackageInstaller.uninstall, firma
 * platform: nessuna conferma di sistema), al posto di Intent.ACTION_DELETE che su SWI133 non si apriva.
 * Prima si rimette tutto com'era (chiave mg4_radio_attiva a 0, accessibilità tolta: l'originale torna subito). Se la
 * disinstallazione non riesce si riaccende il Guardiano, si riscrive la chiave e l'utente vede «Disinstalla da MG4 Store».
 * L'esito va sempre nel log come «disinstallazione esito».
 */
final class Disinstalla {
    interface Fine {
        /** ok = false: motivo in breve (per il messaggio). */
        void esito(boolean ok, String motivo);
    }

    private static final String ACTION = "com.mg4.radio.DISINSTALLA";
    private static final long ATTESA_MS = 30_000;
    private static volatile String last = Controlli.WAIT + " mai chiesta in questa accensione";
    private static volatile boolean busy;

    private Disinstalla() {
    }

    static String line() {
        return last;
    }

    static void start(Context ctx, Fine fine) {
        final Context app = ctx.getApplicationContext();
        if (busy) {
            Store.event(app, "disinstallazione esito: tocco ripetuto ignorato (già in corso)");
            return;
        }
        busy = true;
        Handler main = new Handler(Looper.getMainLooper());
        final boolean[] done = {false};
        final Runnable[] timeout = {null};
        Guardiano.beforeUninstall(app);   // chiave a 0 e accessibilità tolta, come prima
        Store.event(app, "disinstallazione esito: avviata (PackageInstaller, come MG4 Store)");
        last = Controlli.WAIT + " avviata";
        BroadcastReceiver r = new BroadcastReceiver() {
            @Override
            public void onReceive(Context c, Intent i) {
                int st = i.getIntExtra(PackageInstaller.EXTRA_STATUS, PackageInstaller.STATUS_FAILURE);
                if (st == PackageInstaller.STATUS_PENDING_USER_ACTION) {
                    // senza il permesso il sistema chiede conferma: si apre la sua schermata
                    Intent confirm = i.getParcelableExtra(Intent.EXTRA_INTENT);
                    Store.event(app, "disinstallazione esito: conferma di sistema chiesta" + (confirm == null ? " ma schermata assente" : ""));
                    if (confirm != null) {
                        try {
                            app.startActivity(confirm.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK));
                            // l'utente risponde alla schermata di sistema: si aspetta di più, l'esito arriva qui
                            if (timeout[0] != null) main.removeCallbacks(timeout[0]);
                            timeout[0] = () -> finish(app, main, done, this, false, "nessuna risposta alla conferma di sistema in 2 minuti", fine);
                            main.postDelayed(timeout[0], 120_000);
                            return;
                        } catch (Throwable e) {
                            finish(app, main, done, this, false, "conferma non apribile " + e.getClass().getSimpleName(), fine);
                            return;
                        }
                    }
                    finish(app, main, done, this, false, "conferma di sistema assente", fine);
                    return;
                }
                String msg = i.getStringExtra(PackageInstaller.EXTRA_STATUS_MESSAGE);
                finish(app, main, done, this, st == PackageInstaller.STATUS_SUCCESS,
                        "stato " + st + (msg == null ? "" : " " + msg), fine);
            }
        };
        // se riesce il processo si chiude e non torna nulla; se dopo 30 s siamo ancora qui, non è andata
        // (messo prima della richiesta: la conferma di sistema può arrivare subito e allungare l'attesa)
        timeout[0] = () -> finish(app, main, done, r, false, "nessuna risposta dal sistema in 30 s", fine);
        main.postDelayed(timeout[0], ATTESA_MS);
        try {
            app.registerReceiver(r, new IntentFilter(ACTION));
            PendingIntent pend = PendingIntent.getBroadcast(app, 7, new Intent(ACTION).setPackage(app.getPackageName()),
                    PendingIntent.FLAG_UPDATE_CURRENT);
            app.getPackageManager().getPackageInstaller().uninstall(app.getPackageName(), pend.getIntentSender());
        } catch (Throwable e) {
            finish(app, main, done, r, false, e.getClass().getSimpleName() + (e.getMessage() == null ? "" : " " + e.getMessage()), fine);
            return;
        }
    }

    private static void finish(Context app, Handler main, boolean[] done, BroadcastReceiver r, boolean ok, String why, Fine fine) {
        synchronized (done) {
            if (done[0]) return;
            done[0] = true;
        }
        busy = false;
        try {
            app.unregisterReceiver(r);
        } catch (Throwable ignored) {
        }
        if (ok) {
            last = Controlli.SI + " riuscita";
            Store.event(app, "disinstallazione esito: ✓ riuscita");
        } else {
            last = Controlli.NO + " non riuscita: " + why;
            Store.event(app, "disinstallazione esito: ✗ non riuscita: " + why + " · Guardiano e chiave rimessi");
            Guardiano.ensureEnabled(app);   // l'app resta: si rimette tutto com'era prima del tocco
            Guardiano.updateKey(app, "disinstallazione non riuscita");
            LogSend.send(app, "disinstallazione", null);
        }
        main.post(() -> fine.esito(ok, why));
    }
}
