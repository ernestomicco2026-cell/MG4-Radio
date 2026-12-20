// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright © 2026 ernestomicco2026-cell e gli autori dei contributi
package com.mg4.radio;

/**
 * 0.1.6: regole dei testi, classe pura (niente Android) provata sul banco.
 * <ul>
 * <li>lingua «auto»: la lingua di sistema se è tra le 8 tradotte, altrimenti l'inglese;</li>
 * <li>se un testo nella lingua scelta manca o è vuoto si usa l'inglese, poi l'italiano: mai un testo vuoto.</li>
 * </ul>
 */
final class Testi {
    static final String[] CODES = {"it", "en", "es", "de", "pt", "fr", "tr", "pl"};

    /** Come trovare un testo in una lingua (Android: le risorse; banco: una tabella). null o "" = manca. */
    interface Fonte {
        String get(String lang, int id);
    }

    private Testi() {
    }

    static boolean tradotta(String code) {
        for (String c : CODES) if (c.equals(code)) return true;
        return false;
    }

    /** Lingua usata per i testi: quella scelta, o per «auto» quella di sistema se tradotta, altrimenti inglese. */
    static String risolvi(String pref, String sysLang) {
        if (pref != null && !"auto".equals(pref) && tradotta(pref)) return pref;
        String sys = sysLang == null ? "" : sysLang.toLowerCase(java.util.Locale.US);
        return tradotta(sys) ? sys : "en";
    }

    /** Testo con il ripiego: lingua scelta, poi inglese, poi italiano. Vuoto solo se manca in tutte e tre. */
    static String conRipiego(Fonte f, String lang, int id) {
        String[] order = {lang, "en", "it"};
        for (String l : order) {
            String v;
            try {
                v = f.get(l, id);
            } catch (Throwable e) {
                v = null;
            }
            if (v != null && !v.trim().isEmpty()) return v;
        }
        return "";
    }
}
