// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright © 2026 ernestomicco2026-cell e gli autori dei contributi
package com.mg4.radio;

import android.content.Context;
import android.os.SystemClock;

/**
 * Verifica automatica prima di sostituire l'app radio originale (come AutoTest di MG4 Clima): lettura della stazione e
 * dell'elenco, un cambio di stazione (successiva) e ritorno alla stazione di partenza, con il controllo che ogni passo
 * sia riuscito davvero (rilettura).
 * <p>
 * Condizioni (blocco 4): auto ferma in P (marcia e velocità lette), radio già sorgente attiva e in onda, almeno
 * 3 minuti dopo l'avvio dell'infotainment (fuori dalla ripresa della sorgente del launcher, che aspetta il telefono fino
 * a circa 90 s), MG4 Voice non visto nell'ultimo minuto, nessun'altra verifica in corso. Automatica: una volta per
 * combinazione app/servizio, al massimo 3 tentativi falliti; poi solo a mano da Impostazioni → Apertura.
 * Se l'auto si muove o una condizione salta, la verifica si ferma senza contare il tentativo.
 * Esito nel log (verifica.*) e nella chiave mg4_radio_attiva.
 */
final class Verifica {
    private static final long BOOT_MS = 180_000, VOICE_MS = 60_000, WAIT_CHANGE_MS = 10_000;
    private static final int MAX_AUTO = 3;

    private static volatile boolean running;
    /** Passo in corso (per la schermata), vuoto se ferma. */
    static volatile String step = "";

    private Verifica() {
    }

    static boolean running() {
        return running;
    }

    /** Dal Guardiano, ogni minuto: parte da sola se serve e se le condizioni ci sono. */
    static void maybeAuto(Context c) {
        if (running) return;
        Radio r = Radio.get(c);
        if (!r.tableKnown() || Guardiano.verified(c) || !Guardiano.hasOriginal(c) || !Store.replace(c)) return;
        if (Store.verifyTries(c, r.verifyKey()) >= MAX_AUTO) return;
        if (SystemClock.elapsedRealtime() < BOOT_MS) return;
        if (SystemClock.uptimeMillis() - Guardiano.voiceSeenAt < VOICE_MS) return;
        start(c, false, null);
    }

    interface Done {
        void done(boolean ok, String text);
    }

    /** Avvia la verifica su un thread a parte. manual = da Impostazioni (conta comunque solo ad auto ferma). */
    static synchronized void start(Context c, boolean manual, Done done) {
        if (running) return;
        running = true;
        Context ctx = c.getApplicationContext();
        new Thread(() -> {
            String[] res = run(ctx, manual);
            running = false;
            step = "";
            boolean ok = "ok".equals(res[0]);
            if (done != null) new android.os.Handler(android.os.Looper.getMainLooper()).post(() -> done.done(ok, res[1]));
        }, "mg4-radio-verifica").start();
    }

    /** {"ok" | "fallita" | "rinviata", testo}. */
    private static String[] run(Context c, boolean manual) {
        Radio r = Radio.get(c);
        String key = r.verifyKey();
        String who = manual ? "a mano" : "automatica";
        r.start();
        Veicolo v = Veicolo.get(c);
        v.start();
        step = "condizioni";
        // 1. condizioni
        if (!v.parked()) return later(c, who, "auto non ferma in P (" + v.line() + ")", manual);
        // mai nei primi 60 s (il launcher riprende la sorgente) e mai con MG4 Voice attivo, nemmeno a mano
        if (SystemClock.elapsedRealtime() < 60_000) return later(c, who, "meno di 60 s dall'accensione", manual);
        if (SystemClock.uptimeMillis() - Guardiano.voiceSeenAt < VOICE_MS) return later(c, who, "MG4 Voice attivo", manual);
        // 0.1.1: mai dopo un crash del promemoria DAB in questo avvio, e solo con il servizio radio attivo da almeno 60 s
        if (RadioVecchia.blocked(c)) return later(c, who, RadioVecchia.reason() + ": niente verifica fino al prossimo avvio", manual);
        long up = RadioVecchia.serviceUpSeconds(c);
        if (Model.saic(c) && up >= 0 && up < 60) return later(c, who, "servizio radio attivo da " + up + " s (ne servono 60)", manual);
        Radio.Stato s = null;
        for (int i = 0; i < 40; i++) {   // radio vecchie: fino a 60 s di attesa dei 30 s dopo l'avvio del servizio
            s = r.read(true);
            if (s.why == Radio.OK) break;
            if (s.why != Radio.OLD_WAIT && s.why != Radio.NOT_LINKED) break;
            sleep(1500);
        }
        if (s == null || s.why != Radio.OK) return later(c, who, "radio non pronta (" + Radio.whyText(s == null ? -1 : s.why) + ")", manual);
        // 2. lettura della stazione e dell'elenco
        step = "lettura";
        Stazione start = s.current;
        if (start == null || !start.valid()) return later(c, who, "nessuna stazione in onda da leggere", manual);
        if (!s.playing) return later(c, who, "la radio non è la sorgente in onda", manual);
        int listN = start.dab() ? s.dab.size() : s.fm.size();
        Store.event(c, "verifica " + who + ": stazione " + start.logText() + " · elenco " + listN + " · preferiti " + s.favorites.size());
        // 3. cambio di stazione
        step = "cambio";
        try {
            r.doStep(true);
        } catch (Throwable e) {
            return fail(c, r, key, who, "comando successiva non riuscito (" + e.getClass().getSimpleName() + ")");
        }
        Stazione other = waitFor(r, v, st -> st != null && st.valid() && !st.same(start));
        if (other == MOVING) return later(c, who, "l'auto si è mossa durante la verifica", manual);
        if (other == null) {
            back(r, start);
            return fail(c, r, key, who, "la stazione non è cambiata entro 10 s");
        }
        // 4. ritorno alla stazione di partenza
        step = "ritorno";
        try {
            r.doTune(start);
        } catch (Throwable e) {
            return fail(c, r, key, who, "ritorno non riuscito (" + e.getClass().getSimpleName() + ")");
        }
        Stazione back = waitFor(r, v, st -> st != null && st.same(start));
        if (back == MOVING) return later(c, who, "l'auto si è mossa durante la verifica", manual);
        if (back == null) {
            back(r, start);
            back = waitFor(r, v, st -> st != null && st.same(start));
            if (back == null || back == MOVING) return fail(c, r, key, who, "non è tornata alla stazione di partenza");
        }
        // riuscita
        Store.addVerified(c, key);
        String txt = "riuscita " + who + " · " + start.logText() + " → " + other.logText() + " → ritorno · " + key + " · tabella " + r.table();
        Store.setVerifyResult(c, txt);
        Store.event(c, "verifica " + txt);
        Diag.put("verifica.esito", "✓ " + txt);
        Guardiano.updateKey(c, "verifica riuscita");
        r.refreshSoon(true);
        LogSend.send(c, "verifica", null);
        return new String[]{"ok", txt};
    }

    private static final Stazione MOVING = new Stazione();

    interface Cond {
        boolean ok(Stazione s);
    }

    private static Stazione waitFor(Radio r, Veicolo v, Cond cond) {
        long until = SystemClock.uptimeMillis() + WAIT_CHANGE_MS;
        while (SystemClock.uptimeMillis() < until) {
            sleep(700);
            if (v.moving()) return MOVING;
            Radio.Stato s = r.read(false);
            if (cond.ok(s.current)) return s.current;
        }
        return null;
    }

    private static void back(Radio r, Stazione start) {
        try {
            r.doTune(start);
        } catch (Throwable ignored) {
        }
    }

    private static String[] later(Context c, String who, String why, boolean manual) {
        String txt = "rinviata (" + who + "): " + why;
        // 0.1.1: nella diagnostica il motivo senza i numeri che cambiano (velocità, secondi): una riga sola, non una al minuto
        String brief = "rinviata (" + who + "): " + why.replaceAll(" \\(.*$", "").replaceAll("\\d+ s", "pochi s");
        Diag.put("verifica.esito", "… " + brief);
        if (Radio.get(c).oldProfile()) Diag.put("radio.vecchia", "verifica " + brief);   // motivo per la radio vecchia
        if (manual) Store.setVerifyResult(c, txt);
        return new String[]{"rinviata", txt};
    }

    private static String[] fail(Context c, Radio r, String key, String who, String why) {
        int n = Store.verifyTries(c, key) + 1;
        Store.setVerifyTries(c, key, n);
        String txt = "non riuscita " + who + " (" + n + "/" + MAX_AUTO + "): " + why + " · resta l'app radio originale · " + key;
        Store.setVerifyResult(c, txt);
        Store.event(c, "verifica " + txt);
        Diag.put("verifica.esito", "✗ " + txt);
        Guardiano.updateKey(c, "verifica non riuscita");
        LogSend.send(c, "verifica", null);
        return new String[]{"fallita", txt};
    }

    private static void sleep(long ms) {
        try {
            Thread.sleep(ms);
        } catch (InterruptedException ignored) {
        }
    }
}
