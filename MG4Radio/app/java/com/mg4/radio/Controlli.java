// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright © 2026 ernestomicco2026-cell e gli autori dei contributi
package com.mg4.radio;

import android.content.Context;
import android.content.pm.PackageManager;

/**
 * Controlli automatici di ogni funzione della 0.1.0, con esito ✓ / ✗ / «non disponibile su questa auto» (che non conta
 * come errore) e «…» (in attesa). Stanno in cima a ogni log; con "Controllo funzioni" (Impostazioni → Sistema) si
 * rifanno da capo con letture fresche e si manda il log. Testi solo per i log: in italiano.
 */
final class Controlli {
    static final String SI = "✓", NO = "✗", ND = "non disponibile su questa auto", WAIT = "…";

    private Controlli() {
    }

    /** {nome, esito} di ogni controllo, con i valori già letti (nessuna chiamata all'auto: si può fare da ogni thread). */
    static String[][] all(Context c) {
        L.ensure(c);   // 0.1.6: i controlli girano anche senza schermata aperta
        Radio r = Radio.get(c);
        Radio.Stato s = r.state();
        String[][] out = new String[40][];   // 0.1.7: si accorcia alla fine
        int i = 0;
        out[i++] = new String[]{"radio.servizio", s.why == Radio.OK ? SI + " collegato" : s.why == Radio.OLD_WAIT
                ? WAIT + " radio vecchia: attesa dei 30 s (" + s.waitS + " s)" : s.why == Radio.NOT_LINKED
                ? WAIT + (s.at == 0 ? " schermata non ancora aperta in questa accensione (normale)" : " non ancora collegato (si collega a schermata aperta)") : NO + " " + Radio.whyText(s.why)};
        out[i++] = new String[]{"radio.tabella", (r.tableKnown() ? SI + " nota: " : NO + " ") + r.table() + " · " + r.verifyKey()};
        out[i++] = new String[]{"radio.lettura", s.current != null ? SI + " " + s.current.logText() + (s.playing ? " · in onda" : " · in pausa")
                : s.at == 0 ? WAIT + " nessuna lettura (schermata non ancora aperta)" : WAIT + " nessuna stazione in onda"};
        out[i++] = new String[]{"radio.elenchi", s.at == 0 ? WAIT : SI + " preferiti " + s.favorites.size() + " · FM " + s.fm.size()
                + " · DAB " + s.dab.size()};
        int n = 0, ok = 0;
        for (int id : Impostazioni.ALL) if (r.settingSupported(id)) {
            n++;
            if (r.cachedSetting(id) != null) ok++;
        }
        out[i++] = new String[]{"radio.impostazioni", n == 0 ? ND + " (le cambia solo l'app originale)"
                : ok == n ? SI + " " + ok + "/" + n + " lette" : WAIT + " " + ok + "/" + n + " lette"};
        out[i++] = new String[]{"radio.segnale", !r.signalSupported() ? ND + " (il servizio radio non passa il segnale: rssi sempre 0)" : s.current == null ? WAIT
                : s.current.signal >= 0 ? SI + " livello " + s.current.signal : WAIT + " non ancora letto"};
        out[i++] = new String[]{"cartella.comune", Condivisa.state(c)};   // 0.1.4: ultimo esito e tentativi; ✗ solo dopo tutti i tentativi
        out[i++] = new String[]{"loghi", Loghi.get(c).installed().isEmpty() ? WAIT + " nessun pacchetto ancora (" + Loghi.get(c).status() + ")"
                : SI + " " + Loghi.get(c).installed().keySet() + " · paese automatico " + Loghi.get(c).autoCountry()};
        out[i++] = new String[]{"loghi.indice", Loghi.get(c).indexLine()};
        Updater u = Updater.get(c);
        out[i++] = new String[]{"verifica.aggiornamenti", aggiornamenti(u)};
        out[i++] = new String[]{"log.invio", LogSend.stateLine()};
        boolean active = Guardiano.active(c);
        out[i++] = new String[]{"sostituzione", !Guardiano.hasOriginal(c) ? NO + " schermata originale non trovata"
                : !r.tableKnown() ? NO + " tabella dei codici non nota: resta l'originale"
                : !Store.replace(c) ? SI + " spenta a mano: resta l'originale"
                : Officina.active(c) ? SI + " sospesa: modalità officina (resta l'originale)"
                : active ? SI + " attiva (verifica riuscita)" : WAIT + " in attesa della verifica · " + Store.verifyResult(c)};
        String key = Guardiano.keyValue(c);
        out[i++] = new String[]{"chiave." + Guardiano.KEY, (active ? "1" : "0").equals(key) ? SI + " = " + key
                : NO + " = " + key + " (attesa " + (active ? "1" : "0") + ")"};
        out[i++] = new String[]{"accessibilità", "attiva".equals(Guardiano.enabledState(c)) ? SI + " attiva" : NO + " " + Guardiano.enabledState(c)};
        boolean tasks = c.checkSelfPermission("android.permission.REAL_GET_TASKS") == PackageManager.PERMISSION_GRANTED
                && c.checkSelfPermission("android.permission.REORDER_TASKS") == PackageManager.PERMISSION_GRANTED;
        out[i++] = new String[]{"chiusura.x", tasks ? SI + " X in alto a destra, ritorno all'app di prima · " + Ritorno.last()
                : NO + " mancano i permessi dei task: solo chiusura semplice"};
        out[i++] = new String[]{"verifica.fermo", Veicolo.get(c).stopLine()};   // 0.1.2
        out[i++] = new String[]{"verifica.tasti", tasti(c)};   // 0.1.5: regole comuni delle app MG4
        out[i++] = new String[]{"verifica.licenza", licenza(c)};
        out[i++] = new String[]{"verifica.icone", icone(c)};
        out[i++] = new String[]{"verifica.testi", testi(c)};
        out[i++] = new String[]{"verifica.loghi", Loghi.get(c).matchLine(s.current)};   // 0.1.7
        out[i++] = new String[]{"verifica.avvio", Radio.avvio};
        out[i++] = new String[]{"verifica.avvioBloccato", Memoria.riga(c)};   // 0.1.8
        out[i++] = new String[]{"verifica.officina", Officina.line(c)};
        out[i++] = new String[]{"verifica.tema", Tema.verifyLine(c)};   // 0.1.9
        out[i++] = new String[]{"verifica.radiofix", RadioFix.line(c)};
        out[i++] = new String[]{"verifica.collegamento", Collegamento.line(c)};
        out[i++] = new String[]{"verifica.moduloRadio", StudioRadio.line(c)};
        out[i++] = new String[]{"verifica.novita", Novita.line()};
        out[i++] = new String[]{"disinstallazione", Disinstalla.line()};
        out[i++] = new String[]{"veicolo", Veicolo.get(c).line()};
        return java.util.Arrays.copyOf(out, i);
    }

    static String lines(Context c) {
        StringBuilder sb = new StringBuilder();
        for (String[] l : all(c)) sb.append(l[0]).append(": ").append(l[1]).append('\n');
        return sb.toString();
    }

    /** {riusciti, totale} (i «non disponibile» non contano). */
    /** 0.1.5: X e ingranaggio con misura, posizione, disegno e colore della regola comune del 19/12. */
    static String tasti(Context c) {
        String bad = RadioView.tastiSbagliati();
        if (bad != null) return NO + " " + bad;
        boolean draw = has(c, R.drawable.ic_x) && has(c, R.drawable.ic_gear) && has(c, R.drawable.ic_close);
        if (!draw) return NO + " disegni ic_x / ic_gear / ic_close mancanti";
        return SI + " X " + RadioView.X_L + "," + RadioView.BTN_TOP + " e ingranaggio " + RadioView.GEAR_L + "," + RadioView.BTN_TOP
                + " riquadro " + RadioView.BTN + " angoli " + RadioView.BTN_R + " fondo chip · X " + RadioView.X_W + "x" + RadioView.X_H
                + " e ingranaggio " + RadioView.GEAR_ICON + "x" + RadioView.GEAR_ICON + " colore sub · spazio " + RadioView.BTN_GAP
                + " · X piccola cerchio " + RadioView.SMALL_X + " ic_close " + RadioView.SMALL_X_ICON + " colore text";
    }

    private static boolean has(Context c, int id) {
        try {
            return c.getDrawable(id) != null;
        } catch (Throwable e) {
            return false;
        }
    }

    /** 0.1.5: voce Licenza presente e testo completo della licenza apribile dall'APK. */
    static String licenza(Context c) {
        L.ensure(c);   // 0.1.6: motivo del «senza testo» in 0.1.5: controllo fatto senza testi preparati
        String t = RadioView.licenseText(c);
        if (t == null) return NO + " assets/LICENSE non trovato nell'APK";
        if (!t.contains("GNU GENERAL PUBLIC LICENSE") || !t.contains("Version 3")) return NO + " assets/LICENSE non è la GPL-3.0";
        String voce = L.s(R.string.s_license);
        if (voce.isEmpty()) return NO + " voce Licenza senza testo · lingua testi " + L.lang();
        return SI + " voce «" + voce + "» in Sistema · LICENSE nell'APK (" + t.length() + " caratteri, GPL-3.0) · GPL-3.0-or-later"
                + " · lingua testi " + L.lang();
    }

    /** 0.1.6: lingua di sistema, lingua usata per i testi e testi vuoti (dopo il ripiego inglese/italiano: devono essere 0). */
    static String testi(Context c) {
        L.ensure(c);
        int total = 0, empty = 0;
        StringBuilder which = new StringBuilder();
        Class<?> strings = null;   // la classe dei testi generata (R$string), cercata per nome
        for (Class<?> k : R.class.getDeclaredClasses()) if ("string".equals(k.getSimpleName())) strings = k;
        if (strings == null) return NO + " testi non trovati";
        for (java.lang.reflect.Field f : strings.getFields()) {
            try {
                int id = f.getInt(null);
                total++;
                if (L.s(id).trim().isEmpty()) {
                    empty++;
                    if (which.length() < 120) which.append(which.length() == 0 ? "" : ", ").append(f.getName());
                }
            } catch (Exception ignored) {
            }
        }
        String d = "lingua di sistema " + L.systemLocale().toLanguageTag() + " · lingua usata " + L.lang()
                + (Testi.tradotta(L.systemLocale().getLanguage()) ? "" : " (lingua di sistema non tradotta: inglese)")
                + " · testi " + total + " · vuoti " + empty + (empty > 0 ? " (" + which + ")" : "");
        return (empty == 0 && total > 0 ? SI : NO) + " " + d;
    }

    /** 0.1.5: icone col tema. MG4 Radio non mostra icone di altre app: si controllano le sue due icone e il tema. */
    static String icone(Context c) {
        Boolean day = Ui.lastDay;
        int light = 0, dark = 0;
        try {
            android.content.pm.ApplicationInfo ai = c.getPackageManager().getApplicationInfo(c.getPackageName(),
                    android.content.pm.PackageManager.GET_META_DATA);
            dark = ai.icon;
            light = ai.metaData == null ? 0 : ai.metaData.getInt("mg4.icona_giorno");
        } catch (Exception ignored) {
        }
        boolean okDark = dark == R.drawable.ic_app, okLight = light == R.drawable.ic_app_giorno;
        String d = "tema " + (day == null ? "non ancora disegnato" : day ? "chiaro" : "scuro") + " · icona scura (android:icon) " + (okDark ? SI : NO)
                + " · icona chiara (meta-data mg4.icona_giorno) " + (okLight ? SI : NO)
                + " · icone di app MG4 mostrate: 0 (MG4 Radio non ne mostra) · icone dell'app colorate con la palette del tema";
        return (okDark && okLight ? SI : NO) + " " + d;
    }

    /** 0.1.5: ultimo controllo ed esito; «senza internet» o «senza rete» separati dagli errori veri (solo questi ✗). */
    static String aggiornamenti(Updater u) {
        EsitoAggiornamento.Tipo k = u.autoKind;
        String ok = u.lastOkWhen == null ? "" : " · ultimo riuscito alle " + u.lastOkWhen;
        if (k == null) return WAIT + " non ancora controllati (" + u.autoState() + ")";
        switch (k) {
            case OK: return SI + " " + u.autoState();
            case SENZA_RETE:
            case SENZA_INTERNET: return WAIT + " " + u.autoState() + " · si riprova al prossimo controllo" + ok;
            default: return NO + " errore vero: " + u.autoState() + ok;
        }
    }

    static int[] score(Context c) {
        int ok = 0, tot = 0;
        for (String[] l : all(c)) {
            if (l[1].startsWith(ND) || l[0].equals("veicolo") || l[0].equals("verifica.fermo")) continue;   // stato dell'auto, non funzioni
            tot++;
            if (l[1].startsWith(SI)) ok++;
        }
        return new int[]{ok, tot};
    }

    /** "Controllo funzioni": letture fresche su un thread a parte, poi riga nel log e invio. done riceve {ok, tot}. */
    static void run(Context c, java.util.function.Consumer<int[]> done) {
        Context ctx = c.getApplicationContext();
        new Thread(() -> {
            Condivisa.check(ctx, Tentativi.Quando.CONTROLLO);
            Veicolo.get(ctx).gear();
            Veicolo.get(ctx).speed();
            Radio r = Radio.get(ctx);
            r.start();
            r.refreshNow(true);
            Guardiano.updateKey(ctx, "controllo funzioni");
            int[] sc = score(ctx);
            Store.event(ctx, "controllo funzioni: " + sc[0] + "/" + sc[1] + " riusciti (righe in == CONTROLLI ==)");   // 0.1.1: una volta sola
            LogSend.send(ctx, "controllo", null);
            if (done != null) new android.os.Handler(android.os.Looper.getMainLooper()).post(() -> done.accept(sc));
        }, "mg4-radio-controlli").start();
    }
}
