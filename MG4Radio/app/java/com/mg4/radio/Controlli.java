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
        Radio r = Radio.get(c);
        Radio.Stato s = r.state();
        String[][] out = new String[17][];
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
        out[i++] = new String[]{"aggiornamenti", u.autoOk == null ? WAIT + " non ancora controllati (" + u.autoState() + ")"
                : u.autoOk ? SI + " " + u.autoState() : NO + " " + u.autoState()};
        out[i++] = new String[]{"log.invio", LogSend.stateLine()};
        boolean active = Guardiano.active(c);
        out[i++] = new String[]{"sostituzione", !Guardiano.hasOriginal(c) ? NO + " schermata originale non trovata"
                : !r.tableKnown() ? NO + " tabella dei codici non nota: resta l'originale"
                : !Store.replace(c) ? SI + " spenta a mano: resta l'originale"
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
        out[i] = new String[]{"veicolo", Veicolo.get(c).line()};
        return out;
    }

    static String lines(Context c) {
        StringBuilder sb = new StringBuilder();
        for (String[] l : all(c)) sb.append(l[0]).append(": ").append(l[1]).append('\n');
        return sb.toString();
    }

    /** {riusciti, totale} (i «non disponibile» non contano). */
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
