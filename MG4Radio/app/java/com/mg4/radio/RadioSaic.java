// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright © 2026 ernestomicco2026-cell e gli autori dei contributi
package com.mg4.radio;

import android.content.Context;
import android.content.pm.PackageInfo;
import android.graphics.Bitmap;
import android.os.Binder;
import android.os.IBinder;
import android.os.Parcel;
import android.os.RemoteException;

import java.util.ArrayList;
import java.util.List;

/**
 * SWI68 e SWI133: servizio radio SAIC com.saicmotor.service.radio, AIDL com.saicmotor.sdk.radio.IRadioAppService.
 * <p>
 * Tabelle dei codici verificate sugli APK (firmware in ProgettiMG4/Launcher e mg4-launcher-logs/SWI68/firmware): i codici
 * fino al 20 sono uguali ovunque; dal 21 dipendono dalla versione del servizio.
 * <ul>
 *   <li><b>standard</b>: RadioService.44231 (R46), 4C051 (R59), 48071 (Israele, Australia, Malesia),
 *       1.0.0_EH32_SOP_… (R63–R73, turca, con o senza Radio Fix), SWI133 1.0.2_EH32_MCE24_SOP_…, my24 1.0.1_2401301922;</li>
 *   <li><b>spostata</b> di uno dal 21 (manca getLastRadioInfo): RadioService.3A111 (R40, logo DAB = 51) e
 *       RadioService.35301 (senza logo DAB);</li>
 *   <li><b>sconosciuta</b>: nessun codice dal 21 in su (potrebbero essere altri metodi).</li>
 * </ul>
 * MAI orderProgram / cancelOrderProgram (23/24 standard, 22/23 spostata): scrivono i promemoria DAB, e un promemoria
 * vuoto fa crashare il servizio (e sulle radio vecchie riavvia l'infotainment). In questa classe quei codici non ci sono.
 * <p>
 * Radio vecchie (versione "RadioService.…", R40–R59 e 48071): collegamento senza avvio (non si fa partire il servizio),
 * nessuna chiamata nei primi 30 s dal collegamento, protezione del servizio fragile.
 */
final class RadioSaic extends Radio {
    static final String PKG = "com.saicmotor.service.radio", ACTION = "com.saicmotor.service.radio.radioservice";
    private static final String DESC = "com.saicmotor.sdk.radio.IRadioAppService";
    private static final String LISTENER = "com.saicmotor.sdk.radio.IRadioListener";
    // codici uguali in tutte le versioni (fino al 20)
    private static final int ADD_LISTENER = 1, REMOVE_LISTENER = 2, ADD_COLLECTION = 3, CANCEL_COLLECTION = 4,
            CANCEL_DAB_COLLECTION = 5, GET_COLLECTIONS = 7, TUNE = 8, TUNE_DAB = 9, NEXT = 13, PREVIOUS = 14,
            SET_MUTED = 18, CURRENT = 19;
    private static final int BAND_FM = 2, BAND_DAB = 4;
    private static final long OLD_SETTLE_MS = 30_000;

    /** Codici dal 21 in su per la versione del servizio (-1 = non usare). */
    private final int cLast, cList, cPlay, cPause, cDabLogo, cSetAf, cGetAf, cDabQuery;
    private final String tableName, svcVersion, svcApk;
    private final boolean known, old;

    private final ServiceLink link;
    private boolean listening;
    private volatile Bitmap dabLogo;
    private volatile long dabLogoSid;
    private volatile List<Stazione> favFm = new ArrayList<>(), favDab = new ArrayList<>(), listFm = new ArrayList<>(),
            listDab = new ArrayList<>();
    private volatile String lastRead = "";
    private volatile int rawRssi = Integer.MIN_VALUE;

    RadioSaic(Context c) {
        super(c);
        String v = "", apk = "";
        try {
            PackageInfo pi = c.getPackageManager().getPackageInfo(PKG, 0);
            v = pi.versionName == null ? "" : pi.versionName;
            apk = pi.applicationInfo.sourceDir == null ? "" : pi.applicationInfo.sourceDir;
        } catch (Throwable ignored) {
        }
        svcVersion = v;
        svcApk = apk.substring(apk.lastIndexOf('/') + 1);
        old = v.startsWith("RadioService.") || apk.contains("RadioService_eh32");
        if ("RadioService.3A111".equals(v) || "RadioService.35301".equals(v)) {
            boolean logo = "RadioService.3A111".equals(v);
            tableName = "spostata di uno dal 21" + (logo ? "" : ", senza logo DAB") + " (" + v.substring(13) + ")";
            cLast = -1; cList = 21; cPlay = 26; cPause = 27; cDabLogo = logo ? 51 : -1; cSetAf = 29; cGetAf = 34; cDabQuery = 48;
            known = true;
        } else if ("RadioService.44231".equals(v) || "RadioService.4C051".equals(v) || "RadioService.48071".equals(v)
                || v.startsWith("1.0.0_EH32_SOP_") || v.startsWith("1.0.2_EH32_MCE24_SOP_") || v.startsWith("1.0.1_2401301922")) {
            tableName = "standard";
            cLast = 21; cList = 22; cPlay = 27; cPause = 28; cDabLogo = 52; cSetAf = 30; cGetAf = 35; cDabQuery = 49;
            known = true;
        } else {
            tableName = "sconosciuta: niente codici dal 21 in su";
            cLast = -1; cList = -1; cPlay = -1; cPause = -1; cDabLogo = -1; cSetAf = -1; cGetAf = -1; cDabQuery = -1;
            known = false;
        }
        link = new ServiceLink(c, "radio", ServiceLink.byAction(PKG, ACTION));
        link.setAutoCreate(!old);   // radio vecchie: ci si collega solo se l'auto ha già avviato il servizio
        link.setOnConnected(() -> {
            listening = false;
            refreshSoon(true);
        });
        Diag.put("radio.versione", (v.isEmpty() ? "assente" : v) + " · " + (svcApk.isEmpty() ? "?" : svcApk)
                + (v.contains("radiofix") ? " · Radio Fix presente" : ""));
        Diag.put("radio.codici", tableName);
        Diag.put("radio.profilo", old ? "vecchio: collegamento senza avvio, comandi dopo 30 s" : "normale");
    }

    @Override
    void start() {
        if (!svcVersion.isEmpty()) link.start();
    }

    @Override
    String appVersion() {
        try {
            String v = ctx.getPackageManager().getPackageInfo("com.saicmotor.hmi.radio", 0).versionName;
            return v == null || v.isEmpty() ? "senza nome" : v;
        } catch (Throwable e) {
            return "assente";
        }
    }

    @Override
    String serviceVersion() {
        return svcVersion.isEmpty() ? "assente" : svcVersion;
    }

    @Override
    String table() {
        return tableName;
    }

    @Override
    boolean tableKnown() {
        return known;
    }

    @Override
    boolean oldProfile() {
        return old;
    }

    @Override
    boolean signalSupported() {
        // 0.1.1: nessuna versione del servizio SAIC studiata (R40-R73, 35301, 48071, TUR, my24) scrive il segnale nel
        // RadioBean: setRssi non è mai chiamato e onSignalInfoChanged finisce solo nel log del servizio. Quindi la tacca
        // si mostra solo se il servizio passa davvero un valore (rssi diverso da 0 almeno una volta); altrimenti è
        // "non disponibile". Nessun codice nuovo: è lo stesso campo letto con il codice 19.
        return rssiSeen;
    }

    private volatile boolean rssiSeen;

    @Override
    boolean coverSupported() {
        return true;
    }

    /** Motivo per cui ora non si chiama il servizio (0 = si può). */
    private int block(Stato s) {
        if (svcVersion.isEmpty()) return NO_SERVICE;
        if (link.fragile()) return FRAGILE;
        IBinder b = link.binder();
        if (b == null) return NOT_LINKED;
        if (old) {
            long left = OLD_SETTLE_MS - link.upMs();
            if (left > 0) {
                s.waitS = (int) (left / 1000 + 1);
                return OLD_WAIT;
            }
        }
        return OK;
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
        s.why = block(s);
        if (s.why != OK) {
            s.favorites = last.favorites;
            s.fm = last.fm;
            s.dab = last.dab;
            return s;
        }
        try {
            IBinder b = b("stazione corrente (19)");
            Object[] cur = Rpc.call(b, DESC, CURRENT, Rpc.NONE, p -> Rpc.readNullable(p, RadioSaic::readBean));
            if (cur != null) {
                Stazione st = (Stazione) cur[0];
                s.current = st;
                s.playing = (Integer) cur[1] == 1;
                s.cover = (Bitmap) cur[2];
                rawRssi = (Integer) cur[3];
                st.signal = level(rawRssi);
                if (rawRssi != 0 && rawRssi != Integer.MIN_VALUE && !rssiSeen) {
                    rssiSeen = true;
                    Diag.put("radio.segnale.fonte", "campo rssi del RadioBean (codice 19): " + rawRssi);
                }
                lastRead = "ok " + st.logText() + " · stato " + cur[1] + " · rssi " + rawRssi + " · pty " + st.pty;
            } else {
                lastRead = "nessuna stazione";
            }
        } catch (Throwable e) {
            lastRead = "errore " + e.getClass().getSimpleName();
            Diag.error("radio.corrente", e.toString());
        }
        Stazione cur = s.current;
        if (cur != null && cur.dab() && cDabLogo >= 0) {
            if (cur.sid != dabLogoSid || dabLogo == null) {
                try {
                    dabLogo = Rpc.call(b("logo DAB (" + cDabLogo + ")"), DESC, cDabLogo, Rpc.NONE,
                            p -> Rpc.readNullable(p, Bitmap.CREATOR::createFromParcel));
                    dabLogoSid = cur.sid;
                } catch (Throwable e) {
                    Diag.error("radio.logoDab", e.getClass().getSimpleName());
                }
            }
            s.dabLogo = dabLogo;
        }
        if (full) {
            favFm = list(GET_COLLECTIONS, BAND_FM, "preferiti FM (7)", favFm);
            favDab = list(GET_COLLECTIONS, BAND_DAB, "preferiti DAB (7)", favDab);
            if (cList >= 0) {
                listFm = list(cList, BAND_FM, "elenco FM (" + cList + ")", listFm);
                listDab = list(cList, BAND_DAB, "elenco DAB (" + cList + ")", listDab);
            }
            if (known && !listening) listen();
            if (settingSupported(Impostazioni.AF)) {
                Boolean[] v = new Boolean[Impostazioni.ALL.length];
                for (int id : Impostazioni.ALL) v[id] = getSetting(id);
                settings = v;
            }
        }
        List<Stazione> fav = new ArrayList<>(favFm);
        fav.addAll(favDab);
        s.favorites = unique(fav);
        s.fm = sorted(unique(listFm));
        s.dab = sorted(unique(listDab));
        return s;
    }

    private List<Stazione> list(int code, int band, String what, List<Stazione> old) {
        try {
            List<Stazione> l = Rpc.call(b(what), DESC, code, p -> p.writeInt(band), RadioSaic::readBeans);
            Diag.put("radio." + what.substring(0, what.indexOf(' ')) + (band == BAND_DAB ? ".dab" : ".fm"),
                    (l == null ? 0 : l.size()) + " stazioni");
            return l == null ? old : l;
        } catch (Throwable e) {
            Diag.error("radio." + what, e.getClass().getSimpleName());
            return old;
        }
    }

    /** Segnale 0–4 dall'RSSI del servizio (scala da tarare con i log: il valore grezzo è nella diagnostica). */
    private static int level(int rssi) {
        if (rssi == Integer.MIN_VALUE || rssi <= 0) return -1;
        return rssi >= 40 ? 4 : rssi >= 30 ? 3 : rssi >= 20 ? 2 : rssi >= 10 ? 1 : 0;
    }

    /**
     * Un RadioBean completo (ordine di writeToParcel, uguale in tutte le versioni analizzate):
     * {Stazione, stato (1 in onda), copertina DAB o null, rssi}.
     */
    private static Object[] readBean(Parcel p) {
        Stazione st = new Stazione();
        p.readByte();                                   // enable
        String name = p.readString();
        p.readByte();                                   // isRds
        p.readString();                                 // cover (percorso)
        st.khz = p.readInt();
        int type = p.readInt();
        int state = p.readInt();
        p.readByte();                                   // isCollection
        String sub = p.readString();                    // subStationName
        int rssi = p.readInt();
        st.eid = p.readInt();
        st.sid = p.readLong();
        st.pty = p.readInt();
        st.secId = p.readInt();
        st.index = p.readInt();
        char[] service = p.createCharArray();
        char[] ensemble = p.createCharArray();
        p.createCharArray();                            // dlPlus
        char[] dls = p.createCharArray();
        p.readByte();                                   // isTitle
        Bitmap cover = null;
        int slides = p.readInt();                       // slideshow DAB (List<Bitmap>)
        for (int k = 0; k < slides && k < 50; k++) {
            if (p.readInt() == 0) continue;
            Bitmap bm = Bitmap.CREATOR.createFromParcel(p);
            if (cover == null) cover = bm;
        }
        int subs = p.readInt();                         // sotto-programmi DAB (DabSubRadioBean)
        for (int k = 0; k < subs && k < 50; k++) {
            if (p.readInt() == 0) continue;
            p.readString();
            p.readString();
            p.readInt();
            p.readLong();
            p.readInt();
            p.readInt();
            p.readInt();
        }
        try {
            p.readParcelable(RadioSaic.class.getClassLoader());   // RadioMetadata (classe di sistema): ultimo campo
        } catch (Throwable ignored) {
            // classe non trovata: il campo è l'ultimo del bean, la stazione letta fin qui resta buona
        }
        st.band = type == BAND_DAB ? Stazione.DAB : Stazione.FM;
        String sv = service != null ? new String(service).trim() : "";
        st.name = Stazione.rdsName(st.dab() && !sv.isEmpty() ? sv : name == null ? "" : name);
        st.ensemble = ensemble != null ? new String(ensemble).trim() : "";
        String text = dls != null ? new String(dls).trim() : "";
        st.text = !text.isEmpty() ? text : sub == null ? "" : sub.trim();
        return new Object[]{st, state, cover, rssi};
    }

    /** Lista di RadioBean (createTypedArrayList); le copertine degli elenchi non servono e si lasciano andare. */
    private static List<Stazione> readBeans(Parcel p) {
        List<Stazione> out = new ArrayList<>();
        int n = p.readInt();
        for (int i = 0; i < n && i < 120; i++) {
            if (p.readInt() == 0) continue;
            Object[] o = readBean(p);
            Stazione st = (Stazione) o[0];
            st.text = "";
            Bitmap cover = (Bitmap) o[2];
            if (cover != null) cover.recycle();
            out.add(st);
        }
        return out;
    }

    /**
     * RadioBean da mandare a addCollection: il servizio usa solo tipo e frequenza (FM) o servizio ed ensemble (DAB)
     * (AmFmRadioOptions / DabRadioOptions.addCollection, R69). Gli altri campi vuoti, nell'ordine di writeToParcel.
     */
    private static void writeBean(Parcel p, Stazione s) {
        p.writeInt(1);                                  // non null
        p.writeByte((byte) 1);                          // enable
        p.writeString(s.name);
        p.writeByte((byte) 0);                          // isRds
        p.writeString(null);                            // cover
        p.writeInt(s.khz);
        p.writeInt(s.dab() ? BAND_DAB : BAND_FM);
        p.writeInt(0);                                  // state
        p.writeByte((byte) 0);                          // isCollection
        p.writeString(null);                            // subStationName
        p.writeInt(0);                                  // rssi
        p.writeInt(s.eid);
        p.writeLong(s.sid);
        p.writeInt(s.pty);
        p.writeInt(s.secId);
        p.writeInt(s.index);
        p.writeCharArray(s.dab() ? s.name.toCharArray() : null);
        p.writeCharArray(s.dab() ? s.ensemble.toCharArray() : null);
        p.writeCharArray(null);                         // dlPlus
        p.writeCharArray(null);                         // dls
        p.writeByte((byte) 0);                          // isTitle
        p.writeInt(-1);                                 // slideshow: lista nulla
        p.writeInt(-1);                                 // sotto-programmi: lista nulla
        p.writeString(null);                            // RadioMetadata nulla (writeParcelable)
    }

    // ---- ascolto degli eventi (solo con la tabella nota) ------------------------------------------------------------

    private final Binder events = new Binder() {
        @Override
        protected boolean onTransact(int code, Parcel data, Parcel reply, int flags) {
            if (code == INTERFACE_TRANSACTION) {
                if (reply != null) reply.writeString(LISTENER);
                return true;
            }
            if (reply != null) reply.writeNoException();
            // 2 elenco, 4 stazione, 5 preferiti, 6 play/pausa, 7 testo, 14 logo DAB: si rilegge (niente comandi)
            if (!visible()) return true;   // a schermata chiusa nessuna lettura
            if (code == 2 || code == 5) refreshSoon(true);
            else if (code == 4 || code == 6 || code == 7 || code == 14) refreshSoon(false);
            return true;
        }
    };

    private void listen() {
        try {
            Rpc.call(b("ascolto (1)"), DESC, ADD_LISTENER, p -> p.writeStrongBinder(events));
            listening = true;
            Diag.put("radio.ascolto", "registrato");
        } catch (Throwable e) {
            Diag.error("radio.ascolto", e.getClass().getSimpleName());
        }
    }

    // ---- comandi ----------------------------------------------------------------------------------------------------

    @Override
    protected void doTune(Stazione s) throws Exception {
        if (s.dab()) {
            Rpc.call(b("sintonia DAB (9)"), DESC, TUNE_DAB, p -> {
                p.writeInt(s.index);
                p.writeLong(s.sid);
                p.writeInt(s.eid);
                p.writeInt(s.secId);
            });
        } else {
            Rpc.call(b("sintonia FM (8)"), DESC, TUNE, p -> {
                p.writeInt(BAND_FM);
                p.writeInt(s.khz);
            });
        }
    }

    @Override
    protected void doStep(boolean forward) throws Exception {
        Stazione cur = last.current;
        int band = cur != null && cur.dab() ? BAND_DAB : BAND_FM;
        Rpc.call(b(forward ? "successiva (13)" : "precedente (14)"), DESC, forward ? NEXT : PREVIOUS, p -> p.writeInt(band),
                Parcel::readInt);
    }

    @Override
    protected void doPlay(boolean play, Stazione cur) throws Exception {
        int band = cur != null && cur.dab() ? BAND_DAB : BAND_FM;
        if (!play) {
            // pausa: setMuted(false, banda), lo stesso comando del launcher MG e del launcher MG4
            Rpc.call(b("pausa (18)"), DESC, SET_MUTED, p -> {
                p.writeInt(0);
                p.writeInt(band);
            });
            return;
        }
        // play: prende la sorgente radio (srcPlayRadio) se la tabella è nota, poi risintonizza la stazione
        if (cPlay >= 0) Rpc.call(b("sorgente radio (" + cPlay + ")"), DESC, cPlay, Rpc.NONE, Parcel::readInt);
        if (cur != null && cur.valid()) doTune(cur);
    }

    @Override
    protected void doBand(int band) throws Exception {
        int sb = band == Stazione.DAB ? BAND_DAB : BAND_FM;
        Stazione st = null;
        if (cLast >= 0) {
            try {
                Object[] o = Rpc.call(b("ultima della banda (" + cLast + ")"), DESC, cLast, p -> p.writeInt(sb),
                        p -> Rpc.readNullable(p, RadioSaic::readBean));
                if (o != null && ((Stazione) o[0]).band == band && ((Stazione) o[0]).valid()) st = (Stazione) o[0];
            } catch (Throwable e) {
                Diag.error("radio.banda.ultima", e.getClass().getSimpleName());
            }
        }
        if (st == null) for (Stazione f : last.favorites) if (f.band == band && f.valid()) { st = f; break; }
        if (st == null) for (Stazione f : band == Stazione.DAB ? last.dab : last.fm) if (f.valid()) { st = f; break; }
        if (st == null && band == Stazione.FM) {
            st = new Stazione();
            st.khz = 87500;
        }
        if (st == null) throw new IllegalStateException("nessuna stazione DAB nota");
        if (cPlay >= 0) Rpc.call(b("sorgente radio (" + cPlay + ")"), DESC, cPlay, Rpc.NONE, Parcel::readInt);
        doTune(st);
    }

    @Override
    protected void doFavorite(Stazione s, boolean add) throws Exception {
        if (add) {
            Rpc.call(b("preferito aggiunto (3)"), DESC, ADD_COLLECTION, p -> writeBean(p, s));
        } else if (s.dab()) {
            Rpc.call(b("preferito DAB tolto (5)"), DESC, CANCEL_DAB_COLLECTION, p -> {
                p.writeInt((int) s.sid);
                p.writeInt(s.eid);
            });
        } else {
            Rpc.call(b("preferito FM tolto (4)"), DESC, CANCEL_COLLECTION, p -> {
                p.writeInt(BAND_FM);
                p.writeInt(s.khz);
            });
        }
    }

    @Override
    protected void doRefresh(int band) throws Exception {
        // DAB: richiesta dell'elenco al servizio (non interrompe l'audio). FM: l'elenco lo tiene aggiornato il servizio
        // (e Radio Fix, se c'è, senza interrompere la musica): si rilegge e basta, nessuna ricerca che spegne l'audio.
        if (band == Stazione.DAB && cDabQuery >= 0) Rpc.call(b("elenco DAB (" + cDabQuery + ")"), DESC, cDabQuery, Rpc.NONE);
        refreshNow(true);
    }

    // ---- impostazioni (AF, TA, regionale, EON, collegamento DAB-FM) --------------------------------------------------

    @Override
    boolean settingSupported(int id) {
        return known && cSetAf >= 0 && id >= Impostazioni.AF && id <= Impostazioni.LINK;
    }

    @Override
    Boolean getSetting(int id) {
        if (!settingSupported(id) || block(new Stato()) != OK) return null;
        try {
            return Rpc.call(b("impostazione " + id + " (" + (cGetAf + id) + ")"), DESC, cGetAf + id, Rpc.NONE, p -> p.readInt() != 0);
        } catch (Throwable e) {
            Diag.error("radio.impostazione." + id, e.getClass().getSimpleName());
            return null;
        }
    }

    @Override
    Boolean setSetting(int id, boolean on) {
        if (!settingSupported(id) || block(new Stato()) != OK) return null;
        try {
            Rpc.call(b("impostazione " + id + " = " + on + " (" + (cSetAf + id) + ")"), DESC, cSetAf + id, p -> p.writeInt(on ? 1 : 0));
        } catch (Throwable e) {
            Diag.error("radio.impostazione." + id, e.getClass().getSimpleName());
            return null;
        }
        return getSetting(id);
    }

    @Override
    String diagLines() {
        Stato s = last;
        return "radio: SWI68/SWI133 · servizio " + serviceVersion() + " (" + (svcApk.isEmpty() ? "?" : svcApk) + ") · app "
                + appVersion() + " · tabella " + tableName + " · profilo " + (old ? "vecchio" : "normale") + '\n'
                + "radio: collegamento " + link.state() + (link.fragile() ? " (fragile)" : "") + " · stato " + whyLog(s)
                + (s.why == OLD_WAIT ? " (" + s.waitS + " s)" : "") + " · ultima lettura " + lastRead
                + " · preferiti " + s.favorites.size() + " · elenco FM " + s.fm.size() + " · DAB " + s.dab.size()
                + " · ascolto " + (listening ? "sì" : "no") + " · ultimo comando " + lastCommand + '\n';
    }
}
