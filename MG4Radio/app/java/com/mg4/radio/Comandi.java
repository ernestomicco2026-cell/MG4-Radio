// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright © 2026 ernestomicco2026-cell e gli autori dei contributi
package com.mg4.radio;

import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;
import android.content.SharedPreferences;

import java.text.SimpleDateFormat;
import java.util.Date;
import java.util.List;
import java.util.Locale;

/**
 * 0.1.9: comandi dal launcher MG4 (azione com.mg4.radio.action.COMANDO, protetta dal permesso «signature»
 * com.mg4.radio.permission.COLLEGAMENTO). Extra «cmd»: play | pausa | avanti | indietro | cerca_su | cerca_giu |
 * preferita_succ | preferita_prec | sintonizza (+ «banda» FM/DAB, «frequenza» in kHz o «sid» per il DAB).
 * Si eseguono come i tasti dell'app (stessi comandi, stesse protezioni). cerca_su / cerca_giu = tasto «Aggiorna»
 * dell'app (ricerca della banda in onda; su SWI69/SWI132 ferma la musica: il tocco sul launcher vale come conferma,
 * decisione di Ernesto del 27/12). Esito: broadcast com.mg4.radio.action.ESITO al pacchetto dell'extra «rispondi_a»
 * (solo app con lo stesso permesso), con «cmd», «id», «esito» (riuscito / rifiutato / non_pronta) e «motivo».
 * Nel log: chi si collega e il conteggio giornaliero dei comandi, non una riga per comando.
 */
public final class Comandi extends BroadcastReceiver {
    @Override
    public void onReceive(Context c, Intent i) {
        Context app = c.getApplicationContext();
        if (i == null || !CollegamentoRegole.AZIONE_COMANDO.equals(i.getAction())) return;
        String raw = i.getStringExtra("cmd");
        String reply = i.getStringExtra("rispondi_a");
        String id = i.getStringExtra("id");
        count(app, reply);
        CollegamentoRegole.Cmd cmd = CollegamentoRegole.comando(raw);
        if (cmd == null) {
            answer(app, reply, raw, id, CollegamentoRegole.RIFIUTATO, "comando sconosciuto");
            return;
        }
        Radio r = Radio.get(app);
        r.remote(60_000);
        Radio.Stato s = r.state();
        if (s.why != Radio.OK) {
            answer(app, reply, raw, id, CollegamentoRegole.NON_PRONTA, Radio.whyText(s.why));
            return;
        }
        java.util.function.Consumer<String> done = err -> answer(app, reply, raw, id,
                err == null ? CollegamentoRegole.RIUSCITO : CollegamentoRegole.RIFIUTATO, err == null ? "" : err);
        switch (cmd) {
            case PLAY:
            case PAUSA:
                if (CollegamentoRegole.serveCambio(cmd, s.playing)) r.playPause(done);
                else done.accept(null);
                break;
            case AVANTI:
                r.step(true, done);
                break;
            case INDIETRO:
                r.step(false, done);
                break;
            case CERCA_SU:
            case CERCA_GIU: {
                Stazione cur = s.current;
                r.refreshList(cur != null && cur.dab() ? Stazione.DAB : Stazione.FM, done);
                break;
            }
            case PREFERITA_SUCC:
            case PREFERITA_PREC: {
                List<Stazione> fav = s.favorites;
                int at = -1;
                for (int k = 0; k < fav.size(); k++) if (fav.get(k).same(s.current)) at = k;
                int next = CollegamentoRegole.preferita(fav.size(), at, cmd == CollegamentoRegole.Cmd.PREFERITA_SUCC);
                if (next < 0) done.accept("nessuna preferita");
                else r.tune(fav.get(next), done);
                break;
            }
            case SINTONIZZA: {
                Stazione t = find(s, i);
                if (t == null || !t.valid()) done.accept("stazione non trovata");
                else r.tune(t, done);
                break;
            }
            default:
                done.accept("comando sconosciuto");
        }
    }

    /** Stazione da sintonizzare: DAB solo dagli elenchi (servono tutti i campi), FM anche da una frequenza nuova. */
    static Stazione find(Radio.Stato s, Intent i) {
        boolean dab = "DAB".equalsIgnoreCase(i.getStringExtra("banda"));
        if (dab) {
            long sid = i.getLongExtra("sid", 0);
            if (sid == 0) sid = i.getIntExtra("sid", 0);
            for (List<Stazione> l : java.util.Arrays.asList(s.favorites, s.dab))
                for (Stazione x : l) if (x.dab() && x.sid == sid && sid != 0) return x;
            return null;
        }
        int khz = i.getIntExtra("frequenza", 0);
        for (List<Stazione> l : java.util.Arrays.asList(s.favorites, s.fm)) for (Stazione x : l) if (!x.dab() && x.khz == khz) return x;
        Stazione n = new Stazione();
        n.band = Stazione.FM;
        n.khz = khz;
        return n;
    }

    private static void answer(Context c, String pkg, String cmd, String id, String esito, String motivo) {
        if (pkg == null || pkg.isEmpty()) return;
        try {
            Intent o = new Intent(CollegamentoRegole.AZIONE_ESITO).setPackage(pkg)
                    .putExtra("cmd", cmd == null ? "" : cmd).putExtra("id", id == null ? "" : id)
                    .putExtra("esito", esito).putExtra("motivo", motivo == null ? "" : motivo);
            c.sendBroadcast(o, CollegamentoRegole.PERMESSO);   // solo a chi ha lo stesso permesso
        } catch (Throwable ignored) {
        }
    }

    // ---- conteggio giornaliero -------------------------------------------------------------------------------------

    private static SharedPreferences sp(Context c) {
        return Memoria.prefs(c, "collegamento");
    }

    private static String day() {
        return new SimpleDateFormat("yyyy-MM-dd", Locale.US).format(new Date());
    }

    private static synchronized void count(Context c, String pkg) {
        SharedPreferences p = sp(c);
        String today = day(), d = p.getString("giorno", "");
        int n = p.getInt("comandi", 0);
        if (CollegamentoRegole.nuovoGiorno(d, today)) {
            Store.event(c, "collegamento.launcher = comandi ricevuti il " + d + ": " + n + " (ultimo da " + p.getString("da", "?") + ")");
            n = 0;
        }
        if (n == 0 && !today.equals(d)) Store.event(c, "collegamento.launcher = " + (pkg == null ? "?" : pkg) + " · primo comando del giorno");
        p.edit().putString("giorno", today).putInt("comandi", n + 1).putString("da", pkg == null ? "?" : pkg).apply();
    }

    static String countLine(Context c) {
        SharedPreferences p = sp(c);
        return "comandi oggi " + (day().equals(p.getString("giorno", "")) ? p.getInt("comandi", 0) : 0);
    }
}
