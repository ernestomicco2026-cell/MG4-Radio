// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright © 2026 ernestomicco2026-cell e gli autori dei contributi
package com.mg4.radio;

import android.content.ComponentName;
import android.content.Context;
import android.graphics.Bitmap;
import android.media.MediaMetadata;
import android.media.browse.MediaBrowser;
import android.media.session.MediaController;
import android.media.session.PlaybackState;
import android.os.Binder;
import android.os.IBinder;
import android.os.Parcel;
import android.os.RemoteException;
import android.os.SystemClock;

import java.util.ArrayList;
import java.util.List;

/**
 * SWI69 e SWI132: il servizio radio sta DENTRO l'app radio originale com.saicmotor.radio (uid di sistema), quindi
 * l'app originale non si disattiva mai. Come il launcher SWI69:
 * <ul>
 *   <li>IRadioManager (action com.saicmotor.IRadioService): stazione FM in onda (16), sintonia FM (1) e DAB (41);</li>
 *   <li>callback IRadioCallback (codici 1–5, uguali su SWI69 R45 e SWI132 R43: dal 6 in su sono diversi e non si usano)
 *       e IDabCallback (2 elenco, 3 stazione DAB, 4 testo DLS);</li>
 *   <li>sessione RadioMBService: nome, testo, logo DAB, play/pausa, avanti/indietro, cambio banda.</li>
 * </ul>
 * Il servizio non dà ai client esterni né i preferiti né l'elenco DAB: stanno nella cartella comune MG4/radio
 * ({@link Condivisa}), condivisi col launcher. L'elenco FM sono le stazioni ascoltate e trovate dalle ricerche.
 * Le impostazioni RDS/DAB l'app originale le cambia al suo interno: qui non si possono cambiare.
 */
final class RadioCar extends Radio {
    static final String PKG = "com.saicmotor.radio";
    private static final String ACTION = "com.saicmotor.IRadioService", MBS = "com.saicmotor.radio.service.RadioMBService";
    private static final String DESC = "com.android.car.radio.service.IRadioManager";
    private static final String CB = "com.android.car.radio.service.IRadioCallback", DAB_CB = "com.android.car.radio.service.IDabCallback";
    private static final int TUNE = 1, SCAN = 8, ADD_CB = 14, CURRENT = 16, ADD_DAB_CB = 37, DAB_TUNE = 41, DAB_QUERY = 46;
    /** Bande dell'app radio SWI69/SWI132 (FeatureUtil.getRadioBands: DAB, FM, AM). */
    private static final int BAND_AM = 0, BAND_FM = 1, BAND_DAB = 4;
    private static final String NEXT_BAND = "__ACTION_NEXT_SOURCE__", PREV_BAND = "__ACTION_PREV_SOURCE__";

    private final ServiceLink link;
    private volatile MediaBrowser browser;
    private volatile MediaController controller;
    private volatile boolean callbacks;
    private volatile Stazione fmCurrent, dabCurrent;
    private volatile String dabText = "";
    private volatile int bandFromCallback = -1;
    private volatile boolean scanning;
    private volatile long scanUntil;
    private volatile String lastRead = "";

    RadioCar(Context c) {
        super(c);
        link = new ServiceLink(c, "radio", ServiceLink.byAction(PKG, ACTION));
        link.setOnConnected(() -> {
            callbacks = false;
            refreshSoon(true);
        });
        Diag.put("radio.versione", appVersion());
        Diag.put("radio.codici", table());
    }

    @Override
    void start() {
        link.start();
        main.post(this::connectSession);
    }

    private void connectSession() {
        if (browser != null) return;
        try {
            browser = new MediaBrowser(ctx, new ComponentName(PKG, MBS), new MediaBrowser.ConnectionCallback() {
                @Override
                public void onConnected() {
                    try {
                        MediaController c = new MediaController(ctx, browser.getSessionToken());
                        c.registerCallback(new MediaController.Callback() {
                            @Override
                            public void onMetadataChanged(MediaMetadata m) {
                                refreshSoon(false);
                            }

                            @Override
                            public void onPlaybackStateChanged(PlaybackState s) {
                                refreshSoon(false);
                            }
                        }, main);
                        controller = c;
                        Diag.put("radio.sessione", "collegata");
                    } catch (Throwable e) {
                        Diag.error("radio.sessione", e.getClass().getSimpleName());
                    }
                }

                @Override
                public void onConnectionSuspended() {
                    controller = null;
                    Diag.put("radio.sessione", "sospesa");
                }

                @Override
                public void onConnectionFailed() {
                    controller = null;
                    browser = null;
                    Diag.put("radio.sessione", "non riuscita: riprovo tra 10 s");
                    main.postDelayed(RadioCar.this::connectSession, 10_000);
                }
            }, null);
            browser.connect();
        } catch (Throwable e) {
            browser = null;
            Diag.error("radio.sessione", e.getClass().getSimpleName());
        }
    }

    @Override
    String appVersion() {
        try {
            String v = ctx.getPackageManager().getPackageInfo(PKG, 0).versionName;
            return v == null || v.isEmpty() ? "senza nome" : v;
        } catch (Throwable e) {
            return "assente";
        }
    }

    @Override
    String serviceVersion() {
        return "interno all'app";
    }

    @Override
    String table() {
        return "IRadioManager (47 codici, uguali su SWI69 R45 e SWI132 R43)";
    }

    @Override
    boolean tableKnown() {
        String v = appVersion();
        return v.startsWith("A9_Radio_");
    }

    @Override
    boolean signalSupported() {
        return false;   // onSignalQualityChange ha 9 valori di significato non noto e codici diversi tra SWI69 e SWI132
    }

    @Override
    boolean coverSupported() {
        return false;   // la sessione dà un'immagine sola per il DAB: la si usa come logo, come il launcher SWI69
    }

    private IBinder b(String call) throws RemoteException {
        IBinder b = link.binder();
        if (b == null) throw new RemoteException("servizio radio non collegato");
        link.lastCall = call;
        return b;
    }

    // ---- letture --------------------------------------------------------------------------------------------------

    @Override
    protected Stato read(boolean full) {
        Stato s = new Stato();
        if ("assente".equals(appVersion())) s.why = NO_SERVICE;
        else if (link.fragile()) s.why = FRAGILE;
        else if (link.binder() == null && controller == null) s.why = NOT_LINKED;
        else s.why = OK;
        if (s.why == OK && link.binder() != null && !callbacks) registerCallbacks();
        if (s.why == OK && link.binder() != null) {
            try {
                Stazione cur = Rpc.call(b("stazione FM (16)"), DESC, CURRENT, Rpc.NONE, p -> Rpc.readNullable(p, RadioCar::readStation));
                if (cur != null) fmCurrent = cur;
            } catch (Throwable e) {
                Diag.error("radio.corrente", e.getClass().getSimpleName());
            }
        }
        MediaController c = controller;
        MediaMetadata m = c == null ? null : c.getMetadata();
        PlaybackState ps = c == null ? null : c.getPlaybackState();
        String author = m == null ? "" : nz(m.getString(MediaMetadata.METADATA_KEY_AUTHOR));
        String title = m == null ? "" : Stazione.rdsName(nz(m.getString(MediaMetadata.METADATA_KEY_TITLE)));
        String artist = m == null ? "" : nz(m.getString(MediaMetadata.METADATA_KEY_ARTIST));
        Bitmap art = m == null ? null : m.getBitmap(MediaMetadata.METADATA_KEY_ALBUM_ART);
        s.playing = ps != null && ps.getState() == PlaybackState.STATE_PLAYING;
        boolean dab = "DAB".equalsIgnoreCase(author) || m == null && bandFromCallback == BAND_DAB;
        if (dab) {
            Stazione d = dabCurrent != null ? dabCurrent.copy() : new Stazione();
            d.band = Stazione.DAB;
            if (!title.isEmpty()) d.name = title;
            d.text = !artist.isEmpty() ? artist : dabText;
            s.current = d.name.isEmpty() && d.sid == 0 ? null : d;
            s.dabLogo = art;
            if (s.current != null) Condivisa.rememberDab(ctx, s.current);
        } else if (fmCurrent != null) {
            Stazione f = fmCurrent.copy();
            if (!title.isEmpty() && !title.matches("[0-9.,\\s]*(MHz|kHz)?")) f.name = title;
            f.text = artist;
            s.current = f;
            Condivisa.rememberFm(ctx, f);
        }
        lastRead = s.current == null ? "nessuna stazione" : "ok " + s.current.logText() + " · pty " + s.current.pty + (s.playing ? " · in onda" : "");
        if (scanning && SystemClock.uptimeMillis() > scanUntil) scanning = false;
        s.scanning = scanning;
        s.favorites = Condivisa.favorites(ctx);
        s.dab = sorted(Condivisa.dabList(ctx));
        s.fm = sorted(Condivisa.fmList(ctx));
        return s;
    }

    private static String nz(String s) {
        return s == null ? "" : s.trim();
    }

    /** RadioStation: kHz, sottocanale, banda, RadioRds (nome della classe + campi, o null). */
    private static Stazione readStation(Parcel p) {
        Stazione st = new Stazione();
        st.khz = p.readInt();
        p.readInt();
        int band = p.readInt();
        String cls = p.readString();
        if (cls != null) {
            st.name = Stazione.rdsName(nz(p.readString()));
            p.readString();
            p.readString();
        }
        st.band = band == BAND_DAB ? Stazione.DAB : Stazione.FM;
        return band == BAND_AM ? null : st;
    }

    /** RadioDabStation (ordine di writeToParcel). */
    private static Stazione readDab(Parcel p) {
        Stazione st = new Stazione();
        st.band = Stazione.DAB;
        st.pty = p.readInt();
        st.name = Stazione.rdsName(nz(p.readString()));
        st.sid = p.readLong();
        st.ensemble = nz(p.readString());
        st.eid = p.readInt();
        st.index = p.readInt();
        st.type = p.readInt();
        st.channel = p.readInt();
        return st;
    }

    private static void writeDab(Parcel p, Stazione st) {
        p.writeInt(1);
        p.writeInt(st.pty);
        p.writeString(st.name);
        p.writeLong(st.sid);
        p.writeString(st.ensemble);
        p.writeInt(st.eid);
        p.writeInt(st.index);
        p.writeInt(st.type);
        p.writeInt(st.channel);
    }

    // ---- callback ---------------------------------------------------------------------------------------------------

    private final Binder radioCb = new Binder() {
        @Override
        protected boolean onTransact(int code, Parcel data, Parcel reply, int flags) {
            if (code == INTERFACE_TRANSACTION) {
                if (reply != null) reply.writeString(CB);
                return true;
            }
            try {
                data.enforceInterface(CB);
                if (code == 1) {                       // onRadioStationChanged(RadioStation)
                    if (data.readInt() != 0) {
                        Stazione st = readStation(data);
                        if (st != null) fmCurrent = st;
                    }
                } else if (code == 3) {                // onRadioBandChanged(int)
                    bandFromCallback = data.readInt();
                } else if (code == 4) {                // onScanStarted(int)
                    scanning = true;
                    scanUntil = SystemClock.uptimeMillis() + 120_000;
                } else if (code == 5) {                // onScanFinished(int banda, List<RadioStation>)
                    int band = data.readInt();
                    int n = data.readInt();
                    List<Stazione> found = new ArrayList<>();
                    for (int i = 0; i < n && i < 200; i++) if (data.readInt() != 0) {
                        Stazione st = readStation(data);
                        if (st != null) found.add(st);
                    }
                    scanning = false;
                    if (band != BAND_DAB && !found.isEmpty()) Condivisa.mergeFm(ctx, found);
                    Diag.put("radio.ricerca", "finita: " + found.size() + " stazioni");
                }
            } catch (Throwable e) {
                Diag.error("radio.callback", e.getClass().getSimpleName());
            }
            if (reply != null) reply.writeNoException();
            if (code >= 1 && code <= 5) refreshSoon(code == 5);
            return true;
        }
    };

    private final Binder dabCb = new Binder() {
        @Override
        protected boolean onTransact(int code, Parcel data, Parcel reply, int flags) {
            if (code == INTERFACE_TRANSACTION) {
                if (reply != null) reply.writeString(DAB_CB);
                return true;
            }
            try {
                data.enforceInterface(DAB_CB);
                if (code == 2) {                       // notifyDabStationListInfoChanged(List<RadioDabStation>)
                    int n = data.readInt();
                    List<Stazione> out = new ArrayList<>();
                    for (int i = 0; i < n && i < 300; i++) if (data.readInt() != 0) out.add(readDab(data));
                    if (!out.isEmpty()) Condivisa.mergeDab(ctx, out);
                    Diag.put("radio.dab.elenco", out.size() + " stazioni dal servizio");
                } else if (code == 3) {                // notifyDabMainInfoChanged(RadioDabStation)
                    if (data.readInt() != 0) {
                        dabCurrent = readDab(data);
                        bandFromCallback = BAND_DAB;
                    }
                } else if (code == 4) {                // notifyDabDLSChanged(char[])
                    char[] t = data.createCharArray();
                    dabText = t == null ? "" : new String(t).trim();
                }
            } catch (Throwable e) {
                Diag.error("radio.dab.callback", e.getClass().getSimpleName());
            }
            if (reply != null) reply.writeNoException();
            if (code >= 2 && code <= 4) refreshSoon(code == 2);
            return true;
        }
    };

    private void registerCallbacks() {
        try {
            Rpc.call(b("callback radio (14)"), DESC, ADD_CB, p -> p.writeStrongBinder(radioCb));
            Rpc.call(b("callback DAB (37)"), DESC, ADD_DAB_CB, p -> p.writeStrongBinder(dabCb));
            callbacks = true;
            Diag.put("radio.ascolto", "registrato");
        } catch (Throwable e) {
            Diag.error("radio.ascolto", e.getClass().getSimpleName());
        }
    }

    // ---- comandi ----------------------------------------------------------------------------------------------------

    private MediaController.TransportControls tc() throws RemoteException {
        MediaController c = controller;
        if (c == null) throw new RemoteException("sessione radio non collegata");
        return c.getTransportControls();
    }

    @Override
    protected void doTune(Stazione s) throws Exception {
        if (s.dab()) {
            Stazione d = s;
            if (d.sid == 0) for (Stazione x : Condivisa.dabList(ctx)) if (x.name.equalsIgnoreCase(s.name)) { d = x; break; }
            Stazione dd = d;
            Rpc.call(b("sintonia DAB (41)"), DESC, DAB_TUNE, p -> writeDab(p, dd));
            bandFromCallback = BAND_DAB;
        } else {
            Rpc.call(b("sintonia FM (1)"), DESC, TUNE, p -> {
                p.writeInt(1);
                p.writeInt(s.khz);
                p.writeInt(0);
                p.writeInt(BAND_FM);
                p.writeString(null);   // RadioRds assente
            });
            bandFromCallback = BAND_FM;
        }
    }

    @Override
    protected void doStep(boolean forward) throws Exception {
        if (forward) tc().skipToNext();
        else tc().skipToPrevious();
    }

    @Override
    protected void doPlay(boolean play, Stazione cur) throws Exception {
        if (play) tc().play();
        else tc().pause();
    }

    @Override
    protected void doBand(int band) throws Exception {
        Stazione cur = last.current;
        int curBand = cur == null ? -1 : cur.dab() ? Stazione.DAB : Stazione.FM;
        if (curBand == band) {
            tc().play();
            return;
        }
        // come il launcher SWI69: la sessione cambia banda nell'ordine DAB → FM → AM
        String action = band == Stazione.FM ? (curBand == Stazione.DAB ? NEXT_BAND : PREV_BAND) : (curBand == Stazione.FM ? PREV_BAND : NEXT_BAND);
        tc().sendCustomAction(action, null);
        bandFromCallback = band == Stazione.DAB ? BAND_DAB : BAND_FM;
    }

    @Override
    protected void doFavorite(Stazione s, boolean add) {
        if (!Condivisa.setFavorite(ctx, s, add)) throw new IllegalStateException("cartella comune non scrivibile");
    }

    @Override
    protected void doRefresh(int band) throws Exception {
        if (band == Stazione.DAB) {
            Rpc.call(b("elenco DAB (46)"), DESC, DAB_QUERY, Rpc.NONE);
        } else {
            scanning = true;
            scanUntil = SystemClock.uptimeMillis() + 120_000;
            Rpc.call(b("ricerca FM (8)"), DESC, SCAN, Rpc.NONE);   // solo su richiesta: può interrompere la musica
        }
    }

    // ---- impostazioni: non raggiungibili dall'esterno su SWI69/SWI132 -----------------------------------------------

    @Override
    boolean settingSupported(int id) {
        return false;
    }

    @Override
    boolean refreshStopsMusic(int band) {
        return band != Stazione.DAB;   // ricerca FM del servizio (codice 8): la musica si ferma per la durata
    }

    @Override
    Boolean getSetting(int id) {
        return null;
    }

    @Override
    Boolean setSetting(int id, boolean on) {
        return null;
    }

    @Override
    String diagLines() {
        Stato s = last;
        return "radio: SWI69/SWI132 · app " + appVersion() + " · " + table() + '\n'
                + "radio: collegamento " + link.state() + (link.fragile() ? " (fragile)" : "") + " · sessione "
                + (controller != null ? "collegata" : "no") + " · stato " + whyLog(s) + " · ultima lettura " + lastRead
                + " · preferiti " + s.favorites.size() + " · elenco FM " + s.fm.size() + " · DAB " + s.dab.size()
                + " · callback " + (callbacks ? "sì" : "no") + " · ultimo comando " + lastCommand + '\n';
    }
}
