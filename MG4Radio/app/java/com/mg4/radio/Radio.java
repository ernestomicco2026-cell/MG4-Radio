// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright © 2026 ernestomicco2026-cell e gli autori dei contributi
package com.mg4.radio;

import android.content.Context;
import android.graphics.Bitmap;
import android.os.Handler;
import android.os.HandlerThread;
import android.os.Looper;
import android.os.SystemClock;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

/**
 * Collegamento al servizio radio ORIGINALE dell'auto, che non si modifica mai. Due versioni:
 * <ul>
 *   <li>{@link RadioSaic}: SWI68 e SWI133, servizio com.saicmotor.service.radio (IRadioAppService), codici per versione
 *       del servizio come il launcher SWI68 (tabella standard, spostata 3A111/35301, sconosciuta);</li>
 *   <li>{@link RadioCar}: SWI69 e SWI132, servizio dentro l'app com.saicmotor.radio (IRadioManager + RadioMBService),
 *       come il launcher SWI69; preferiti ed elenco DAB nella cartella comune MG4/radio (il servizio non li dà).</li>
 * </ul>
 * Regole (blocchi 2 e 4 del prompt): nessuna chiamata che scrive i promemoria DAB (orderProgram / cancelOrderProgram),
 * nessuna cancellazione dei dati del servizio radio, nessun comando in risposta a cambi fatti da altre app: i comandi
 * partono solo da un tocco dell'utente o dalla verifica ({@link Verifica}). Le letture girano solo a schermata aperta o
 * durante la verifica.
 */
abstract class Radio {
    /** Perché la radio non si può usare adesso (0 = si può). */
    static final int OK = 0, NOT_LINKED = 1, OLD_WAIT = 2, FRAGILE = 3, NO_SERVICE = 4;

    interface Listener {
        void changed();
    }

    /** Fotografia dello stato, letta dalla schermata. */
    static final class Stato {
        int why = NOT_LINKED;
        /** Secondi che mancano ai 30 s delle radio vecchie. */
        int waitS;
        Stazione current;
        boolean playing;
        /** Copertina DAB (slideshow) e logo trasmesso dalla stazione DAB, se ci sono. */
        Bitmap cover, dabLogo;
        List<Stazione> fm = Collections.emptyList(), dab = Collections.emptyList(), favorites = Collections.emptyList();
        boolean scanning;
        long at;
    }

    private static volatile Radio instance;

    static synchronized Radio get(Context c) {
        if (instance == null) instance = Model.saic(c) ? new RadioSaic(c.getApplicationContext()) : new RadioCar(c.getApplicationContext());
        return instance;
    }

    static Radio peek() {
        return instance;
    }

    protected final Context ctx;
    protected final Handler bg, main = new Handler(Looper.getMainLooper());
    protected volatile Stato last = new Stato();
    private volatile Listener listener;
    private volatile boolean visible;
    private volatile long holdUntil;
    private volatile boolean holdPlaying;
    /** Ultimo comando dato (per la diagnostica). */
    protected volatile String lastCommand = "nessuno";
    /** Ultimi valori delle impostazioni letti (null = non letti), per la schermata senza chiamate dal thread principale. */
    protected volatile Boolean[] settings = new Boolean[Impostazioni.ALL.length];
    /** Auto in movimento (letto a ogni giro a schermata aperta): in marcia niente schermate complicate. */
    volatile boolean moving;

    /** Ultimo cambio di stazione visto (ms di uptime), per la verifica. */
    protected volatile long changedAt;

    Radio(Context c) {
        ctx = c;
        HandlerThread t = new HandlerThread("mg4-radio");
        t.start();
        bg = new Handler(t.getLooper());
    }

    // ---- da implementare ---------------------------------------------------------------------------------------

    /** Avvia i collegamenti (non blocca). */
    abstract void start();

    /** Una lettura completa (thread di lavoro). Restituisce il nuovo stato. */
    protected abstract Stato read(boolean full);

    protected abstract void doTune(Stazione s) throws Exception;

    protected abstract void doStep(boolean forward) throws Exception;

    protected abstract void doPlay(boolean play, Stazione cur) throws Exception;

    protected abstract void doBand(int band) throws Exception;

    /** Aggiunge (true) o toglie (false) dai preferiti. */
    protected abstract void doFavorite(Stazione s, boolean add) throws Exception;

    /** Aggiorna l'elenco della banda (ricerca: può interrompere la musica, solo su richiesta). */
    protected abstract void doRefresh(int band) throws Exception;

    /** Versione dell'app radio originale e del servizio radio (chiave della verifica). */
    abstract String appVersion();

    abstract String serviceVersion();

    /** Nome della tabella dei codici (per i log e la verifica). */
    abstract String table();

    /** La tabella è nota (verificata sugli APK): senza, niente sostituzione. */
    abstract boolean tableKnown();

    /** Impostazioni del servizio radio permesse su questo modello e versione (vedi {@link Impostazioni}). */
    abstract boolean settingSupported(int id);

    /** Legge un'impostazione: null se non si legge. */
    abstract Boolean getSetting(int id);

    /** Scrive un'impostazione e la rilegge: restituisce il valore riletto (null se non riletto). */
    abstract Boolean setSetting(int id, boolean on);

    /** Righe per la diagnostica. */
    abstract String diagLines();

    /** Segnale leggibile su questo modello. */
    abstract boolean signalSupported();

    /** Radio vecchia (RadioService.*, R40-R59): solo letture prudenti, nessun codice nuovo dal 21. */
    boolean oldProfile() {
        return false;
    }

    /** Copertina DAB leggibile su questo modello. */
    abstract boolean coverSupported();

    /** "Aggiorna" su questa banda fa una ricerca che può interrompere la musica (si chiede conferma). */
    boolean refreshStopsMusic(int band) {
        return false;
    }

    // ---- comune ----------------------------------------------------------------------------------------------------

    String verifyKey() {
        return appVersion() + "|" + serviceVersion();
    }

    void setListener(Listener l) {
        listener = l;
    }

    Stato state() {
        return last;
    }

    /** La schermata è aperta: letture ogni 1,5 s. Chiusa: nessuna lettura automatica. */
    void setVisible(boolean v) {
        visible = v;
        if (v) {
            start();
            bg.removeCallbacks(tick);
            bg.post(tick);
        }
    }

    // ---- 0.1.9: letture senza schermata, solo per il launcher collegato e la sorveglianza della Radio Fix ----------
    private volatile long remoteUntil;

    /** Letture anche a schermata chiusa per i prossimi ms (launcher che legge /stato, controllo della Radio Fix). */
    void remote(long ms) {
        long until = SystemClock.uptimeMillis() + ms;
        boolean was = remoteUntil > SystemClock.uptimeMillis() || visible;
        if (until > remoteUntil) remoteUntil = until;
        if (!was) {
            start();
            bg.removeCallbacks(tick);
            bg.post(tick);
        }
    }

    boolean reading() {
        return visible || remoteUntil > SystemClock.uptimeMillis();
    }

    private int round;
    private final Runnable tick = new Runnable() {
        @Override
        public void run() {
            if (!reading()) return;
            refreshNow((round++ % 20) == 0);
            bg.postDelayed(this, 1500);
        }
    };

    /** Lettura subito (thread di lavoro); full = anche preferiti ed elenchi. */
    protected void refreshNow(boolean full) {
        Stazione before = last.current;
        Stato s;
        try {
            s = read(full);
        } catch (Throwable e) {
            Diag.error("radio.lettura", e.getClass().getSimpleName());
            s = last;
        }
        if (SystemClock.uptimeMillis() < holdUntil) s.playing = holdPlaying;
        try {
            moving = Veicolo.get(ctx).moving();
        } catch (Throwable ignored) {
        }   // il comando appena dato prevale per 3 s
        s.at = System.currentTimeMillis();
        if (s.current != null && (before == null || !s.current.same(before))) changedAt = SystemClock.uptimeMillis();
        last = s;
        if (s.why == OK) bootCheck(s);   // 0.1.7: prima lettura dopo l'accensione
        if (Memoria.sbloccato(ctx)) Loghi.get(ctx).noteListened(s.current, s.dabLogo);   // 0.1.9: file solo dopo lo sblocco
        Collegamento.changed(ctx, s);   // 0.1.9: notifyChange per il launcher collegato (al più ogni 250 ms)
        Listener l = listener;
        if (l != null) main.post(l::changed);
    }

    /**
     * 0.1.3: stato per i log. Prima della prima apertura della schermata il servizio non si collega apposta (letture solo
     * a schermata aperta): nel log giornaliero si scrive così, invece di un "non collegato" che sembra un errore.
     */
    static String whyLog(Stato s) {
        if (s.why == NOT_LINKED && s.at == 0) return "schermata non ancora aperta in questa accensione (normale: si collega all'apertura)";
        return whyText(s.why);
    }

    /** Schermata aperta (le letture automatiche e quelle chieste dagli eventi del servizio girano solo così). */
    boolean visible() {
        return visible;
    }

    void refreshSoon(boolean full) {
        if (!visible && !Verifica.running()) return;   // a schermata chiusa nessuna lettura (eventi del servizio compresi)
        bg.post(() -> refreshNow(full));
    }

    // ---- 0.1.7: niente partenza da sola all'accensione (issue MG4 Radio #1) ---------------------------------------

    private static volatile boolean userCommand, bootChecked;
    static volatile String avvio = Controlli.WAIT + " nessuna lettura ancora in questa accensione";

    private void bootCheck(Stato s) {
        if (!bootChecked) {
            bootChecked = true;
            long since = SystemClock.elapsedRealtime();
            Avvio.Decisione d = Avvio.decidi(Store.lastSound(ctx), since, s.playing, userCommand,
                    SystemClock.uptimeMillis() - Guardiano.voiceSeenAt < 60_000, Store.lastSoundBeforeOff(ctx));
            avvio = Controlli.SI + " " + d.riga;
            Store.event(ctx, "radio.avvio: " + d.riga + " · " + (since / 1000) + " s dall'accensione · prima dello sblocco: "
                    + (Memoria.sbloccato(ctx) ? "no" : "sì"));
            if (d.azione == Avvio.Azione.PAUSA && RadioVecchia.blocked(ctx)) {   // stesse protezioni dei comandi
                Store.event(ctx, "radio.avvio: pausa non mandata, comandi fermi: " + RadioVecchia.reason());
            } else if (d.azione == Avvio.Azione.PAUSA) {
                Stazione cur = s.current;
                bg.post(() -> {
                    try {
                        doPlay(false, cur);
                        Store.event(ctx, "radio.avvio: pausa rimessa (stato salvato allo spegnimento)");
                    } catch (Throwable e) {
                        Store.event(ctx, "radio.avvio: pausa non riuscita " + e.getClass().getSimpleName());
                    }
                });
                Store.setLastSound(ctx, false);
                return;
            }
        }
        Store.setLastSound(ctx, s.playing);   // stato da rispettare alla prossima accensione
    }

    /** Comando dato dall'utente: sul thread di lavoro, con riga nel log e rilettura. done riceve null o l'errore. */
    protected void command(String what, Cmd c, java.util.function.Consumer<String> done) {
        if (!Verifica.running()) userCommand = true;   // 0.1.7: comando dell'utente in questa accensione
        bg.post(() -> {
            String err = null;
            int why = last.why;
            if (why != OK) err = "radio non pronta (" + whyText(why) + ")";
            else if (RadioVecchia.blocked(ctx)) err = "comandi fermi fino al prossimo avvio: " + RadioVecchia.reason();   // 0.1.1
            else {
                try {
                    c.run();
                } catch (Throwable e) {
                    err = e.getClass().getSimpleName() + (e.getMessage() == null ? "" : " " + e.getMessage());
                }
            }
            lastCommand = what + (err == null ? " · ok" : " · non riuscito: " + err);
            Store.event(ctx, "comando " + lastCommand);
            refreshNow(false);
            bg.postDelayed(() -> refreshNow(true), 1200);
            String e2 = err;
            if (done != null) main.post(() -> done.accept(e2));
        });
    }

    interface Cmd {
        void run() throws Exception;
    }

    void tune(Stazione s, java.util.function.Consumer<String> done) {
        command("sintonia " + s.logText(), () -> doTune(s), done);
    }

    void step(boolean forward, java.util.function.Consumer<String> done) {
        command(forward ? "stazione successiva" : "stazione precedente", () -> doStep(forward), done);
    }

    void playPause(java.util.function.Consumer<String> done) {
        boolean play = !last.playing;
        holdPlaying = play;
        holdUntil = SystemClock.uptimeMillis() + 3000;
        Stazione cur = last.current;
        command(play ? "play" : "pausa", () -> doPlay(play, cur), done);
    }

    void band(int band, java.util.function.Consumer<String> done) {
        command("banda " + (band == Stazione.DAB ? "DAB" : "FM"), () -> doBand(band), done);
    }

    void favorite(Stazione s, boolean add, java.util.function.Consumer<String> done) {
        command((add ? "preferito aggiunto " : "preferito tolto ") + s.logText(), () -> doFavorite(s, add), done);
    }

    void refreshList(int band, java.util.function.Consumer<String> done) {
        command("aggiorna elenco " + (band == Stazione.DAB ? "DAB" : "FM"), () -> doRefresh(band), done);
    }

    /** Valore dell'impostazione letto per ultimo (null = non letto o non supportato). */
    Boolean cachedSetting(int id) {
        Boolean[] v = settings;
        return id >= 0 && id < v.length ? v[id] : null;
    }

    /** Scrive un'impostazione sul thread di lavoro e la rilegge; done riceve il valore riletto (null = non riuscito). */
    void writeSetting(int id, boolean on, java.util.function.Consumer<Boolean> done) {
        bg.post(() -> {
            Boolean got = setSetting(id, on);
            Boolean[] v = settings.clone();
            v[id] = got;
            settings = v;
            Store.event(ctx, "impostazione " + Impostazioni.name(id) + " = " + on + " → riletta " + (got == null ? "non letta" : got)
                    + (got != null && got == on ? " (ok)" : " (NON rimasta)"));
            if (done != null) main.post(() -> done.accept(got));
        });
    }

    /** La stazione è tra i preferiti. */
    boolean isFavorite(Stazione s) {
        if (s == null) return false;
        for (Stazione f : last.favorites) if (f.same(s)) return true;
        return false;
    }

    static String whyText(int why) {
        switch (why) {
            case OK: return "pronta";
            case NOT_LINKED: return "servizio radio non collegato";
            case OLD_WAIT: return "radio vecchia: attesa dei 30 s dopo l'avvio del servizio";
            case FRAGILE: return "servizio radio instabile: non lo uso fino al riavvio";
            default: return "servizio radio assente";
        }
    }

    /** Ordina: preferiti per nome, poi gli altri per nome (FM per frequenza se senza nome). */
    static List<Stazione> sorted(List<Stazione> in) {
        List<Stazione> out = new ArrayList<>(in);
        Collections.sort(out, (a, b) -> {
            if (a.name.isEmpty() != b.name.isEmpty()) return a.name.isEmpty() ? 1 : -1;
            if (a.name.isEmpty()) return Integer.compare(a.khz, b.khz);
            return a.name.compareToIgnoreCase(b.name);
        });
        return out;
    }

    /** Toglie i doppioni (stessa stazione). */
    static List<Stazione> unique(List<Stazione> in) {
        List<Stazione> out = new ArrayList<>();
        for (Stazione s : in) {
            boolean dup = false;
            for (Stazione o : out) if (o.same(s)) dup = true;
            if (!dup && s.valid()) out.add(s);
        }
        return out;
    }
}
