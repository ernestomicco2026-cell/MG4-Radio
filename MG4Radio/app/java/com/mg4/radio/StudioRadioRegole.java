// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright © 2026 ernestomicco2026-cell e gli autori dei contributi
package com.mg4.radio;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * 0.1.9: studio in sola lettura dell'hardware radio (marca e modello del modulo), senza Android (provato sul banco).
 * Nessun comando, nessuna apertura del dispositivo USB, mai il numero di serie.
 */
final class StudioRadioRegole {
    /** File letti per ogni dispositivo USB. «serial» è escluso apposta: è un dato identificativo. */
    static final List<String> CAMPI = Collections.unmodifiableList(Arrays.asList(
            "idVendor", "idProduct", "manufacturer", "product", "bcdDevice", "bDeviceClass", "removable"));
    static final String MAI = "serial";
    static final long OGNI_MS = 30L * 24 * 3600_000L, DOPO_ACCENSIONE_MS = 60_000;

    private StudioRadioRegole() {
    }

    /** Un campo si può leggere? (mai «serial», solo quelli dell'elenco) */
    static boolean leggibile(String campo) {
        return campo != null && !MAI.equalsIgnoreCase(campo) && CAMPI.contains(campo);
    }

    /**
     * Dispositivo esterno (chiavetta, telefono, cose collegate dall'utente): classe 08 memoria di massa (del dispositivo
     * o di un'interfaccia), 06 immagini/MTP, oppure segnato «removable» dal sistema.
     */
    static boolean esterno(Map<String, String> dev, List<String> classiInterfacce) {
        String c = norm(dev.get("bDeviceClass"));
        if ("08".equals(c) || "06".equals(c)) return true;
        if (classiInterfacce != null) for (String i : classiInterfacce) {
            String x = norm(i);
            if ("08".equals(x) || "06".equals(x)) return true;
        }
        return "removable".equalsIgnoreCase(trim(dev.get("removable")));
    }

    /** Cartella di un dispositivo (es. «1-1», «2-1.3»), non di un'interfaccia («1-1:1.0») né dei bus («usb1»). */
    static boolean cartellaDispositivo(String nome) {
        return nome != null && nome.matches("\\d+-[\\d.]+");
    }

    /** vid:pid in esadecimale a 4 cifre, «0x1234:0xabcd». */
    static String esa(String vid, String pid) {
        return "0x" + quattro(vid) + ":0x" + quattro(pid);
    }

    /** Il driver scrive i numeri in decimale («usb vendor id:4660»): in esadecimale a 4 cifre. */
    static String esaDaDecimale(int vid, int pid) {
        return String.format(Locale.US, "0x%04x:0x%04x", vid & 0xffff, pid & 0xffff);
    }

    private static String quattro(String h) {
        String t = trim(h).toLowerCase(Locale.ROOT).replace("0x", "");
        if (t.isEmpty()) return "????";
        while (t.length() < 4) t = "0" + t;
        return t;
    }

    private static String norm(String c) {
        String t = trim(c).toLowerCase(Locale.ROOT);
        return t.length() == 1 ? "0" + t : t;
    }

    private static String trim(String s) {
        return s == null ? "" : s.trim();
    }

    /** Si fa lo studio adesso? Versione nuova di MG4 Radio oppure un mese dall'ultimo, auto accesa da almeno 60 s. */
    static boolean daFare(String versioneFatta, String versione, long ultimo, long adesso, long accesaDaMs) {
        if (accesaDaMs < DOPO_ACCENSIONE_MS) return false;
        return !versione.equals(versioneFatta) || adesso - ultimo >= OGNI_MS;
    }

    // ---- registro di sistema -------------------------------------------------------------------------------------

    private static final Pattern VID = Pattern.compile("usb vendor id\\s*:\\s*(\\d+)", Pattern.CASE_INSENSITIVE);
    private static final Pattern PID = Pattern.compile("usb product id\\s*:\\s*(\\d+)", Pattern.CASE_INSENSITIVE);
    private static final Pattern USN = Pattern.compile("\\busn\\s*[=:]\\s*(-?\\d+)", Pattern.CASE_INSENSITIVE);
    private static final Pattern WAM = Pattern.compile("\\bwam\\s*[=:]\\s*(-?\\d+)", Pattern.CASE_INSENSITIVE);

    /** Esito della ricerca nel registro: solo numeri (niente stazioni né frequenze). */
    static final class Registro {
        int vid = -1, pid = -1;
        boolean mcu;
        int usnMin = Integer.MAX_VALUE, usnMax = Integer.MIN_VALUE, wamMin = Integer.MAX_VALUE, wamMax = Integer.MIN_VALUE;

        String riga() {
            if (vid < 0 && !mcu) return "non trovato";
            String a = vid >= 0 ? "vendor id/product id dal driver: " + vid + ":" + pid + " (" + esaDaDecimale(vid, Math.max(pid, 0)) + ")"
                    : "vendor id/product id dal driver: non trovati";
            String b = "righe MCU=>Tuner: " + (mcu ? "sì" : "no");
            if (mcu) b += " · usn " + (usnMin <= usnMax ? usnMin + "–" + usnMax : "-") + " · wam " + (wamMin <= wamMax ? wamMin + "–" + wamMax : "-");
            return a + " | " + b;
        }
    }

    static Registro registro(List<String> righe) {
        Registro r = new Registro();
        if (righe == null) return r;
        for (String l : righe) {
            Matcher v = VID.matcher(l), p = PID.matcher(l);
            if (v.find()) r.vid = parse(v.group(1));
            if (p.find()) r.pid = parse(p.group(1));
            if (l.contains("[MCU=>Tuner]")) {
                r.mcu = true;
                Matcher u = USN.matcher(l), w = WAM.matcher(l);
                if (u.find()) {
                    int x = parse(u.group(1));
                    r.usnMin = Math.min(r.usnMin, x);
                    r.usnMax = Math.max(r.usnMax, x);
                }
                if (w.find()) {
                    int x = parse(w.group(1));
                    r.wamMin = Math.min(r.wamMin, x);
                    r.wamMax = Math.max(r.wamMax, x);
                }
            }
        }
        return r;
    }

    private static int parse(String s) {
        try {
            return Integer.parseInt(s);
        } catch (NumberFormatException e) {
            return -1;
        }
    }

    /** Proprietà di sistema da tenere: nome con «radio», «tuner» o «dab», senza numeri identificativi. */
    static boolean proprieta(String nome) {
        if (nome == null) return false;
        String n = nome.toLowerCase(Locale.ROOT);
        if (!(n.contains("radio") || n.contains("tuner") || n.contains("dab"))) return false;
        for (String no : new String[]{"serial", "imei", "iccid", "imsi", "meid", "mac", "vin", "sn", "uuid", "msisdn", "number"})
            if (n.matches(".*(^|[._-])" + no + "([._-]|$).*")) return false;
        return true;
    }

    /** Righe delle proprietà «[nome]: [valore]» di getprop → solo quelle permesse, «nome=valore». */
    static List<String> filtraGetprop(List<String> righe) {
        List<String> out = new ArrayList<>();
        Pattern p = Pattern.compile("^\\[([^\\]]+)\\]:\\s*\\[(.*)\\]$");
        if (righe == null) return out;
        for (String l : righe) {
            Matcher m = p.matcher(l.trim());
            if (m.find() && proprieta(m.group(1))) out.add(m.group(1) + "=" + m.group(2));
        }
        return out;
    }
}
