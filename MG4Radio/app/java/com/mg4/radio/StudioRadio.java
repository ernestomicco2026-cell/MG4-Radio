// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright © 2026 ernestomicco2026-cell e gli autori dei contributi
package com.mg4.radio;

import android.content.Context;
import android.content.SharedPreferences;
import android.os.SystemClock;

import java.io.BufferedReader;
import java.io.File;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * 0.1.9: studio in SOLA LETTURA dell'hardware radio (marca e modello del modulo FM/AM e DAB), solo per i log.
 * Una volta per versione di MG4 Radio e poi una volta al mese, auto accesa da almeno 60 s, ferma in P (mai in
 * retromarcia), in sottofondo, al più 5 s. Legge: /sys/bus/usb/devices (mai «serial»), il registro di sistema
 * (logcat -d, righe limitate), quali file dei driver radio esistono (solo il nome), le proprietà «radio/tuner/dab».
 * Nessun comando al modulo, nessuna apertura del dispositivo USB, nessuna voce nelle impostazioni.
 */
final class StudioRadio {
    private static final long MAX_MS = 5000;
    private static final String[] FILES = {"/vendor/lib64/hw/radio.fm.mt2712.so",
            "/vendor/bin/hw/vendor.yfve.hardware.broadcastradio@2.0-service",
            "/vendor/bin/hw/android.hardware.broadcastradio@1.1-service",
            "/vendor/lib64/vendor.yfve.hardware.broadcastradio@2.0.so"};
    private static volatile boolean running;
    private static volatile String last = Controlli.WAIT + " non ancora fatto in questa versione";

    private StudioRadio() {
    }

    private static SharedPreferences sp(Context c) {
        return Memoria.prefs(c, "studio");
    }

    /** Dal controllo di ogni minuto del Guardiano. */
    static void maybe(Context c) {
        Context ctx = c.getApplicationContext();
        if (running || !Memoria.sbloccato(ctx)) return;
        SharedPreferences p = sp(ctx);
        if (!StudioRadioRegole.daFare(p.getString("versione", ""), BuildInfo.version(ctx), p.getLong("alle", 0),
                System.currentTimeMillis(), SystemClock.elapsedRealtime())) {
            if (last.startsWith(Controlli.WAIT) && p.contains("esito")) last = p.getString("esito", last);
            return;
        }
        try {
            if (!Veicolo.get(ctx).parked()) return;   // mai in retromarcia né in marcia: si riprova al prossimo minuto
        } catch (Throwable e) {
            return;
        }
        running = true;
        new Thread(() -> {
            try {
                run(ctx);
            } catch (Throwable e) {
                Store.event(ctx, "studio.moduloRadio = non riuscito (" + e.getClass().getSimpleName() + ")");
            } finally {
                running = false;
            }
        }, "mg4-radio-studio").start();
    }

    private static void run(Context ctx) {
        long t0 = SystemClock.uptimeMillis();
        // 1. dispositivi USB interni
        int internal = 0, external = 0;
        File[] devs = new File("/sys/bus/usb/devices").listFiles();
        if (devs != null) for (File d : devs) {
            if (SystemClock.uptimeMillis() - t0 > MAX_MS / 2) break;
            if (!StudioRadioRegole.cartellaDispositivo(d.getName())) continue;
            Map<String, String> m = new HashMap<>();
            for (String k : StudioRadioRegole.CAMPI) if (StudioRadioRegole.leggibile(k)) m.put(k, read(new File(d, k)));
            List<String> cls = new ArrayList<>();
            File[] subs = d.listFiles();
            if (subs != null) for (File s : subs) if (s.getName().startsWith(d.getName() + ":")) cls.add(read(new File(s, "bInterfaceClass")));
            if (StudioRadioRegole.esterno(m, cls)) {
                external++;
                continue;
            }
            internal++;
            Store.event(ctx, "studio.moduloRadio = USB " + m.get("idVendor") + ":" + m.get("idProduct") + " ("
                    + StudioRadioRegole.esa(m.get("idVendor"), m.get("idProduct")) + ") · " + dash(m.get("manufacturer")) + " · "
                    + dash(m.get("product")) + " · rev " + dash(m.get("bcdDevice")) + " · classe " + dash(m.get("bDeviceClass"))
                    + " · interfacce " + String.join(",", cls));
        }
        Store.event(ctx, "studio.moduloRadio = interni: " + internal + " | esterni: " + external);
        // 2. registro di sistema (al più una volta per accensione: lo studio stesso è una volta per versione/mese)
        List<String> log = lines(new String[]{"logcat", "-d", "-t", "4000", "-v", "brief"}, 2500, 4000);
        StudioRadioRegole.Registro r = StudioRadioRegole.registro(log);
        Store.event(ctx, "studio.moduloRadio.registro = " + r.riga());
        // 3. driver presenti (solo il nome) e proprietà
        List<String> have = new ArrayList<>();
        for (String f : FILES) if (new File(f).exists()) have.add(f);
        for (String dir : new String[]{"/vendor/lib/hw", "/vendor/lib64/hw"}) {
            File[] l = new File(dir).listFiles();
            if (l != null) for (File f : l) if (f.getName().startsWith("radio.") && !have.contains(f.getPath())) have.add(f.getPath());
        }
        File[] bins = new File("/vendor/bin/hw").listFiles();
        if (bins != null) for (File f : bins) if (f.getName().contains("broadcastradio") && !have.contains(f.getPath())) have.add(f.getPath());
        long left = Math.max(300, MAX_MS - (SystemClock.uptimeMillis() - t0));
        List<String> props = StudioRadioRegole.filtraGetprop(lines(new String[]{"getprop"}, left, 3000));
        Store.event(ctx, "studio.moduloRadio.driver = " + (have.isEmpty() ? "nessuno dei file noti" : String.join(", ", have))
                + " · proprietà: " + (props.isEmpty() ? "nessuna" : String.join(", ", props)));
        String esito = Controlli.SI + " fatto il " + new java.text.SimpleDateFormat("dd/MM/yyyy", java.util.Locale.US).format(new java.util.Date())
                + " · dispositivi interni " + internal + " · esterni " + external + " · registro: "
                + (r.vid >= 0 ? "id dal driver trovati" : r.mcu ? "solo righe MCU=>Tuner" : "non trovato")
                + " · " + (SystemClock.uptimeMillis() - t0) + " ms";
        last = esito;
        sp(ctx).edit().putString("versione", BuildInfo.version(ctx)).putLong("alle", System.currentTimeMillis()).putString("esito", esito).apply();
    }

    private static String dash(String s) {
        return s == null || s.isEmpty() ? "-" : s;
    }

    private static String read(File f) {
        if (!f.isFile() || StudioRadioRegole.MAI.equals(f.getName())) return "";
        try (BufferedReader b = new BufferedReader(new InputStreamReader(new java.io.FileInputStream(f), StandardCharsets.UTF_8))) {
            String l = b.readLine();
            return l == null ? "" : l.trim();
        } catch (Throwable e) {
            return "";
        }
    }

    /** Uscita di un comando di sola lettura, con limite di tempo e di righe. */
    private static List<String> lines(String[] cmd, long ms, int max) {
        List<String> out = new ArrayList<>();
        Process p = null;
        try {
            p = new ProcessBuilder(cmd).redirectErrorStream(true).start();
            final Process pp = p;
            long end = SystemClock.uptimeMillis() + ms;
            try (BufferedReader b = new BufferedReader(new InputStreamReader(pp.getInputStream(), StandardCharsets.UTF_8))) {
                String l;
                while (SystemClock.uptimeMillis() < end && out.size() < max && (l = b.readLine()) != null) out.add(l);
            }
        } catch (Throwable ignored) {
        } finally {
            if (p != null) p.destroy();
        }
        return out;
    }

    /** verifica.moduloRadio */
    static String line(Context c) {
        String e = sp(c).getString("esito", null);
        return e != null ? e : last;
    }
}
