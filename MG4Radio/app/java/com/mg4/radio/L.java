// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright © 2026 ernestomicco2026-cell e gli autori dei contributi
package com.mg4.radio;

import android.content.Context;
import android.content.res.Configuration;
import android.content.res.Resources;

import java.util.Locale;

/**
 * Lingua di MG4 Radio (1.2.0, come il launcher MG4). "auto" segue la lingua di sistema dell'auto (se non è tra quelle tradotte si usa l'inglese);
 * altrimenti la lingua scelta nelle impostazioni. I testi sono in res/values-xx/strings.xml
 * (generati da tools/i18n.py).
 */
public final class L {
    public static final String AUTO = "auto";
    /** Lingue tradotte, con il loro nome nella lingua stessa. */
    public static final String[] CODES = {"it", "en", "es", "de", "pt", "fr", "tr", "pl"};
    public static final String[] NAMES = {"Italiano", "English", "Español", "Deutsch", "Português", "Français", "Türkçe", "Polski"};

    private static volatile Resources res, itRes, enRes;
    /** 0.1.6: contesto dell'app, per preparare i testi anche dove la schermata non è mai stata aperta (log, verifiche). */
    private static volatile Context app;
    /** Testi del log: sempre in italiano, qualunque sia la lingua dello schermo (vale solo per il thread che lo chiede). */
    private static final ThreadLocal<Boolean> italian = new ThreadLocal<>();

    /** Testo costruito con L.s / L.f: si può valutare nella lingua dello schermo e in italiano. */
    public interface Txt {
        String get();
    }
    private static volatile Locale locale = Locale.ITALY;
    private static String systemTag = "";

    private L() {}

    /** Lingua di sistema dell'auto (quella che "auto" seguirebbe). */
    /** 1.4.2: lingua in uso nell'app (codice a due lettere: it, en, es, de, pt, fr, tr, pl). */
    public static String lang() {
        return locale.getLanguage();
    }

    public static Locale systemLocale() {
        Configuration sys = Resources.getSystem().getConfiguration();
        return sys.getLocales().isEmpty() ? Locale.getDefault() : sys.getLocales().get(0);
    }

    /** Codice effettivo: per "auto" la lingua di sistema se tradotta, altrimenti inglese (regole in {@link Testi}). */
    public static String resolve(String pref) {
        return Testi.risolvi(pref, systemLocale().getLanguage());
    }

    /**
     * 0.1.6: prepara i testi se nessuno l'ha ancora fatto in questo processo. Prima, nei controlli e nei log fatti senza
     * aprire la schermata (servizio di accessibilità, controllo giornaliero) i testi non erano pronti: L.s cercava il testo
     * dell'app nelle risorse di sistema e tornava vuoto («verifica.licenza: ✗ voce Licenza senza testo»).
     */
    public static void ensure(Context c) {
        if (c == null) return;
        if (app == null) app = c.getApplicationContext();
        if (res == null) {
            try {
                init(c, Store.language(c));
            } catch (Throwable ignored) {
            }
        }
    }

    public static String nameOf(String code) {
        for (int i = 0; i < CODES.length; i++) if (CODES[i].equals(code)) return NAMES[i];
        return code;
    }

    /** Prepara i testi per la lingua scelta. Restituisce true se la lingua è cambiata. */
    public static synchronized boolean init(Context c, String pref) {
        String code = resolve(pref);
        String tag = code + "|" + systemLocale().toLanguageTag();
        if (res != null && tag.equals(systemTag)) return false;
        systemTag = tag;
        Locale l = forCode(code);
        Configuration cfg = new Configuration(c.getApplicationContext().getResources().getConfiguration());
        cfg.setLocale(l);
        if (app == null) app = c.getApplicationContext();
        res = c.getApplicationContext().createConfigurationContext(cfg).getResources();
        locale = l;
        if (itRes == null) itRes = forLocale(c, Locale.ITALY);
        if (enRes == null) enRes = forLocale(c, Locale.UK);
        return true;
    }

    private static Resources forLocale(Context c, Locale l) {
        Configuration cfg = new Configuration(c.getApplicationContext().getResources().getConfiguration());
        cfg.setLocale(l);
        return c.getApplicationContext().createConfigurationContext(cfg).getResources();
    }

    private static Locale forCode(String code) {
        switch (code) {
            case "it": return Locale.ITALY;
            case "en": return Locale.UK;
            case "es": return new Locale("es", "ES");
            case "de": return Locale.GERMANY;
            case "pt": return new Locale("pt", "PT");
            case "fr": return Locale.FRANCE;
            case "tr": return new Locale("tr", "TR");
            case "pl": return new Locale("pl", "PL");
            default: return new Locale(code);
        }
    }

    public static Locale locale() {
        return Boolean.TRUE.equals(italian.get()) ? Locale.ITALY : locale;
    }

    /** { testo per lo schermo, testo in italiano per il log } */
    public static String[] both(Txt t) {
        String screen = safe(t);
        italian.set(Boolean.TRUE);
        try {
            return new String[]{screen, safe(t)};
        } finally {
            italian.remove();
        }
    }

    /** Un testo in italiano, per il log. */
    public static String it(int id) {
        italian.set(Boolean.TRUE);
        try {
            return s(id);
        } finally {
            italian.remove();
        }
    }

    private static String safe(Txt t) {
        try {
            String v = t.get();
            return v == null ? "" : v;
        } catch (Throwable e) {
            return "";
        }
    }

    /**
     * Testo nella lingua in uso. 0.1.6: se manca o è vuoto si usa l'inglese, poi l'italiano; mai una voce vuota. Se i
     * testi non sono ancora pronti si preparano con il contesto dell'app (prima si cercavano nelle risorse di sistema,
     * dove i testi dell'app non ci sono).
     */
    public static String s(int id) {
        if (res == null && app != null) ensure(app);
        boolean log = Boolean.TRUE.equals(italian.get());
        String lang = log ? "it" : locale.getLanguage();
        return Testi.conRipiego(L::get, lang, id);
    }

    /** Testo in una delle lingue preparate (la lingua in uso, inglese, italiano); null se non si trova. */
    private static String get(String lang, int id) {
        Resources r = null;
        if (res != null && lang.equals(locale.getLanguage())) r = res;
        else if ("it".equals(lang)) r = itRes;
        else if ("en".equals(lang)) r = enRes;
        if (r == null && app != null) r = app.getResources();   // risorse dell'app con la lingua di sistema (values = inglese)
        if (r == null) return null;
        try {
            return r.getString(id);
        } catch (Throwable e) {
            return null;
        }
    }

    public static String f(int id, Object... args) {
        return String.format(locale(), s(id), args);
    }
}
