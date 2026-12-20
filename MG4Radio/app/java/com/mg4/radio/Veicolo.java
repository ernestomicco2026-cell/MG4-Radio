// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright © 2026 ernestomicco2026-cell e gli autori dei contributi
package com.mg4.radio;

import android.content.ComponentName;
import android.content.Context;
import android.content.ServiceConnection;
import android.os.Handler;
import android.os.IBinder;
import android.os.Looper;

/**
 * Marcia e velocità, SOLO in lettura, per le condizioni della verifica (auto ferma in P) e per la diagnostica. Stesse
 * fonti di MG4 Energia:
 * <ul>
 *   <li>SWI68 / SWI133: servizio veicolo SAIC, IVehicleConditionService (velocità 3, marcia 5, 1 = P);</li>
 *   <li>SWI69 / SWI132: velocità dal CarService (PERF_VEHICLE_SPEED, m/s), marcia dal servizio stato auto SAIC
 *       (caradapter, ICarStateService.getGearState, 1 = P).</li>
 * </ul>
 * Nessun comando all'auto.
 */
final class Veicolo {
    private static final String V_PKG = "com.saicmotor.service.vehicle", V_ACTION = "com.saicmotor.service.vehicle.VehicleService";
    private static final String HUB = "com.saicmotor.sdk.vehiclesettings.IHubService";
    private static final String COND = "com.saicmotor.sdk.vehiclesettings.IVehicleConditionService";
    private static final int HUB_GET_SERVICE = 1, COND_SPEED = 3, COND_GEAR = 5, GEAR_P = 1;
    private static final String A_PKG = "com.saicmotor.caradapter", A_ACTION = "com.saicmotor.caradapter.CarAdapterService";
    private static final String A_HUB = "com.saicmotor.carapi.ICarAdapterService", STATE = "com.saicmotor.carapi.carstate.ICarStateService";
    private static final int A_QUERY = 1, BIND_STATE = 11, ST_READY = 3, ST_GEAR = 5;
    private static final int PERF_VEHICLE_SPEED = 291504647;
    /** VehicleProperty PARKING_BRAKE_ON (booleano, permesso CAR_POWERTRAIN): solo per il log della verifica. */
    private static final int PARKING_BRAKE_ON = 287310850;
    /** 0.1.2: proprietà negate dall'auto (SecurityException): non si rileggono più in questa sessione. */
    private volatile boolean speedDenied, brakeDenied;

    private static volatile Veicolo instance;

    static synchronized Veicolo get(Context c) {
        if (instance == null) instance = new Veicolo(c.getApplicationContext());
        return instance;
    }

    private final Context ctx;
    private final boolean saic;
    private final ServiceLink link;
    private volatile IBinder sub;
    private volatile Object car, prop;
    private volatile boolean started;
    /** Ultimi valori letti (per la diagnostica, senza nuove letture). */
    private volatile int lastGear = -1;
    private volatile float lastSpeed = Float.NaN;

    private Veicolo(Context c) {
        ctx = c;
        saic = Model.saic(c);
        link = saic ? new ServiceLink(c, "veicolo", ServiceLink.byAction(V_PKG, V_ACTION))
                : new ServiceLink(c, "caradapter", ServiceLink.byAction(A_PKG, A_ACTION));
    }

    void start() {
        if (started) return;
        started = true;
        link.start();
        if (!saic) new Handler(Looper.getMainLooper()).post(this::connectCar);
    }

    /**
     * 0.1.2: come il launcher SWI69 (CarProps.ensurePermission): CAR_SPEED e CAR_POWERTRAIN sono permessi "a richiesta"
     * che l'app si concede da sola con la firma platform. La 0.1.1 non lo faceva: la velocità non arrivava mai e la
     * verifica su SWI69/SWI132 restava rinviata per sempre.
     */
    private boolean ensurePermission(String perm) {
        String name = perm.substring(perm.lastIndexOf('.') + 1);
        if (ctx.checkSelfPermission(perm) == android.content.pm.PackageManager.PERMISSION_GRANTED) {
            Diag.put("veicolo.permesso." + name, "concesso");
            return true;
        }
        String why = "";
        try {
            android.content.pm.PackageManager pm = ctx.getPackageManager();
            pm.getClass().getMethod("grantRuntimePermission", String.class, String.class, android.os.UserHandle.class)
                    .invoke(pm, ctx.getPackageName(), perm, android.os.Process.myUserHandle());
        } catch (Throwable e) {
            Throwable c = e instanceof java.lang.reflect.InvocationTargetException && e.getCause() != null ? e.getCause() : e;
            why = " (" + c.getClass().getSimpleName() + ")";
        }
        boolean ok = ctx.checkSelfPermission(perm) == android.content.pm.PackageManager.PERMISSION_GRANTED;
        Diag.put("veicolo.permesso." + name, ok ? "concesso ora" : "non concesso dall'auto" + why);
        return ok;
    }

    private void connectCar() {
        ensurePermission("android.car.permission.CAR_SPEED");
        ensurePermission("android.car.permission.CAR_POWERTRAIN");
        try {
            Class<?> carCls = Class.forName("android.car.Car");
            car = carCls.getMethod("createCar", Context.class, ServiceConnection.class).invoke(null, ctx, new ServiceConnection() {
                @Override
                public void onServiceConnected(ComponentName n, IBinder b) {
                    try {
                        prop = car.getClass().getMethod("getCarManager", String.class).invoke(car, "property");
                    } catch (Throwable ignored) {
                    }
                }

                @Override
                public void onServiceDisconnected(ComponentName n) {
                    prop = null;
                }
            });
            carCls.getMethod("connect").invoke(car);
        } catch (Throwable e) {
            car = null;
        }
    }

    /** Velocità in km/h (NaN = non letta). Thread di lavoro. */
    float speed() {
        float v = readSpeed();
        lastSpeed = v;
        return v;
    }

    private float readSpeed() {
        start();
        try {
            if (saic) {
                IBinder s = cond();
                return s == null ? Float.NaN : Math.abs(Rpc.callFloat(s, COND, COND_SPEED));
            }
            Object m = prop;
            if (m == null || speedDenied) return Float.NaN;
            Object v = m.getClass().getMethod("getFloatProperty", int.class, int.class).invoke(m, PERF_VEHICLE_SPEED, 0);
            return v instanceof Float ? Math.abs((Float) v) * 3.6f : Float.NaN;
        } catch (Throwable e) {
            Throwable c = e instanceof java.lang.reflect.InvocationTargetException && e.getCause() != null ? e.getCause() : e;
            if (!saic && (c instanceof SecurityException || c instanceof IllegalArgumentException)) {
                speedDenied = true;   // una riga sola, poi non si rilegge più
                Diag.put("veicolo.velocità", "non disponibile su questa auto (" + c.getClass().getSimpleName() + ")");
            }
            if (saic) sub = null;
            return Float.NaN;
        }
    }

    /** Marcia (1 = P, -1 = non letta). Thread di lavoro. */
    int gear() {
        int g = readGear();
        lastGear = g;
        return g;
    }

    private int readGear() {
        start();
        try {
            if (saic) {
                IBinder s = cond();
                return s == null ? -1 : Rpc.callInt(s, COND, COND_GEAR);
            }
            IBinder st = sub;
            if (st == null || !st.isBinderAlive()) {
                IBinder h = link.binder();
                if (h == null) return -1;
                st = Rpc.callBinder(h, A_HUB, A_QUERY, p -> p.writeInt(BIND_STATE));
                sub = st;
            }
            if (st == null) return -1;
            Boolean ok = Rpc.call(st, STATE, ST_READY, Rpc.NONE, p -> p.readInt() != 0);
            if (ok == null || !ok) return -1;
            int g = Rpc.callInt(st, STATE, ST_GEAR);
            return g >= 0 && g <= 11 ? g : -1;
        } catch (Throwable e) {
            sub = null;
            return -1;
        }
    }

    private IBinder cond() throws Exception {
        IBinder s = sub;
        if (s != null && s.isBinderAlive()) return s;
        IBinder h = link.binder();
        if (h == null) return null;
        s = Rpc.callBinder(h, HUB, HUB_GET_SERVICE, p -> p.writeString("vehiclecondition"));
        sub = s;
        return s;
    }

    /** Freno di stazionamento (SWI69/SWI132, CarService): true/false, null se non leggibile. Solo per il log. */
    private Boolean brake() {
        if (saic || brakeDenied) return null;
        Object m = prop;
        if (m == null) return null;
        try {
            Object v = m.getClass().getMethod("getBooleanProperty", int.class, int.class).invoke(m, PARKING_BRAKE_ON, 0);
            return v instanceof Boolean ? (Boolean) v : null;
        } catch (Throwable e) {
            brakeDenied = true;
            return null;
        }
    }

    /**
     * Ferma in P: marcia letta = P e velocità letta sotto 1 km/h. 0.1.2: se la velocità proprio non arriva (NaN), la P
     * letta basta, perché in P l'auto non si muove; il freno di stazionamento, se leggibile, va solo nel log. Senza
     * marcia letta resta "non ferma" come prima.
     */
    boolean parked() {
        int g = gear();
        float v = speed();
        if (!stopped(g, v)) return false;
        if (!Float.isNaN(v)) {
            if (v < 1f) Diag.put("verifica.fermo", "P letta · velocità " + Math.round(v) + " km/h");
            return v < 1f;
        }
        Boolean b = brake();
        Diag.put("verifica.fermo", "P letta · velocità non disponibile"
                + (b == null ? "" : " · freno di stazionamento " + (b ? "tirato" : "non tirato")) + ": l'auto si considera ferma");
        return true;
    }

    /** In movimento sicuro (velocità letta sopra 3 km/h): in marcia niente tastiera né schermate complicate. */
    boolean moving() {
        float v = speed();
        return !Float.isNaN(v) && v > 3f;
    }

    /** Regola della 0.1.2, senza letture (provata sul banco): P letta e velocità sotto 1 km/h o non disponibile. */
    static boolean stopped(int gear, float kmh) {
        return gear == GEAR_P && (Float.isNaN(kmh) || kmh < 1f);
    }

    /** 0.1.2: riga dei Controlli per la condizione "ferma in P" della verifica, con gli ultimi valori letti. */
    String stopLine() {
        int g = lastGear;
        float v = lastSpeed;
        if (g < 0) return "… marcia non ancora letta";
        if (g != GEAR_P) return "… auto non in P: la verifica aspetta";
        if (Float.isNaN(v)) return "✓ P letta · velocità non disponibile: l'auto si considera ferma";
        return v < 1f ? "✓ P letta · velocità " + Math.round(v) + " km/h" : "… P letta ma velocità " + Math.round(v) + " km/h";
    }

    /** Riga per la diagnostica con gli ultimi valori letti (nessuna lettura nuova: si può chiamare da ogni thread). */
    String line() {
        int g = lastGear;
        float v = lastSpeed;
        return "marcia " + (g < 0 ? "non letta" : g == GEAR_P ? "P" : String.valueOf(g)) + " · velocità "
                + (Float.isNaN(v) ? "non letta" : Math.round(v) + " km/h") + " · fonte " + (saic ? "servizio veicolo SAIC" : "CarService + caradapter")
                + " (" + link.state() + ")";
    }
}
