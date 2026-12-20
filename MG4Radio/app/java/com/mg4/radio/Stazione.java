// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright © 2026 ernestomicco2026-cell e gli autori dei contributi
package com.mg4.radio;

import org.json.JSONObject;

import java.util.Locale;

/**
 * Una stazione FM o DAB, uguale per tutti i modelli. Le bande sono quelle di MG4 Radio (FM, DAB): ogni client le
 * traduce nei numeri del suo servizio (SWI68/SWI133: FM 2, DAB 4; SWI69/SWI132: FM 1, DAB 4).
 * Per sintonizzare un DAB servono tutti i campi del servizio (sid, eid, secId, indice / canale): si salvano tutti.
 */
final class Stazione {
    static final int FM = 2, DAB = 4;

    int band = FM, khz;
    long sid;
    int eid, secId, index, pty, type, channel;
    String name = "", ensemble = "";
    /** Solo per la stazione in onda: testo RDS/DAB e segnale (0–4, -1 = non noto). */
    String text = "";
    int signal = -1;

    boolean dab() {
        return band == DAB;
    }

    /** Valida per sintonizzare. */
    boolean valid() {
        return dab() ? sid != 0 : khz >= 64000 && khz <= 108100;
    }

    /** Stessa stazione (FM per frequenza, DAB per servizio ed ensemble; nomi solo se mancano gli identificativi). */
    boolean same(Stazione o) {
        if (o == null || o.band != band) return false;
        if (dab()) {
            if (sid != 0 && o.sid != 0) return sid == o.sid && (eid == 0 || o.eid == 0 || eid == o.eid);
            return !name.isEmpty() && name.equalsIgnoreCase(o.name);
        }
        return khz == o.khz;
    }

    /** Chiave per i loghi: come StationLogos.key del launcher (dab_<sid esadecimale> oppure fm_<nome> / fm_<kHz>). */
    String logoKey() {
        if (dab() && sid > 0) return "dab_" + Long.toHexString(sid);
        String n = norm(name);
        return n.isEmpty() ? "fm_" + khz : "fm_" + n;
    }

    /** Frequenza "101,5" (FM) o canale DAB. */
    String freq() {
        if (dab()) return channelName();
        return khz <= 0 ? "" : String.format(L.locale(), "%.1f", khz / 1000f);
    }

    /** Nome da mostrare: nome RDS/DAB, altrimenti la frequenza. */
    String label() {
        if (!name.isEmpty()) return name;
        return dab() ? "DAB+" : freq() + " MHz";
    }

    /** Seconda riga negli elenchi: "FM 101,5 MHz" o "DAB+ 12B". */
    String detail() {
        if (dab()) {
            String ch = channelName();
            return "DAB+" + (ch.isEmpty() ? "" : " " + ch) + (ensemble.isEmpty() ? "" : " · " + ensemble);
        }
        return "FM " + freq() + " MHz";
    }

    /** Canale DAB dalla frequenza (es. 225648 kHz → 12B), se nota. */
    String channelName() {
        int f = khz;
        if (f <= 0) return "";
        String[][] t = CHANNELS;
        for (String[] c : t) if (Math.abs(Integer.parseInt(c[1]) - f) < 10) return c[0];
        return "";
    }

    /** Canali della banda III (frequenze in kHz). */
    private static final String[][] CHANNELS = {
            {"5A", "174928"}, {"5B", "176640"}, {"5C", "178352"}, {"5D", "180064"}, {"6A", "181936"}, {"6B", "183648"},
            {"6C", "185360"}, {"6D", "187072"}, {"7A", "188928"}, {"7B", "190640"}, {"7C", "192352"}, {"7D", "194064"},
            {"8A", "195936"}, {"8B", "197648"}, {"8C", "199360"}, {"8D", "201072"}, {"9A", "202928"}, {"9B", "204640"},
            {"9C", "206352"}, {"9D", "208064"}, {"10A", "209936"}, {"10N", "210096"}, {"10B", "211648"}, {"10C", "213360"},
            {"10D", "215072"}, {"11A", "216928"}, {"11N", "217088"}, {"11B", "218640"}, {"11C", "220352"}, {"11D", "222064"},
            {"12A", "223936"}, {"12N", "224096"}, {"12B", "225648"}, {"12C", "227360"}, {"12D", "229072"}, {"13A", "230784"},
            {"13B", "232496"}, {"13C", "234208"}, {"13D", "235776"}, {"13E", "237488"}, {"13F", "239200"}};

    /** Nome normalizzato per i file dei loghi: minuscole, solo lettere e cifre (StationLogos.norm del launcher). */
    static String norm(String s) {
        if (s == null) return "";
        String n = java.text.Normalizer.normalize(s, java.text.Normalizer.Form.NFD).replaceAll("\\p{M}", "");
        return n.toLowerCase(Locale.ROOT).replaceAll("[^a-z0-9]", "");
    }

    /**
     * Nomi RDS illeggibili come "〱‶䵋䱅" (byte RDS letti come UTF-16, launcher 1.0.8): si ricostruiscono i byte e si
     * leggono come Latin-1. Se il risultato non è testo leggibile il nome resta vuoto (si mostra la frequenza).
     */
    static String rdsName(String name) {
        if (name == null || name.isEmpty()) return "";
        boolean wide = false;
        for (int i = 0; i < name.length(); i++) if (name.charAt(i) >= 0x2000) wide = true;
        if (!wide) return name.trim();
        StringBuilder sb = new StringBuilder(name.length() * 2);
        for (int i = 0; i < name.length(); i++) {
            char ch = name.charAt(i);
            if (ch < 0x2000 && ch >= 0x20) {
                sb.append(ch);
                continue;
            }
            int lo = ch & 0xFF, hi = (ch >> 8) & 0xFF;
            if (lo != 0) sb.append((char) lo);
            if (hi != 0) sb.append((char) hi);
        }
        String out = sb.toString().replaceAll("^ +| +$", "");
        for (int i = 0; i < out.length(); i++) {
            char ch = out.charAt(i);
            if (!(ch >= 0x20 && ch <= 0x7E || ch >= 0xC0 && ch <= 0xFF)) return "";
        }
        return out;
    }

    // ---- formato del file comune MG4/radio/*.json (stessi campi del launcher SWI69) -------------------------------

    /** Banda nel formato del launcher SWI69 (FM 1, DAB 4), usato nei file comuni. */
    JSONObject toJson() throws Exception {
        return new JSONObject().put("band", dab() ? 4 : 1).put("khz", khz).put("sid", sid).put("eid", eid)
                .put("index", index).put("pty", pty).put("type", type).put("channel", channel)
                .put("name", name).put("ensemble", ensemble);
    }

    static Stazione fromJson(JSONObject o) {
        Stazione s = new Stazione();
        s.band = o.optInt("band", 1) == 4 ? DAB : FM;
        s.khz = o.optInt("khz");
        s.sid = o.optLong("sid");
        s.eid = o.optInt("eid");
        s.index = o.optInt("index");
        s.pty = o.optInt("pty");
        s.type = o.optInt("type");
        s.channel = o.optInt("channel");
        s.name = o.optString("name", "");
        s.ensemble = o.optString("ensemble", "");
        return s;
    }

    Stazione copy() {
        Stazione s = new Stazione();
        s.band = band;
        s.khz = khz;
        s.sid = sid;
        s.eid = eid;
        s.secId = secId;
        s.index = index;
        s.pty = pty;
        s.type = type;
        s.channel = channel;
        s.name = name;
        s.ensemble = ensemble;
        s.text = text;
        s.signal = signal;
        return s;
    }

    // ---- 0.1.3: genere dal codice PTY (tabella RDS europea, la stessa del DAB) ---------------------------------------

    static final int G_NONE = -1, G_NEWS = 0, G_SPORT = 1, G_TALK = 2, G_POP = 3, G_ROCK = 4, G_CLASSIC = 5, G_JAZZ = 6,
            G_MUSIC = 7, G_TRAFFIC = 8;

    /** Genere della stazione, G_NONE se la stazione non lo manda (PTY 0 o fuori tabella). */
    int genre() {
        switch (pty) {
            case 1: case 2: case 3: case 17: return G_NEWS;
            case 4: return G_SPORT;
            case 5: case 6: case 7: case 8: case 9: case 18: case 19: case 20: case 21: case 23: case 29: return G_TALK;
            case 10: case 12: case 27: return G_POP;
            case 11: return G_ROCK;
            case 13: case 14: return G_CLASSIC;
            case 24: return G_JAZZ;
            case 15: case 25: case 26: case 28: return G_MUSIC;
            case 16: case 22: return G_TRAFFIC;
            default: return G_NONE;
        }
    }

    /** Icona del genere (Ui.icon). */
    static String genreIcon(int g) {
        switch (g) {
            case G_NEWS: return "news";
            case G_SPORT: return "ball";
            case G_TALK: return "talk";
            case G_TRAFFIC: return "road";
            case G_NONE: return "radio";
            default: return "note";
        }
    }

    /** Per i log: banda e frequenza/servizio, mai altro. */
    String logText() {
        return dab() ? "DAB " + (name.isEmpty() ? "?" : name) + " (sid " + Long.toHexString(sid) + ")"
                : "FM " + freq() + (name.isEmpty() ? "" : " " + name);
    }
}
