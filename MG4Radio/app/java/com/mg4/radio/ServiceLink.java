// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright © 2026 ernestomicco2026-cell e gli autori dei contributi
package com.mg4.radio;

import android.content.ComponentName;
import android.content.Context;
import android.content.Intent;
import android.content.ServiceConnection;
import android.os.Handler;
import android.os.IBinder;
import android.os.Looper;
import android.os.RemoteException;
import android.os.SystemClock;

/**
 * Collegamento a un servizio di sistema con riconnessione automatica (come ServiceLink del launcher SWI68).
 * <ul>
 *   <li>autoCreate = false: ci si collega solo se il servizio è già avviato dall'auto, non lo si fa partire noi
 *       (radio vecchie R40–R59, RadioService_eh32_P: se è un'app a farle partire possono cadere);</li>
 *   <li>fragile: se il servizio muore 3 volte in un minuto pochi secondi dopo il collegamento, non lo si usa più fino al
 *       prossimo avvio, così il servizio dell'auto resta in piedi.</li>
 * </ul>
 */
final class ServiceLink implements ServiceConnection, IBinder.DeathRecipient {
    private static final long RETRY_MS = 3000, QUICK_MS = 6000, FRAGILE_WINDOW_MS = 60_000;
    private static final int FRAGILE_DEATHS = 3;

    private final Context ctx;
    private final Intent intent;
    private final String name;
    private final Handler handler = new Handler(Looper.getMainLooper());
    private volatile IBinder binder;
    private boolean wanted;
    private boolean autoCreate = true;
    private Runnable onConnected;
    private long connectedAt, firstQuickDeath;
    private volatile long upAt;
    private int quickDeaths;
    private volatile boolean fragile;
    private volatile String state = "non collegato";
    /** Ultima chiamata fatta al servizio (per capire quale lo fa morire). */
    volatile String lastCall = "";

    ServiceLink(Context c, String name, Intent intent) {
        this.ctx = c.getApplicationContext();
        this.name = name;
        this.intent = intent;
    }

    static Intent byAction(String pkg, String action) {
        return new Intent(action).setPackage(pkg);
    }

    void setAutoCreate(boolean b) {
        autoCreate = b;
    }

    void setOnConnected(Runnable r) {
        onConnected = r;
    }

    IBinder binder() {
        IBinder b = binder;
        return b != null && b.isBinderAlive() ? b : null;
    }

    boolean fragile() {
        return fragile;
    }

    /** Da quanti ms il servizio è collegato (0 = non collegato). */
    long upMs() {
        return binder() == null ? 0 : SystemClock.uptimeMillis() - upAt;
    }

    String state() {
        return state;
    }

    void start() {
        handler.post(() -> {
            if (fragile || wanted) return;
            wanted = true;
            bind();
        });
    }

    private void bind() {
        if (!wanted) return;
        boolean ok;
        try {
            ok = ctx.bindService(intent, this, autoCreate ? Context.BIND_AUTO_CREATE : 0);
        } catch (Exception e) {
            ok = false;
        }
        state = ok ? (autoCreate ? "collegamento…" : "in attesa che l'auto avvii il servizio") : "bindService non riuscito";
        Diag.put(name + ".bind", ok ? "ok" + (autoCreate ? "" : " (senza avvio)") : "fallito");
        if (!ok) handler.postDelayed(this::bind, RETRY_MS * 3);
    }

    @Override
    public void onServiceConnected(ComponentName cn, IBinder service) {
        if (service == null) {   // collegamento "vuoto": non è un collegamento (come il launcher 1.3.0)
            state = "collegamento vuoto";
            return;
        }
        binder = service;
        connectedAt = SystemClock.uptimeMillis();
        upAt = connectedAt;
        state = "collegato";
        Diag.put(name + ".stato", "collegato");
        try {
            service.linkToDeath(this, 0);
        } catch (RemoteException ignored) {
        }
        Runnable r = onConnected;
        if (r != null) r.run();
    }

    @Override
    public void onServiceDisconnected(ComponentName cn) {
        binder = null;
        state = "scollegato";
        Diag.put(name + ".stato", "scollegato");
    }

    @Override
    public void binderDied() {
        binder = null;
        state = "servizio riavviato";
        Diag.put(name + ".stato", "servizio riavviato" + (lastCall.isEmpty() ? "" : " (ultima chiamata: " + lastCall + ")"));
        long now = SystemClock.uptimeMillis();
        if (now - connectedAt < QUICK_MS) {
            if (quickDeaths == 0 || now - firstQuickDeath > FRAGILE_WINDOW_MS) {
                quickDeaths = 0;
                firstQuickDeath = now;
            }
            if (++quickDeaths >= FRAGILE_DEATHS && !fragile) {
                fragile = true;
                state = "il servizio " + name + " muore subito dopo il collegamento: non lo uso più fino al riavvio";
                Diag.error(name + ".protezione", "muore subito dopo il collegamento (" + quickDeaths + " volte, ultima chiamata: "
                        + lastCall + "): non lo uso più fino al prossimo avvio");
            }
        }
        handler.post(() -> {
            try {
                ctx.unbindService(this);
            } catch (Exception ignored) {
            }
            if (fragile) wanted = false;
            else handler.postDelayed(this::bind, RETRY_MS);
        });
    }
}
