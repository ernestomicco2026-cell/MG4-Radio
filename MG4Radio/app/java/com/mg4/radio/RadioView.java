// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright © 2026 ernestomicco2026-cell e gli autori dei contributi
package com.mg4.radio;

import android.content.Context;
import android.content.Intent;
import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.RectF;
import android.os.SystemClock;
import android.view.MotionEvent;
import android.view.View;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/**
 * Schermata di MG4 Radio (1920×720), bozza B2 scelta da Ernesto: a sinistra la stazione in onda (FM/DAB grandi in alto,
 * logo nel riquadro come il riquadro radio del launcher, comandi tondi in basso), a destra l'elenco sempre visibile con i
 * filtri Preferiti / FM / DAB, l'ingranaggio e la X. Disegnata a mano su Canvas come il launcher; i tocchi passano da
 * "zone" registrate durante il disegno. Le letture dell'auto non passano mai dal thread principale: qui si usano solo i
 * valori già letti ({@link Radio#state}, {@link Radio#cachedSetting}, {@link Radio#moving}).
 */
final class RadioView extends View {
    interface Host {
        void openOriginal();

        void close(String how);
    }

    static final int W = 1920, H = 720;
    static final int F_FAV = 0, F_FM = 1, F_DAB = 2;

    // 0.1.5: misure dei tasti X e ingranaggio (regola comune delle app MG4 del 19/12), controllate da verifica.tasti
    static final int SCREEN_W = 1920, BTN = 72, BTN_R = 22, BTN_TOP = 40, BTN_RIGHT = 40, BTN_GAP = 16, BTN_PAD = 8,
            X_W = 54, X_H = 40, GEAR_ICON = 40, X_L = SCREEN_W - BTN_RIGHT - BTN, GEAR_L = X_L - BTN_GAP - BTN,
            SMALL_X = 64, SMALL_X_ICON = 30;

    /** 0.1.5: verifica.tasti. Ritorna null se X e ingranaggio rispettano la regola, altrimenti il motivo. */
    static String tastiSbagliati() {
        if (BTN != 72 || BTN_R != 22) return "riquadro " + BTN + " angoli " + BTN_R + " (regola: 72, 22)";
        if (X_L != 1808 || BTN_TOP != 40) return "X a " + X_L + "," + BTN_TOP + " (regola: 1808,40)";
        if (GEAR_L != 1720) return "ingranaggio a " + GEAR_L + " (regola: 1720, 16 di spazio dalla X)";
        if (X_W != 54 || X_H != 40 || GEAR_ICON != 40) return "disegni " + X_W + "x" + X_H + " e " + GEAR_ICON + " (regola: 54x40 e 40x40)";
        if (SMALL_X != 64 || SMALL_X_ICON != 30) return "X piccola " + SMALL_X + "/" + SMALL_X_ICON + " (regola: cerchio 64, X 30)";
        if (GEAR_L + BTN + BTN_GAP != X_L) return "spazio tra ingranaggio e X diverso da 16";
        return null;
    }

    private static final int Z_BAND = 1, Z_PREV = 2, Z_PLAY = 3, Z_NEXT = 4, Z_STAR = 5, Z_FILTER = 6, Z_GEAR = 7, Z_CLOSE = 8,
            Z_ROW = 9, Z_ROW_STAR = 10, Z_REFRESH = 11, Z_RETRY = 12, Z_ORIGINAL = 13, Z_LIST = 14, Z_STRIP = 15,
            Z_SEC = 20, Z_SET_CLOSE = 21, Z_SETTING = 22, Z_REPLACE = 23, Z_VERIFY = 24, Z_LOGOS = 25, Z_THEME = 26,
            Z_LANG = 27, Z_UPDATE = 28, Z_LOG = 29, Z_CHECKS = 30, Z_UNINSTALL = 31,
            Z_LICENSE = 32, Z_LIC_CLOSE = 33, Z_LIC_FULL = 34, Z_LIC_TEXT = 35,
            Z_DLG_OK = 40, Z_DLG_CANCEL = 41, Z_BLOCK = 42,
            Z_NEWS_OK = 43, Z_NEWS_LIST = 44, Z_OFF_DAYS = 45, Z_OFF_GO = 46, Z_OFF_END = 47, Z_OFF_STORE = 48, Z_FIX_INSTALL = 49, Z_FIX_RESTORE = 50;

    private static final class Zone {
        final RectF r;
        final int id, arg;

        Zone(float l, float t, float rt, float b, int id, int arg) {
            r = new RectF(l, t, rt, b);
            this.id = id;
            this.arg = arg;
        }
    }

    private final Context ctx;
    private final Host host;
    private Ui ui;
    private Radio.Stato st = new Radio.Stato();
    private final List<Zone> zones = new ArrayList<>();
    private float scale = 1, offX, offY;

    // elenco a destra: filtro, scorrimento (px) e righe mostrate
    private int filter;
    private float scroll;
    private final List<Stazione> rows = new ArrayList<>();
    // impostazioni
    private boolean settingsOpen;
    private int setSec;
    // dialogo e messaggio in basso
    private String dlgTitle, dlgText;
    private Runnable dlgOk;
    private String banner;
    private long bannerUntil;
    // tocchi
    private Zone down;
    private float downX, downY, downScroll, downStrip;
    private boolean dragging;
    // aggiornamenti
    private String updText;
    private Updater.Release updRelease;
    private boolean checksBusy;

    RadioView(Context c, Host host) {
        super(c);
        ctx = c;
        this.host = host;
        Ui.res = c.getApplicationContext();
        ui = new Ui(Tema.isDay(c));
        filter = Math.max(F_FAV, Math.min(F_DAB, Store.listFilter(c)));
        Updater.get(c).setListener((text, r, busy) -> {
            updText = text;
            if (r != null) updRelease = r;
            invalidate();
        });
    }

    // ---- stato ---------------------------------------------------------------------------------------------------

    void setDay(boolean day) {
        if (ui.day != day) {
            ui = new Ui(day);
            invalidate();
        }
    }

    void onState(Radio.Stato s) {
        st = s;
        if (s.why == Radio.OK) Ascolti.seen(ctx, s.current, s.playing);   // 0.1.3: per le più ascoltate
        if (settingsOpen && Radio.get(ctx).moving) {   // in marcia niente schermate complicate
            settingsOpen = false;
            showBanner(L.s(R.string.b_moving_settings));
        }
        invalidate();
    }

    /** Indietro: chiude il dialogo, poi le impostazioni. True se ha chiuso qualcosa. */
    boolean closeOverlay() {
        if (newsItems != null && dlgTitle == null) {   // 0.1.7: Indietro come OK
            newsItems = null;
            Store.event(ctx, "novità: chiusa con Indietro");
            invalidate();
            return true;
        }
        if (dlgTitle != null) {
            dlgTitle = null;
            dlgOk = null;
            invalidate();
            return true;
        }
        if (licPage > 0) {   // 0.1.5: come la X piccola della licenza
            licPage = licPage == 2 ? 1 : 0;
            invalidate();
            return true;
        }
        if (settingsOpen) {
            settingsOpen = false;
            invalidate();
            return true;
        }
        return false;
    }

    /**
     * Versione nuova trovata con la connessione dati dell'auto: si chiede prima, col peso e ricordando che l'auto ha pochi
     * MB. In Wi-Fi l'aggiornamento si installa da solo a schermata chiusa ({@link Updater}).
     */
    void offerUpdate() {
        Updater u = Updater.get(ctx);
        Updater.Release r = u.offer;
        if (r == null || !r.newer || r.apk.isEmpty() || u.busy()) return;
        if (Officina.active(ctx)) return;   // 0.1.7: in officina niente avvisi
        updRelease = r;
        invalidate();
        if (r.version.equals(Store.updateOffered(ctx)) || dlgTitle != null || newsItems != null) return;
        Store.setUpdateOffered(ctx, r.version);
        Store.event(ctx, "aggiornamenti: proposta la " + r.version + " con la connessione dati (" + Rete.mb(r.size) + " MB)");
        confirm(L.f(R.string.u_q_title, r.version), L.f(R.string.u_q_data, Rete.mb(r.size)), () -> {
            if (Radio.get(ctx).moving) showBanner(L.s(R.string.b_moving));
            else u.install(r);
        });
    }

    /** Loghi da scaricare con la connessione dati: si chiede prima, col peso. */
    void askLogos(String cc, long bytes, Runnable ok) {
        if (dlgTitle != null) return;   // si richiede al prossimo controllo
        confirm(L.f(R.string.lg_q_title, cc), L.f(R.string.lg_q_data, Rete.mb(bytes)), () -> {
            Store.event(ctx, "loghi " + cc + ": download con la connessione dati confermato");
            ok.run();
        });
    }

    // ---- misure ------------------------------------------------------------------------------------------------------

    @Override
    protected void onLayout(boolean changed, int l, int t, int r, int b) {
        super.onLayout(changed, l, t, r, b);
        int w = r - l, h = b - t;
        scale = Math.min(w / (float) W, h / (float) H);
        offX = (w - W * scale) / 2;
        offY = (h - H * scale) / 2;
    }

    // ---- disegno -----------------------------------------------------------------------------------------------------

    @Override
    protected void onDraw(Canvas canvas) {
        canvas.drawColor(ui.bg);
        canvas.save();
        canvas.translate(offX, offY);
        canvas.scale(scale, scale);
        ui.c = canvas;
        zones.clear();
        if (settingsOpen) settings();
        else {
            left();
            right();
        }
        overlays();
        canvas.restore();
    }

    private Radio radio() {
        return Radio.get(ctx);
    }

    private boolean ready() {
        return st.why == Radio.OK;
    }

    /** Banda mostrata nel selettore: quella in onda, altrimenti quella del filtro. */
    private int band() {
        if (st.current != null) return st.current.band;
        return filter == F_DAB ? Stazione.DAB : Stazione.FM;
    }

    // ---- sinistra: stazione in onda ---------------------------------------------------------------------------------

    private void left() {
        ui.panel(24, 24, 1220, 696);
        if (!ready()) {
            notReady();
            return;
        }
        // 0.1.3, grafica A: FM / DAB in alto, poi il "palco" (logo, nome, etichette, testo, comandi) e in basso la
        // striscia dei preferiti (o delle più ascoltate).
        int band = band();
        float pad = 6, bw = 130, bh = 60;
        ui.rect(56, 52, 56 + pad * 2 + bw * 2, 52 + bh + pad * 2, 20, ui.chip);
        String[] names = {"FM", "DAB"};
        int[] bands = {Stazione.FM, Stazione.DAB};
        for (int i = 0; i < 2; i++) {
            float bx = 56 + pad + i * bw;
            boolean on = bands[i] == band;
            if (on) ui.rect(bx, 52 + pad, bx + bw, 52 + pad + bh, 16, ui.text);
            ui.textC(names[i], bx + bw / 2, 52 + pad + bh / 2 + 10, 26, on ? ui.panel : ui.sub, Ui.MED);
            zones.add(new Zone(bx, 46, bx + bw, 52 + bh + pad * 2 + 6, Z_BAND, bands[i]));
        }
        Stazione cur = st.current;
        Radio r = radio();
        if (cur != null && r.signalSupported()) ui.signal(940, 112, cur.signal, ui.text, ui.track);

        float x = 292, maxW = 1188 - 200 - 24 - x;
        if (cur == null) {
            ui.rect(56, 150, 256, 350, 40, ui.chip);
            ui.icon("radio", 156, 250, 90, ui.sub);
            ui.textFit(L.s(R.string.r_none_title), x, 206, 44, maxW, ui.text, Ui.MED);
            ui.wrap(L.s(R.string.r_none_text), x, 262, 24, maxW, 34, ui.sub, Ui.REG);
        } else {
            logoTile(cur, 56, 150, 200, true);
            ui.textFit(cur.label(), x, 206, 64, maxW, ui.text, Ui.BOLD);
            chips(cur, x, 234, 1188 - x);
            if (!cur.text.isEmpty()) {
                ui.c.save();
                ui.c.clipRect(x, 286, 1190, 370);
                ui.wrap(cur.text, x, 316, 24, 1188 - x, 34, ui.text, Ui.MED);
                ui.c.restore();
            }
            corner(cur, r);
        }

        // comandi tondi in fila: preferito, precedente, play/pausa, successiva, aggiorna elenco
        float cy = 428, small = 48, big = 66;
        float sx = x + small, px = sx + 120, cx = px + 132, nx = cx + 132, ax = nx + 132;
        if (cur != null) {
            boolean fav = r.isFavorite(cur);
            ui.circle(sx, cy, small, ui.chip);
            ui.icon(fav ? "starf" : "star", sx, cy, 32, fav ? ui.warm : ui.text);
            zones.add(new Zone(sx - small, cy - small, sx + small, cy + small, Z_STAR, 0));
        }
        ui.circle(px, cy, small, ui.chip);
        ui.icon("prev", px, cy, 28, ui.text);
        zones.add(new Zone(px - small, cy - small, px + small, cy + small, Z_PREV, 0));
        ui.circle(cx, cy, big, ui.text);
        ui.icon(st.playing ? "pause" : "play", cx, cy, 40, ui.panel);
        zones.add(new Zone(cx - big, cy - big, cx + big, cy + big, Z_PLAY, 0));
        ui.circle(nx, cy, small, ui.chip);
        ui.icon("next", nx, cy, 28, ui.text);
        zones.add(new Zone(nx - small, cy - small, nx + small, cy + small, Z_NEXT, 0));
        ui.circle(ax, cy, small, ui.chip);
        ui.icon("refresh", ax, cy, 30, st.scanning ? ui.sub : ui.text);
        if (!st.scanning) zones.add(new Zone(ax - small, cy - small, ax + small, cy + small, Z_REFRESH, 1));

        ui.line(56, 511, 1188, ui.track);
        if (notSource()) notSourceBox();
        else strip(cur);
    }

    /** Etichette sotto il nome: banda e canale/frequenza, multiplex DAB, genere (se la stazione lo manda), pausa. */
    private void chips(Stazione cur, float x, float y, float maxW) {
        List<String> l = new ArrayList<>();
        if (cur.dab()) {
            String ch = cur.channelName();
            l.add("DAB+" + (ch.isEmpty() ? "" : " " + ch));
            if (!cur.ensemble.isEmpty()) l.add(cur.ensemble);
        } else {
            l.add("FM " + cur.freq() + " MHz");
        }
        int g = cur.genre();
        if (g != Stazione.G_NONE) l.add(genreName(g));
        if (!st.playing) l.add(L.s(R.string.r_paused));
        float end = x + maxW;
        for (int i = 0; i < l.size(); i++) {
            String t = l.get(i);
            float w = ui.width(t, 20, Ui.MED) + 32;
            if (x + w > end) break;
            boolean soft = i > 0 && (i == l.size() - 1 && !st.playing || g != Stazione.G_NONE && t.equals(genreName(g)));
            ui.rect(x, y, x + w, y + 40, 12, ui.chip);
            ui.text(t, x + 16, y + 27, 20, soft ? ui.sub : ui.text, Ui.MED);
            x += w + 10;
        }
    }

    private static String genreName(int g) {
        int[] ids = {R.string.gen_0, R.string.gen_1, R.string.gen_2, R.string.gen_3, R.string.gen_4, R.string.gen_5,
                R.string.gen_6, R.string.gen_7, R.string.gen_8};
        return g >= 0 && g < ids.length ? L.s(ids[g]) : "";
    }

    /**
     * Riquadro in alto a destra: l'immagine DAB se c'è; altrimenti un'icona del genere della stazione (notizie, sport,
     * musica...) con il nome del genere; se la stazione non manda il genere, l'icona radio con frequenza o canale.
     */
    private void corner(Stazione cur, Radio r) {
        float l = 1000, t = 52, n = 188;
        if (r.coverSupported() && cur.dab() && st.cover != null) {
            ui.bitmapRound(st.cover, l, t, n, n, 22);
            return;
        }
        int g = cur.genre();
        ui.rect(l, t, l + n, t + n, 22, ui.chip);
        ui.icon(Stazione.genreIcon(g), l + n / 2, t + 78, 76, g == Stazione.G_NONE ? ui.sub : ui.text);
        String lab = g != Stazione.G_NONE ? genreName(g) : cur.dab() ? ("DAB+ " + cur.channelName()).trim() : cur.freq() + " MHz";
        ui.c.save();
        ui.c.clipRect(l + 8, t, l + n - 8, t + n);
        ui.textC(lab, l + n / 2, t + 158, 20, ui.sub, Ui.MED);
        ui.c.restore();
    }

    // ---- 0.1.3: striscia in basso ----------------------------------------------------------------------------------

    private static final float SL = 40, SR = 1204, STEP = 143;
    private final List<Stazione> strip = new ArrayList<>();
    private float stripScroll;
    private boolean stripRecent;

    private void strip(Stazione cur) {
        strip.clear();
        stripRecent = st.favorites.isEmpty();
        strip.addAll(stripRecent ? Ascolti.top(ctx, 12) : st.favorites);
        String head = stripRecent ? L.s(R.string.st_recent) : L.s(R.string.l_fav);
        ui.text(head.toUpperCase(L.locale()), 56, 541, 18, ui.sub, Ui.MED);
        if (strip.isEmpty()) {
            ui.text(L.s(R.string.st_empty), 56, 612, 22, ui.sub, Ui.REG);
            return;
        }
        float max = Math.max(0, strip.size() * STEP - (SR - SL - 16));
        stripScroll = Math.max(0, Math.min(max, stripScroll));
        if (max > 0) ui.textR(L.s(R.string.st_more) + " ›", 1188, 541, 18, ui.sub, Ui.REG);
        zones.add(new Zone(SL, 548, SR, 690, Z_STRIP, -1));
        ui.c.save();
        ui.c.clipRect(SL, 544, SR, 690);
        for (int i = 0; i < strip.size(); i++) {
            float bx = 56 + i * STEP - stripScroll;
            if (bx + STEP < SL || bx > SR) continue;
            Stazione s = strip.get(i);
            float tx = bx + 16, n = 90;
            boolean on = cur != null && s.same(cur);
            if (on) {
                ui.rect(tx - 5, 552 - 5, tx + n + 5, 552 + n + 5, n * .2f + 5, ui.text);
                ui.rect(tx - 2, 552 - 2, tx + n + 2, 552 + n + 2, n * .2f + 2, ui.panel);
            }
            logoTile(s, tx, 552, n, false);
            ui.textC(cut(s.label(), 17, STEP - 14), bx + 16 + n / 2, 670, 17, ui.text, Ui.MED);
            zones.add(new Zone(Math.max(SL, bx), 548, Math.min(SR, bx + STEP), 690, Z_STRIP, i));
        }
        ui.c.restore();
    }

    /** Testo accorciato con "…" finché non entra nella larghezza. */
    private String cut(String t, float size, float maxW) {
        if (ui.width(t, size, Ui.MED) <= maxW) return t;
        String s = t;
        while (s.length() > 1 && ui.width(s + "…", size, Ui.MED) > maxW) s = s.substring(0, s.length() - 1);
        return s.trim() + "…";
    }

    // ---- 0.1.3: radio che rifiuta i comandi (Result::NOT_INITIALIZED) ----------------------------------------------

    private static final long NS_SHOW_MS = 45_000, NS_PAUSE_MS = 4_000;
    private long nsAt;
    private boolean nsLogged;

    private boolean notSource() {
        return nsAt != 0 && SystemClock.uptimeMillis() - nsAt < NS_SHOW_MS;
    }

    /** Pausa sui comandi subito dopo un rifiuto, per non accumulare tocchi a vuoto. */
    private boolean pausedByRefusal() {
        if (nsAt != 0 && SystemClock.uptimeMillis() - nsAt < NS_PAUSE_MS) {
            showBanner(L.s(R.string.b_wait_radio));
            return true;
        }
        return false;
    }

    static boolean refusedNotSource(String err) {
        return err != null && err.contains("NOT_INITIALIZED");
    }

    private void notSourceBox() {
        ui.rect(56, 532, 1188, 680, 20, ui.chip);
        ui.icon("info", 108, 584, 40, ui.text);
        ui.textFit(L.s(R.string.ns_title), 152, 596, 28, 640, ui.text, Ui.MED);
        ui.wrap(L.s(R.string.ns_text), 152, 636, 20, 640, 28, ui.sub, Ui.REG);
        boolean has = Guardiano.hasOriginal(ctx);
        ui.button(L.s(R.string.r_original), 832, 566, 320, 80, true, has);
        if (has) zones.add(new Zone(832, 566, 1152, 646, Z_ORIGINAL, 0));
    }

    /** Radio non pronta: perché, Riprova e Radio originale (bozza B2 "non disponibile"). */
    private void notReady() {
        ui.circle(622, 190, 86, ui.chip);
        ui.icon("radiooff", 622, 190, 92, ui.text);
        int why = st.why;
        int title = why == Radio.NO_SERVICE ? R.string.r_off_absent : why == Radio.FRAGILE ? R.string.r_off_fragile : R.string.r_off_title;
        int text = why == Radio.NO_SERVICE ? R.string.r_off_absent_text : why == Radio.FRAGILE ? R.string.r_off_fragile_text
                : why == Radio.OLD_WAIT ? R.string.r_off_wait_text : R.string.r_off_text;
        ui.textC(L.s(title), 622, 340, 40, ui.text, Ui.MED);
        String t = why == Radio.OLD_WAIT ? L.f(text, Math.max(1, st.waitS)) : L.s(text);
        float y = 392;
        for (String line : t.split("\n")) {
            ui.textC(line, 622, y, 24, ui.sub, Ui.REG);
            y += 34;
        }
        ui.button(L.s(R.string.r_retry), 302, 470, 300, 80, true, why != Radio.NO_SERVICE);
        zones.add(new Zone(302, 470, 602, 550, Z_RETRY, 0));
        boolean has = Guardiano.hasOriginal(ctx);
        ui.button(L.s(R.string.r_original), 626, 470, 320, 80, false, has);
        if (has) zones.add(new Zone(626, 470, 946, 550, Z_ORIGINAL, 0));
    }

    /** Logo nel riquadro chiaro come il launcher; senza logo, le iniziali (colori della palette). */
    private void logoTile(Stazione s, float x, float y, float n, boolean big) {
        ui.rect(x, y, x + n, y + n, n * .2f, ui.chip);
        Bitmap b = Loghi.get(ctx).logo(s);
        if (b == null && big && st.current != null && s.same(st.current)) b = st.dabLogo;
        float p = n * .14f;
        if (b != null) {
            ui.bitmapRound(b, x + p, y + p, n - 2 * p, n - 2 * p, (n - 2 * p) * .2f);
            return;
        }
        String in = initials(s);
        if (in.isEmpty()) ui.icon("radio", x + n / 2, y + n / 2, n * .44f, ui.sub);
        else ui.textC(in, x + n / 2, y + n / 2 + n * .13f, n * .36f, ui.sub, Ui.MED);
    }

    private static String initials(Stazione s) {
        String n = s.name.trim();
        if (n.isEmpty()) return "";
        StringBuilder sb = new StringBuilder();
        for (String w : n.split("\\s+")) {
            if (w.isEmpty()) continue;
            int cp = w.codePointAt(0);
            if (Character.isLetterOrDigit(cp)) sb.appendCodePoint(Character.toUpperCase(cp));
            if (sb.length() >= 2) break;
        }
        return sb.toString();
    }

    // ---- destra: elenco ----------------------------------------------------------------------------------------------

    private static final float LL = 1260, LR = 1880, LT = 176, LB = 682, ROW = 84;

    private void right() {
        ui.panel(1244, 24, 1896, 696);
        int[] names = {R.string.f_fav, R.string.f_fm, R.string.f_dab};
        float x = 1272;
        for (int i = 0; i < 3; i++) {
            String lab = L.s(names[i]);
            float w = ui.width(lab, 24, Ui.MED) + 44;
            boolean on = i == filter;
            ui.rect(x, 46, x + w, 100, 14, on ? ui.text : ui.chip);
            ui.text(lab, x + 22, 82, 24, on ? ui.panel : ui.text, Ui.MED);
            zones.add(new Zone(x, 40, x + w, 106, Z_FILTER, i));
            x += w + 10;
        }
        // 0.1.5: ingranaggio e X come tutte le app MG4 (regola del 19/12): TASTO GRANDE, riquadro 72 angoli 22 fondo chip,
        // X 54x40 e ingranaggio 40x40 colore sub, X a 40 dall'alto e da destra, 16 di spazio tra i due
        ui.rect(GEAR_L, BTN_TOP, GEAR_L + BTN, BTN_TOP + BTN, BTN_R, ui.chip);
        ui.iconBox("gear", GEAR_L + (BTN - GEAR_ICON) / 2f, BTN_TOP + (BTN - GEAR_ICON) / 2f, GEAR_ICON, GEAR_ICON, ui.sub);
        zones.add(new Zone(GEAR_L - BTN_PAD, BTN_TOP - BTN_PAD, GEAR_L + BTN + BTN_GAP / 2f, BTN_TOP + BTN + BTN_PAD, Z_GEAR, 0));
        ui.rect(X_L, BTN_TOP, X_L + BTN, BTN_TOP + BTN, BTN_R, ui.chip);
        ui.iconBox("x", X_L + (BTN - X_W) / 2f, BTN_TOP + (BTN - X_H) / 2f, X_W, X_H, ui.sub);
        zones.add(new Zone(X_L - BTN_GAP / 2f, BTN_TOP - BTN_PAD, X_L + BTN + BTN_PAD, BTN_TOP + BTN + BTN_PAD, Z_CLOSE, 0));

        rows.clear();
        rows.addAll(filter == F_FAV ? st.favorites : filter == F_FM ? st.fm : st.dab);
        boolean ok = ready();
        String head;
        if (!ok) head = L.s(R.string.l_fav_waiting);
        else if (filter == F_FAV) head = L.s(R.string.l_fav).toUpperCase(L.locale()) + " · " + rows.size();
        else head = L.f(filter == F_FM ? R.string.l_fm : R.string.l_dab, rows.size()).toUpperCase(L.locale());
        ui.textFit(head, 1276, 158, 20, 400, ui.sub, Ui.MED);
        if (ok && st.scanning) ui.textR(L.s(R.string.l_searching), 1864, 158, 20, ui.sub, Ui.MED);   // 0.1.3: Aggiorna è fra i comandi
        if (rows.isEmpty()) {
            int msg = !ok ? R.string.l_empty_wait : filter == F_FAV ? R.string.l_empty_fav : R.string.l_empty_list;
            ui.wrap(L.s(msg), 1284, 240, 24, 570, 34, ui.sub, Ui.REG);
            return;
        }
        float max = Math.max(0, rows.size() * ROW - (LB - LT - 10));
        scroll = Math.max(0, Math.min(max, scroll));
        zones.add(new Zone(LL, LT, LR, LB, Z_LIST, -1));
        ui.c.save();
        ui.c.clipRect(LL, LT, LR, LB);
        Radio r = radio();
        for (int i = 0; i < rows.size(); i++) {
            float y = LT + 10 + i * ROW - scroll;
            if (y + ROW < LT || y > LB) continue;
            Stazione s = rows.get(i);
            boolean on = ok && st.current != null && s.same(st.current);
            if (on) ui.rect(1274, y - 8, 1864, y + 70, 16, ui.chip);
            logoTile(s, 1284, y, 56, false);
            ui.textFit(s.label(), 1356, y + 28, 26, 430, ok ? ui.text : ui.sub, Ui.MED);
            ui.textFit(s.detail(), 1356, y + 58, 20, 430, ui.sub, Ui.REG);
            float top = Math.max(LT, y - 8), bot = Math.min(LB, y + 76);
            if (on) ui.icon(st.playing ? "radio" : "pause", 1834, y + 28, 28, ui.text);
            else if (ok) {
                boolean fav = filter == F_FAV || r.isFavorite(s);
                ui.icon(fav ? "starf" : "star", 1834, y + 28, 26, fav ? ui.warm : ui.sub);
                zones.add(new Zone(1796, top, 1872, bot, Z_ROW_STAR, i));
            }
            zones.add(new Zone(1274, top, on || !ok ? 1872 : 1794, bot, Z_ROW, i));
        }
        ui.c.restore();
        if (max > 0) {   // barra di scorrimento sottile
            float h = (LB - LT) * (LB - LT) / (rows.size() * ROW + 10);
            float t = LT + (LB - LT - h) * (scroll / max);
            ui.rect(1884, t, 1888, t + h, 2, ui.track);
        }
    }

    // ---- impostazioni ------------------------------------------------------------------------------------------------
    // Come nelle altre app MG4: menu a sinistra con le sezioni e la versione in fondo; a destra voci raggruppate in
    // riquadri; "Aspetto e lingua" e "Sistema" uguali per tutte; Disinstalla in rosso in fondo a Sistema. Le voci che
    // l'auto non permette non si mostrano.

    private static final int SEC_RADIO = 0, SEC_LOGOS = 1, SEC_OPEN = 2, SEC_LOOK = 3, SEC_SYSTEM = 4;
    private static final String[] SEC_ICONS = {"radio", "grid", "swap", "palette", "gear"};
    private static final int[] SEC_NAMES = {R.string.sec_radio, R.string.sec_logos, R.string.sec_open, R.string.sec_look, R.string.sec_system};
    private static final int[] SEC_SUBS = {R.string.sec_radio_sub, R.string.sec_logos_sub, R.string.sec_open_sub, R.string.sec_look_sub,
            R.string.sec_system_sub};
    private static final float RL = 505, RR = 1856;

    private void settings() {
        ui.panel(20, 20, 1900, 700);
        ui.rect(460, 20, 462, 700, 0, ui.track);
        ui.text(L.s(R.string.set_title), 56, 86, 34, ui.text, Ui.REG);
        for (int i = 0; i < SEC_NAMES.length; i++) {
            float top = 116 + i * 96;
            boolean on = i == setSec;
            if (on) {
                ui.rect(44, top, 436, top + 86, 20, ui.chip);
                ui.rect(40, top + 22, 44, top + 64, 2, ui.text);
            }
            ui.rect(64, top + 17, 116, top + 69, 14, on ? ui.text : ui.chip);
            ui.icon(SEC_ICONS[i], 90, top + 43, 30, on ? ui.panel : ui.text);
            ui.textFit(L.s(SEC_NAMES[i]), 134, top + 40, 26, 290, ui.text, Ui.REG);
            ui.textFit(L.s(SEC_SUBS[i]), 134, top + 68, 18, 290, ui.sub, Ui.REG);
            zones.add(new Zone(44, top, 436, top + 86, Z_SEC, i));
        }
        ui.rect(44, 606, 436, 676, 20, ui.chip);
        Updater.Release last = Updater.get(ctx).last();
        boolean newer = updRelease != null && updRelease.newer || last != null && last.newer;
        ui.icon(newer || last == null ? "info" : "check", 74, 641, 28, newer ? ui.warm : last != null ? ui.battery : ui.sub);
        ui.textFit(L.f(R.string.s_version, BuildInfo.version(ctx)), 102, 636, 22, 320, ui.text, Ui.REG);
        ui.textFit(updateState(), 102, 662, 18, 320, ui.sub, Ui.REG);
        zones.add(new Zone(44, 606, 436, 676, Z_SEC, SEC_SYSTEM));

        ui.text(L.s(SEC_NAMES[setSec]), RL, 100, 38, ui.text, Ui.REG);
        ui.circle(1824, 86, SMALL_X / 2f, ui.chip);   // TASTO PICCOLO: cerchio 64, ic_close del launcher 30, colore text
        ui.icon("close", 1824, 86, SMALL_X_ICON, ui.text);
        zones.add(new Zone(1784, 46, 1864, 126, Z_SET_CLOSE, 0));
        switch (setSec) {
            case SEC_RADIO: secRadio(); break;
            case SEC_LOGOS: secLogos(); break;
            case SEC_OPEN: secOpen(); break;
            case SEC_LOOK: secLook(); break;
            default: secSystem(); break;
        }
    }

    private String updateState() {
        Updater u = Updater.get(ctx);
        if (u.busy() && updText != null) return updText;
        if (updRelease != null && updRelease.newer) return L.f(R.string.u_available, updRelease.version);
        Updater.Release r = u.last();
        if (r != null) return r.newer ? L.f(R.string.u_available, r.version) : L.s(R.string.s_up_to_date);
        return L.s(R.string.s_never_checked);
    }

    private float group(float y, int title, int rows, float h) {
        ui.text(L.s(title).toUpperCase(L.locale()), RL, y + 22, 19, ui.sub, Ui.MED);
        float top = y + 40;
        ui.rect(RL, top, RR, top + rows * h, 22, ui.chip);
        for (int i = 1; i < rows; i++) ui.rect(RL + 28, top + i * h - 1, RR - 28, top + i * h + 1, 0, ui.bg);
        return top;
    }

    private void line2(float top, float h, String title, String sub, float maxW) {
        boolean two = sub != null && !sub.isEmpty();
        ui.textFit(title, RL + 28, top + (two ? h / 2 - 4 : h / 2 + 9), 26, maxW, ui.text, Ui.REG);
        if (two) ui.textFit(sub, RL + 28, top + h / 2 + 26, 20, maxW, ui.sub, Ui.REG);
    }

    private void toggleRow(float top, float h, String title, String sub, boolean on, int zone, int arg, boolean enabled) {
        line2(top, h, title, sub, 1150);
        ui.toggle(RR - 28 - 88, top + h / 2 - 24, on, enabled);
        if (enabled) zones.add(new Zone(RR - 260, top, RR, top + h, zone, arg));
    }

    private void rowButton(float top, float h, String label, int zone, int arg, boolean enabled, boolean danger) {
        float w = Math.max(170, ui.width(label, 24, Ui.REG) + 56);
        ui.choice(label, RR - 28 - w, top + (h - 60) / 2, w, 60, false, enabled, danger);
        if (enabled) zones.add(new Zone(RR - 28 - w, top, RR, top + h, zone, arg));
    }

    private static final int[] SET_NAMES = {R.string.s_af, R.string.s_ta, R.string.s_reg, R.string.s_eon, R.string.s_link};
    private static final int[] SET_SUBS = {R.string.s_af_sub, R.string.s_ta_sub, R.string.s_reg_sub, R.string.s_eon_sub, R.string.s_link_sub};

    private void secRadio() {
        Radio r = radio();
        float top = group(122, R.string.g_lists, 1, 96);
        line2(top, 96, L.f(R.string.s_lists, st.favorites.size(), st.fm.size(), st.dab.size()),
                L.s(Condivisa.usable(ctx) ? R.string.s_lists_shared : R.string.s_lists_local), 1300);
        List<Integer> ids = new ArrayList<>();
        for (int id : Impostazioni.ALL) if (r.settingSupported(id)) ids.add(id);
        if (ids.isEmpty()) return;   // SWI69/SWI132: le impostazioni RDS le cambia solo l'app originale (nascoste)
        float h = 72, t2 = group(top + 96 + 14, R.string.g_rds, ids.size(), h);
        for (int i = 0; i < ids.size(); i++) {
            int id = ids.get(i);
            Boolean v = r.cachedSetting(id);
            toggleRow(t2 + i * h, h, L.s(SET_NAMES[id]), v == null ? L.s(R.string.s_not_read) : L.s(SET_SUBS[id]),
                    Boolean.TRUE.equals(v), Z_SETTING, id, v != null && ready());
        }
    }

    private void secLogos() {
        Loghi lg = Loghi.get(ctx);
        float top = group(122, R.string.g_logos, 2, 96);
        StringBuilder have = new StringBuilder();
        for (String cc : lg.installed().keySet()) have.append(have.length() == 0 ? "" : ", ").append(cc);
        line2(top, 96, L.f(R.string.s_logos_country, lg.autoCountry()),
                have.length() == 0 ? L.s(R.string.s_logos_none) : L.f(R.string.s_logos_have, have.toString()), 1000);
        rowButton(top, 96, L.s(lg.busy() ? R.string.s_logos_busy : R.string.s_logos_check), Z_LOGOS, 0, !lg.busy(), false);
        line2(top + 96, 96, L.s(R.string.s_logos_shared), L.s(Condivisa.usable(ctx) ? R.string.s_logos_shared_sub
                : R.string.s_logos_local_sub), 1300);
    }

    private void secOpen() {
        boolean has = Guardiano.hasOriginal(ctx), known = radio().tableKnown();
        boolean active = Guardiano.active(ctx);
        float h = 84;   // 0.1.9: righe da 84 per far stare «Correggi la radio originale»
        float top = group(122, R.string.g_open, 3, h);
        String sub = !known ? L.s(R.string.s_replace_unknown) : Officina.active(ctx) ? L.f(R.string.of_replace, Officina.date(Officina.until(ctx)))
                : active ? L.s(R.string.s_replace_ok) : L.s(R.string.s_replace_wait);
        toggleRow(top, h, L.s(R.string.s_replace), sub, Store.replace(ctx), Z_REPLACE, 0, has && known);
        // esito tradotto (la riga completa, in italiano, è nel log)
        String vr = Store.verifyResult(ctx);
        String vs = Verifica.running() ? L.s(R.string.s_verify_running) : Guardiano.verified(ctx) ? L.s(R.string.s_verify_ok)
                : vr == null || vr.isEmpty() ? L.s(R.string.s_verify_never)
                : vr.startsWith("non riuscita") ? L.f(R.string.s_verify_fail, Store.verifyTries(ctx, radio().verifyKey()))
                : L.s(R.string.s_verify_later);
        line2(top + h, h, L.s(R.string.s_verify), vs, 1000);
        rowButton(top + h, h, L.s(R.string.s_verify_btn), Z_VERIFY, 0, has && known && !Verifica.running(), false);
        String av = radio().appVersion();
        line2(top + 2 * h, h, L.s(R.string.s_orig_app), has && !"assente".equals(av) ? av : L.s(R.string.s_absent), 1000);
        rowButton(top + 2 * h, h, L.s(R.string.s_open), Z_ORIGINAL, 0, has, false);
        fixBox(top + 3 * h + 14);
    }

    // ---- 0.1.9: «Correggi la radio originale» (Radio Fix installata solo a mano) ---------------------------------

    /** Stato della Radio Fix (test: si può forzare per le schermate). */
    RadioFix.Info fixInfo;

    private void fixBox(float y) {
        RadioFix.Info in = fixInfo != null ? fixInfo : RadioFix.info();
        float h = 96, top = group(y, R.string.rf_group, 2, h);
        String busy = RadioFix.busy();
        String status;
        if (in == null) status = L.s(R.string.rf_reading);
        else if (!in.presente) status = L.s(R.string.rf_no_service);
        else {
            String patch = in.disp == null ? L.f(R.string.rf_none, in.servizio)
                    : L.f(R.string.rf_avail, in.disp.fix, L.s(in.disp.provata() ? R.string.rf_tested : R.string.rf_untested));
            String inst = in.installato ? (in.inst != null ? L.f(R.string.rf_inst_yes, in.inst.fix) : L.s(R.string.rf_inst_old)) : L.s(R.string.rf_inst_no);
            status = in.disp == null ? patch + (in.installato ? " · " + inst : "") : L.f(R.string.rf_status, in.servizio, patch, inst);
            if (in.azione == RadioFixRegole.Azione.TOLTA_PER_SICUREZZA) status = L.f(R.string.rf_removed_safety, in.disp.fix);
        }
        if (busy != null) status = busy;
        boolean parked = parkedForFix();
        boolean canAct = busy == null && in != null && in.presente;
        // tasti a destra: Installa / Aggiorna (se c'è una patch da mettere) e Torna all'originale (se installata)
        float right = RR - 28;
        String back = L.s(R.string.rf_restore);
        float bw = Math.max(170, ui.width(back, 24, Ui.REG) + 56);
        boolean installed = in != null && in.installato;
        if (installed) {
            ui.choice(back, right - bw, top + (h - 60) / 2, bw, 60, false, canAct, false);
            if (canAct) zones.add(new Zone(right - bw, top, right, top + h, Z_FIX_RESTORE, 0));
            right -= bw + 12;
        }
        boolean offer = in != null && (in.azione == RadioFixRegole.Azione.INSTALLA || in.azione == RadioFixRegole.Azione.AGGIORNA);
        if (offer) {
            String go = !parked ? L.s(R.string.rf_only_parked) : L.s(in.azione == RadioFixRegole.Azione.AGGIORNA ? R.string.rf_update : R.string.rf_install);
            float gw = Math.max(170, ui.width(go, 24, Ui.REG) + 56);
            boolean en = canAct && parked;
            ui.choice(go, right - gw, top + (h - 60) / 2, gw, 60, false, en, false);
            if (en) zones.add(new Zone(right - gw, top, right, top + h, Z_FIX_INSTALL, 0));
            right -= gw + 12;
        }
        line2(top, h, L.s(R.string.rf_title), status, right - RL - 56);
        // seconda riga: spiegazione; con una patch non provata il triangolo giallo come le app ALPHA dello Store
        boolean untested = in != null && in.disp != null && !in.disp.provata() && offer;
        String nota = RadioFix.officinaNota(ctx);
        String expl = nota != null ? L.f(R.string.rf_after_workshop, nota) : untested ? L.s(R.string.rf_untested_short)
                : RadioFix.lastOutcome().isEmpty() ? L.s(R.string.rf_explain) : RadioFix.lastOutcome();
        float tx = RL + 28;
        if (untested) {
            warnTriangle(tx + 18, top + h + h / 2, 18);
            tx += 52;
        }
        ui.textFit(expl, tx, top + h + h / 2 + 8, 22, RR - 28 - tx, untested ? ui.text : ui.sub, Ui.REG);
    }

    /** Triangolo giallo (palette MG4, BETA F5B335) con il punto esclamativo, come l'avviso delle app ALPHA dello Store. */
    private void warnTriangle(float cx, float cy, float r) {
        android.graphics.Path p = new android.graphics.Path();
        p.moveTo(cx, cy - r);
        p.lineTo(cx + r * 1.1f, cy + r * 0.85f);
        p.lineTo(cx - r * 1.1f, cy + r * 0.85f);
        p.close();
        android.graphics.Paint pa = new android.graphics.Paint(android.graphics.Paint.ANTI_ALIAS_FLAG);
        pa.setColor(ui.beta);
        ui.c.drawPath(p, pa);
        ui.rect(cx - 2, cy - r * 0.35f, cx + 2, cy + r * 0.35f, 2, 0xFF111318);
        ui.rect(cx - 2, cy + r * 0.5f, cx + 2, cy + r * 0.62f, 2, 0xFF111318);
    }

    /** Auto ferma in P (o quadro spento); test: forzabile. */
    Boolean fixParked;

    private boolean parkedForFix() {
        if (fixParked != null) return fixParked;
        try {
            return Veicolo.get(ctx).parked();
        } catch (Throwable e) {
            return false;
        }
    }

    private void fixInstallAsk() {
        RadioFix.Info in = RadioFix.info();
        if (in == null || in.disp == null) return;
        RadioFixRegole.Voce v = in.disp;
        Runnable go = () -> {
            if (Rete.kind(ctx) != Rete.WIFI && !RadioFix.haveFile(ctx, v)) {
                // con i dati dell'auto prima l'ok, col peso
                confirm(L.s(R.string.rf_data_title), L.f(R.string.rf_data_text, Rete.mb(v.size)), () -> RadioFix.install(ctx));
            } else RadioFix.install(ctx);
        };
        String text = L.s(R.string.rf_confirm_text) + (v.provata() ? "" : " " + L.s(R.string.rf_untested_long));
        if (v.provata()) confirm(L.s(R.string.rf_confirm_title), text, go);
        else confirmWarn(L.s(R.string.rf_confirm_title_untested), text, go);
    }

    private void secLook() {
        float top = group(122, R.string.g_theme, 1, 96);
        if (Tema.fromLauncher(ctx)) {   // 0.1.9: Regola Tema dal launcher; la scelta salvata resta
            line2(top, 96, L.s(R.string.s_theme), L.s(R.string.s_theme_launcher), 1000);
        } else {
            line2(top, 96, L.s(R.string.s_theme), L.s(R.string.s_theme_sub), 700);
            int tm = Store.themeMode(ctx);
            int[] names = {R.string.s_auto, R.string.s_light, R.string.s_dark};
            for (int i = 0; i < 3; i++) {
                float x = RR - 28 - (3 - i) * 182 + 12;
                ui.choice(L.s(names[i]), x, top + 18, 170, 60, tm == i, true, false);
                zones.add(new Zone(x, top, x + 170, top + 96, Z_THEME, i));
            }
        }
        float t2 = group(top + 96 + 20, R.string.g_lang, 1, 96);
        String lang = Store.language(ctx);
        line2(t2, 96, L.s(R.string.s_lang), L.AUTO.equals(lang) ? L.s(R.string.s_lang_auto) : L.nameOf(lang), 360);
        int n = L.CODES.length + 1;
        float w = 96, gap = 10, x0 = RR - 28 - n * w - (n - 1) * gap;
        for (int i = 0; i < n; i++) {
            String code = i == 0 ? L.AUTO : L.CODES[i - 1];
            String label = i == 0 ? L.s(R.string.s_auto) : code.toUpperCase(Locale.ROOT);
            float x = x0 + i * (w + gap);
            ui.choice(label, x, t2 + 18, w, 60, code.equals(lang), true, false);
            zones.add(new Zone(x, t2, x + w, t2 + 96, Z_LANG, i));
        }
    }

    private int offDays = 3;   // 0.1.7: scelta dei giorni di officina (1 / 3 / 7)

    private void secSystem() {
        Updater u = Updater.get(ctx);
        float h = 70;   // 0.1.7: righe da 70 per far stare anche la modalità officina (sei righe in tutto)
        float top = group(122, R.string.g_upd_log, 2, h);
        line2(top, h, L.f(R.string.s_version, BuildInfo.version(ctx)), updateState(), 1000);
        boolean newer = updRelease != null && updRelease.newer || u.last() != null && u.last().newer;
        rowButton(top, h, L.s(newer ? R.string.s_install_btn : R.string.s_check_btn), Z_UPDATE, 0, !u.busy(), false);
        line2(top + h, h, L.s(R.string.s_log_row), L.f(R.string.s_model, Model.label(Model.get(ctx)))
                + (Model.software().isEmpty() ? "" : " · " + Model.software()), 1000);
        boolean sent = LogSend.recentlySent();   // 0.1.1: un invio alla volta, poi "Inviato" per 30 s
        rowButton(top + h, h, L.s(sent ? R.string.s_sent : R.string.s_send_short), Z_LOG, 0, !sent, false);
        if (sent) zones.add(new Zone(RR - 260, top + h, RR, top + 2 * h, Z_LOG, 0));   // il tocco arriva, LogSend lo ignora e lo scrive
        float t2 = group(top + 2 * h + 14, R.string.g_checks, 2, h);
        int[] sc = Controlli.score(ctx);
        line2(t2, h, L.s(R.string.s_checks), checksBusy ? L.s(R.string.s_checks_running) : L.f(R.string.s_checks_result, sc[0], sc[1]), 1000);
        rowButton(t2, h, L.s(R.string.s_checks_btn), Z_CHECKS, 0, !checksBusy, false);
        officinaRow(t2 + h, h);
        // 0.1.5: Licenza sopra Disinstalla (regola comune GPL-3.0-or-later)
        float t3 = group(t2 + 2 * h + 14, R.string.g_about, 2, h);
        line2(t3, h, L.s(R.string.s_license), L.s(R.string.s_license_sub), 1000);
        rowButton(t3, h, L.s(R.string.s_open), Z_LICENSE, 0, true, false);
        line2(t3 + h, h, L.s(R.string.s_uninstall), L.s(R.string.s_uninstall_sub), 1000);
        rowButton(t3 + h, h, L.s(R.string.s_uninstall_btn), Z_UNINSTALL, 0, true, true);
    }

    /** 0.1.9: Modalità officina (tutte le app MG4), regola comune: 1 / 3 / 7 giorni e Attiva, oppure Termina. */
    private void officinaRow(float top, float h) {
        long k = Officina.until(ctx);
        boolean write = Officina.canWrite(ctx);
        if (k > 0) {
            line2(top, h, L.s(R.string.of_title), L.f(R.string.of_until, Officina.date(k), Officina.time(k)), 1000);
            if (write) rowButton(top, h, L.s(R.string.of_end), Z_OFF_END, 0, true, false);
            else rowButton(top, h, L.s(R.string.of_store), Z_OFF_STORE, 0, true, false);
            return;
        }
        if (!write) {   // senza permesso: solo lo stato e «Apri MG4 Store», mai un errore in rosso
            line2(top, h, L.s(R.string.of_title), L.s(R.string.of_sub), 1000);
            rowButton(top, h, L.s(R.string.of_store), Z_OFF_STORE, 0, true, false);
            return;
        }
        String go = L.s(R.string.of_go);
        float bw = Math.max(170, ui.width(go, 24, Ui.REG) + 56), cw = 130, gap = 10;
        float bx = RR - 28 - bw, cx0 = bx - 16 - 3 * cw - 2 * gap;
        line2(top, h, L.s(R.string.of_title), L.s(R.string.of_sub), cx0 - RL - 56);
        int[] days = {1, 3, 7};
        int[] names = {R.string.of_d1, R.string.of_d3, R.string.of_d7};
        for (int i = 0; i < 3; i++) {
            float cx = cx0 + i * (cw + gap);
            ui.choice(L.s(names[i]), cx, top + (h - 60) / 2, cw, 60, offDays == days[i], true, false);
            zones.add(new Zone(cx, top, cx + cw, top + h, Z_OFF_DAYS, days[i]));
        }
        rowButton(top, h, go, Z_OFF_GO, 0, true, false);
    }

    /** Apre MG4 Store (officina senza permesso di scrivere, Radio Fix). */
    private void openStore() {
        try {
            android.content.Intent i = ctx.getPackageManager().getLaunchIntentForPackage("com.mg4.store");
            if (i != null) ctx.startActivity(i.addFlags(android.content.Intent.FLAG_ACTIVITY_NEW_TASK));
            Store.event(ctx, "officina.stato = apro MG4 Store" + (i == null ? " (non installato)" : ""));
        } catch (Throwable e) {
            Store.event(ctx, "officina.stato = MG4 Store non apribile " + e.getClass().getSimpleName());
        }
    }

    // ---- 0.1.5: licenza (GNU GPL-3.0 o successive) ----------------------------------------------------------------

    static final String SOURCE_URL = "https://github.com/ernestomicco2026-cell/MG4-Radio";
    static final String LICENSE_ASSET = "LICENSE";
    private int licPage;            // 0 chiusa, 1 informazioni, 2 testo completo
    private float licScroll, licMax, downLic;
    private List<String> licLines;

    /** Testo completo della licenza, copiato dentro l'APK (assets/LICENSE); null se manca. */
    static String licenseText(Context c) {
        try (java.io.InputStream in = c.getAssets().open(LICENSE_ASSET)) {
            java.io.ByteArrayOutputStream o = new java.io.ByteArrayOutputStream();
            byte[] b = new byte[8192];
            int n;
            while ((n = in.read(b)) > 0) o.write(b, 0, n);
            return o.toString("UTF-8");
        } catch (Exception e) {
            return null;
        }
    }

    /** Pannello della licenza: sopra tutto, con la X piccola nell'intestazione a destra del titolo. */
    private void licensePanel() {
        zones.clear();
        ui.rect(0, 0, W, H, 0, ui.overlay);
        zones.add(new Zone(0, 0, W, H, Z_BLOCK, 0));
        ui.panel(24, 24, 1896, 696);
        String title = licPage == 2 ? L.s(R.string.lic_full_title) : L.s(R.string.s_license);
        ui.textFit(title, 72, 100, 38, 1600, ui.text, Ui.REG);
        ui.circle(1824, 86, SMALL_X / 2f, ui.chip);
        ui.icon("close", 1824, 86, SMALL_X_ICON, ui.text);
        zones.add(new Zone(1784, 46, 1864, 126, Z_LIC_CLOSE, 0));
        if (licPage == 1) {
            float x = 72, w = 1000, y = 180;
            y = ui.wrap(L.f(R.string.lic_copy, L.s(R.string.app_name)), x, y, 28, w, 38, ui.text, Ui.MED) + 12;
            y = ui.wrap(L.s(R.string.lic_free), x, y, 24, w, 34, ui.text, Ui.REG) + 8;
            y = ui.wrap(L.s(R.string.lic_warranty), x, y, 24, w, 34, ui.text, Ui.REG) + 8;
            y = ui.wrap(L.f(R.string.lic_source, SOURCE_URL), x, y, 24, w, 34, ui.sub, Ui.REG) + 24;
            float bw = Math.max(360, ui.width(L.s(R.string.lic_full_btn), 24, Ui.MED) + 64);
            ui.button(L.s(R.string.lic_full_btn), x, y, bw, 72, true, true);
            zones.add(new Zone(x, y, x + bw, y + 72, Z_LIC_FULL, 0));
            float x2 = 1140, w2 = 700, y2 = 180;
            ui.text(L.s(R.string.lic_third).toUpperCase(L.locale()), x2, y2, 19, ui.sub, Ui.MED);
            y2 += 24;
            int[] parts = {R.string.lic_third_logos, R.string.lic_third_saic, R.string.lic_third_font, R.string.lic_marks};
            for (int id : parts) y2 = ui.wrap("· " + L.s(id), x2, y2 + 20, 21, w2, 30, ui.text, Ui.REG) + 6;
            return;
        }
        // testo completo, scorrevole col dito
        float x = 72, w = 1776, top = 150, bottom = 680, lh = 28;
        if (licLines == null) {
            licLines = new ArrayList<>();
            String t = licenseText(ctx);
            if (t == null) t = "LICENSE ?";
            for (String par : t.split("\n", -1)) {   // a capo per parole (le righe vuote restano)
                StringBuilder row = new StringBuilder();
                for (String word : par.split(" ", -1)) {
                    String next = row.length() == 0 ? word : row + " " + word;
                    if (row.length() > 0 && ui.width(next, 20, Ui.REG) > w) {
                        licLines.add(row.toString());
                        row.setLength(0);
                        row.append(word);
                    } else {
                        row.setLength(0);
                        row.append(next);
                    }
                }
                licLines.add(row.toString());
            }
        }
        licMax = Math.max(0, licLines.size() * lh - (bottom - top));
        licScroll = Math.max(0, Math.min(licMax, licScroll));
        zones.add(new Zone(24, top, 1896, bottom, Z_LIC_TEXT, 0));
        ui.c.save();
        ui.c.clipRect(x - 8, top, x + w + 8, bottom);
        int first = (int) (licScroll / lh);
        for (int i = first; i < licLines.size(); i++) {
            float y = top + 22 + i * lh - licScroll;
            if (y > bottom + lh) break;
            ui.text(licLines.get(i), x, y, 20, ui.text, Ui.REG);
        }
        ui.c.restore();
        if (licMax > 0) {   // barra di scorrimento sottile
            float bar = (bottom - top) * (bottom - top) / (licLines.size() * lh);
            float by = top + (bottom - top - bar) * (licScroll / licMax);
            ui.rect(1872, by, 1878, by + bar, 3, ui.track);
        }
    }

    // ---- dialoghi e messaggi -----------------------------------------------------------------------------------------

    private void overlays() {
        if (licPage > 0) licensePanel();
        if (newsItems != null && dlgTitle == null) newsPanel();
        if (dlgTitle != null) {
            zones.clear();
            ui.rect(0, 0, W, H, 0, ui.overlay);
            zones.add(new Zone(0, 0, W, H, Z_BLOCK, 0));
            ui.panel(470, 150, 1450, 580);
            float tx = 520;
            if (dlgWarn) {   // 0.1.9: avviso giallo come le app ALPHA dello Store (Radio Fix non provata)
                warnTriangle(540, 206, 22);
                tx = 584;
            }
            float y = ui.wrap(dlgTitle, tx, 220, 34, 1400 - tx, 44, ui.text, Ui.BOLD);
            if (dlgText != null) ui.wrap(dlgText, 520, y + 10, 24, 880, 34, ui.sub, Ui.REG);
            ui.button(L.s(R.string.d_cancel), 560, 476, 380, 72, false, true);
            ui.button(L.s(R.string.d_confirm), 980, 476, 380, 72, true, true);
            zones.add(new Zone(560, 476, 940, 548, Z_DLG_CANCEL, 0));
            zones.add(new Zone(980, 476, 1360, 548, Z_DLG_OK, 0));
        }
        if (banner != null && SystemClock.uptimeMillis() < bannerUntil) {
            float bw = Math.min(1500, ui.width(banner, 26, Ui.MED) + 80);
            ui.rect((W - bw) / 2, 612, (W + bw) / 2, 680, 34, ui.text);
            ui.textC(banner, W / 2f, 655, 26, ui.panel, Ui.MED);
        } else {
            banner = null;
        }
    }

    // ---- 0.1.7: finestra Novità (regola comune del 20/12, come Confirm.notice del launcher SWI68 2.0.x) -------------

    private String newsTitle, newsSub;
    private String[] newsItems;
    private float newsScroll, newsMax, downNews;
    static final float NEWS_W = 1000, NEWS_R = 28, NEWS_PAD_X = 44, NEWS_PAD_T = 36, NEWS_PAD_B = 30, NEWS_MIN_MARGIN = 30;
    static final float NEWS_DOT = 8, NEWS_GAP = 12, NEWS_BTN_H = 60;
    /** Ultima misura della finestra (per le prove sul banco): {sinistra, alto, destra, basso, scorre 0/1}. */
    float[] newsBox;

    /** Si può mostrare adesso? (nessun dialogo, nessuna licenza, impostazioni chiuse.) */
    boolean canShowNews() {
        return dlgTitle == null && licPage == 0 && newsItems == null && !settingsOpen;
    }

    void showNews(String title, String sub, String[] items) {
        newsTitle = title;
        newsSub = sub;
        newsItems = items;
        newsScroll = 0;
        invalidate();
    }

    boolean newsOpen() {
        return newsItems != null;
    }

    private void newsPanel() {
        zones.clear();
        ui.rect(0, 0, W, H, 0, ui.dim);   // fondo scurito: giorno 0x66000000, notte 0xB3000000
        zones.add(new Zone(0, 0, W, H, Z_BLOCK, 0));   // i tocchi dietro non passano
        float inner = NEWS_W - 2 * NEWS_PAD_X, textX = NEWS_DOT + 16, textW = inner - textX;
        float titleLh = 32 * 1.25f, subLh = 18 * 1.3f, itemLh = 20 * 1.17f * 1.1f;
        List<String> tl = ui.lines(newsTitle, 32, inner, Ui.MED);
        List<String> sl = newsSub == null || newsSub.isEmpty() ? new ArrayList<>() : ui.lines(newsSub, 18, inner, Ui.REG);
        List<List<String>> il = new ArrayList<>();
        float listH = 0;
        for (String it : newsItems) {
            List<String> l = ui.lines(it, 20, textW, Ui.REG);
            il.add(l);
            listH += NEWS_GAP + l.size() * itemLh;
        }
        float head = NEWS_PAD_T + tl.size() * titleLh + (sl.isEmpty() ? 0 : 8 + sl.size() * subLh);
        float foot = 26 + NEWS_BTN_H + NEWS_PAD_B;
        float maxList = H - 2 * NEWS_MIN_MARGIN - head - foot - NEWS_GAP;
        float shownList = Math.min(listH, maxList);
        float boxH = head + NEWS_GAP + shownList + foot;
        float l = (W - NEWS_W) / 2, t = (H - boxH) / 2, r = l + NEWS_W, b = t + boxH;
        newsMax = Math.max(0, listH - shownList);
        newsScroll = Math.max(0, Math.min(newsMax, newsScroll));
        newsBox = new float[]{l, t, r, b, newsMax > 0 ? 1 : 0};
        ui.rect(l, t, r, b, NEWS_R, ui.panel);
        float x = l + NEWS_PAD_X, y = t + NEWS_PAD_T;
        for (String row : tl) {
            ui.text(row, x, y + 32 * 0.95f, 32, ui.text, Ui.MED);
            y += titleLh;
        }
        if (!sl.isEmpty()) {
            y += 8;
            for (String row : sl) {
                ui.text(row, x, y + 18 * 0.95f, 18, ui.sub, Ui.REG);
                y += subLh;
            }
        }
        y += NEWS_GAP;
        float listTop = y, listBottom = y + shownList;
        if (newsMax > 0) zones.add(new Zone(l, listTop, r, listBottom, Z_NEWS_LIST, 0));
        ui.c.save();
        ui.c.clipRect(l, listTop, r, listBottom);
        float iy = listTop - newsScroll;
        for (List<String> rows : il) {
            iy += NEWS_GAP;
            ui.circle(x + NEWS_DOT / 2, iy + 10 + NEWS_DOT / 2, NEWS_DOT / 2, ui.text);
            float ry = iy;
            for (String row : rows) {
                ui.text(row, x + textX, ry + 20 * 0.95f, 20, ui.text, Ui.REG);
                ry += itemLh;
            }
            iy = ry;
        }
        ui.c.restore();
        String ok = L.s(R.string.nv_ok);
        float bw = Math.max(160, ui.width(ok, 24, Ui.BOLD) + 72), by = listBottom + 26, bx = r - NEWS_PAD_X - bw;
        ui.button(ok, bx, by, bw, NEWS_BTN_H, true, true);   // un solo pulsante, in basso a destra, stile principale
        zones.add(new Zone(bx, by, bx + bw, by + NEWS_BTN_H, Z_NEWS_OK, 0));
    }

    void showBanner(String text) {
        banner = text;
        bannerUntil = SystemClock.uptimeMillis() + 4500;
        invalidate();
        postDelayed(this::invalidate, 4600);
    }

    private boolean dlgWarn;

    private void confirmWarn(String title, String text, Runnable ok) {
        confirm(title, text, ok);
        dlgWarn = true;
    }

    private void confirm(String title, String text, Runnable ok) {
        dlgWarn = false;
        dlgTitle = title;
        dlgText = text;
        dlgOk = ok;
        invalidate();
    }

    /** Esito di un comando: messaggio solo se non è riuscito. */
    private void result(String err) {
        if (refusedNotSource(err)) {   // 0.1.3: la radio non è la sorgente attiva o il DAB non è pronto
            nsAt = SystemClock.uptimeMillis();
            if (!nsLogged) {
                nsLogged = true;
                Store.event(ctx, "radio.sorgente: comandi rifiutati (NOT_INITIALIZED), mostrato l'avviso con la radio originale");
            }
            postDelayed(this::invalidate, NS_SHOW_MS + 100);
        } else if (err != null) {
            showBanner(L.s(R.string.b_failed));
        } else {
            nsAt = 0;
        }
        invalidate();
    }

    // ---- tocchi ------------------------------------------------------------------------------------------------------

    @Override
    public boolean onTouchEvent(MotionEvent e) {
        float x = (e.getX() - offX) / scale, y = (e.getY() - offY) / scale;
        switch (e.getActionMasked()) {
            case MotionEvent.ACTION_DOWN:
                down = find(x, y);
                downX = x;
                downY = y;
                downScroll = scroll;
                downStrip = stripScroll;
                downLic = licScroll;
                downNews = newsScroll;
                dragging = false;
                return true;
            case MotionEvent.ACTION_MOVE:
                if (down != null && down.id == Z_NEWS_LIST) {   // 0.1.7: elenco lungo della finestra Novità
                    if (!dragging && Math.abs(y - downY) > 18) dragging = true;
                    if (dragging) {
                        newsScroll = downNews - (y - downY);
                        invalidate();
                    }
                } else if (down != null && down.id == Z_LIC_TEXT) {   // 0.1.5: testo della licenza
                    if (!dragging && Math.abs(y - downY) > 18) dragging = true;
                    if (dragging) {
                        licScroll = downLic - (y - downY);
                        invalidate();
                    }
                } else if (down != null && down.id == Z_STRIP) {   // 0.1.3: striscia in basso, scorre in orizzontale
                    if (!dragging && Math.abs(x - downX) > 18) dragging = true;
                    if (dragging) {
                        stripScroll = downStrip - (x - downX);
                        invalidate();
                    }
                } else if (down != null && (down.id == Z_ROW || down.id == Z_ROW_STAR || down.id == Z_LIST)) {
                    if (!dragging && Math.abs(y - downY) > 18) dragging = true;
                    if (dragging) {
                        scroll = downScroll - (y - downY);
                        invalidate();
                    }
                }
                return true;
            case MotionEvent.ACTION_UP:
                if (!dragging) {
                    Zone z = find(x, y);
                    if (z != null && down != null && z.id == down.id && z.arg == down.arg) click(z);
                }
                down = null;
                dragging = false;
                return true;
            case MotionEvent.ACTION_CANCEL:
                down = null;
                dragging = false;
                return true;
            default:
                return true;
        }
    }

    private Zone find(float x, float y) {
        for (int i = zones.size() - 1; i >= 0; i--) if (zones.get(i).r.contains(x, y)) return zones.get(i);
        return null;
    }

    private void click(Zone z) {
        Radio r = radio();
        switch (z.id) {
            case Z_BAND:
                if (!ready() || pausedByRefusal()) break;
                if (z.arg != band() || st.current == null) r.band(z.arg, this::result);
                filter = z.arg == Stazione.DAB ? F_DAB : F_FM;
                Store.setListFilter(ctx, filter);
                scroll = 0;
                invalidate();
                break;
            case Z_PREV:
            case Z_NEXT:
                if (ready() && !pausedByRefusal()) r.step(z.id == Z_NEXT, this::result);
                break;
            case Z_PLAY:
                if (ready() && !pausedByRefusal()) {
                    r.playPause(this::result);
                    invalidate();
                }
                break;
            case Z_STAR:
                if (ready() && st.current != null) favorite(st.current);
                break;
            case Z_FILTER:
                filter = z.arg;
                Store.setListFilter(ctx, filter);
                scroll = 0;
                invalidate();
                break;
            case Z_ROW:
                if (z.arg < 0 || z.arg >= rows.size()) break;
                if (!ready()) {
                    showBanner(L.s(R.string.b_not_ready));
                    break;
                }
                if (pausedByRefusal()) break;
                Stazione s = rows.get(z.arg);
                if (st.current != null && s.same(st.current)) {
                    if (!st.playing) r.playPause(this::result);
                } else r.tune(s, this::result);
                break;
            case Z_STRIP: {
                if (z.arg < 0 || z.arg >= strip.size() || !ready() || pausedByRefusal()) break;
                Stazione s2 = strip.get(z.arg);
                if (st.current != null && s2.same(st.current)) {
                    if (!st.playing) r.playPause(this::result);
                } else r.tune(s2, this::result);
                break;
            }
            case Z_ROW_STAR:
                if (ready() && z.arg >= 0 && z.arg < rows.size()) favorite(rows.get(z.arg));
                break;
            case Z_REFRESH: {
                if (!ready() || pausedByRefusal()) break;
                int band = band();   // 0.1.3: il pulsante tondo aggiorna l'elenco della banda in onda
                filter = band == Stazione.DAB ? F_DAB : F_FM;
                Store.setListFilter(ctx, filter);
                scroll = 0;
                if (r.refreshStopsMusic(band)) confirm(L.s(R.string.q_scan), L.s(R.string.q_scan_text), () -> r.refreshList(band, this::result));
                else {
                    r.refreshList(band, this::result);
                    showBanner(L.s(R.string.b_refreshing));
                }
                break;
            }
            case Z_RETRY:
                r.start();
                r.refreshSoon(true);
                break;
            case Z_ORIGINAL:
                if (host != null) host.openOriginal();
                break;
            case Z_GEAR:
                if (r.moving) {
                    showBanner(L.s(R.string.b_moving_settings));
                    break;
                }
                settingsOpen = true;
                invalidate();
                break;
            case Z_CLOSE:
                if (host != null) host.close("X in alto a destra");
                break;
            case Z_SEC:
                setSec = z.arg;
                if (setSec == 2) RadioFix.refresh(ctx, true);   // 0.1.9: Apertura: si rilegge l'elenco della Radio Fix
                invalidate();
                break;
            case Z_SET_CLOSE:
                settingsOpen = false;
                invalidate();
                break;
            case Z_SETTING: {
                Boolean v = r.cachedSetting(z.arg);
                if (v == null) break;
                boolean want = !v;
                r.writeSetting(z.arg, want, got -> {
                    if (got == null || got != want) showBanner(L.s(R.string.b_setting_failed));
                    invalidate();
                });
                break;
            }
            case Z_REPLACE:
                Store.setReplace(ctx, !Store.replace(ctx));
                Store.event(ctx, "sostituzione " + (Store.replace(ctx) ? "accesa" : "spenta") + " dalle impostazioni");
                new Thread(() -> Guardiano.updateKey(ctx.getApplicationContext(), "impostazioni"), "mg4-radio-chiave").start();
                invalidate();
                break;
            case Z_VERIFY:
                if (Verifica.running()) break;
                showBanner(L.s(R.string.b_verify_started));
                Verifica.start(ctx, true, (ok, text) -> {
                    showBanner(ok ? L.s(R.string.b_verify_ok) : L.s(R.string.b_verify_no));
                    invalidate();
                });
                postDelayed(this::invalidate, 300);
                break;
            case Z_LOGOS:
                Loghi.get(ctx).tick(true);
                showBanner(L.s(R.string.b_logos_check));
                postDelayed(this::invalidate, 1500);
                break;
            case Z_THEME:
                Store.setThemeMode(ctx, z.arg);
                Tema.evaluate(ctx, true);
                setDay(Tema.isDay(ctx));
                invalidate();
                break;
            case Z_LANG:
                String next = z.arg == 0 ? L.AUTO : L.CODES[Math.min(L.CODES.length, z.arg) - 1];
                Store.setLanguage(ctx, next);
                L.init(ctx, next);
                invalidate();
                break;
            case Z_UPDATE: {
                Updater u = Updater.get(ctx);
                if (u.busy()) break;
                if (updRelease == null && u.last() != null && u.last().newer) updRelease = u.last();
                if (updRelease != null && updRelease.newer) {
                    if (r.moving) {
                        showBanner(L.s(R.string.b_moving));
                        break;
                    }
                    Updater.Release rel = updRelease;
                    if (Rete.kind(ctx) == Rete.WIFI) u.install(rel);
                    else confirm(L.f(R.string.u_q_title, rel.version), L.f(R.string.u_q_data, Rete.mb(rel.size)), () -> u.install(rel));
                } else {
                    u.check();
                }
                break;
            }
            case Z_LOG:
                LogSend.send(ctx, "a-mano", res -> post(() -> {
                    if (!"già inviato".equals(res)) showBanner("ok".equals(res) ? L.s(R.string.s_log_sent) : L.f(R.string.s_log_failed, res));
                    invalidate();
                    postDelayed(this::invalidate, LogSend.MANUAL_GAP_MS + 200);
                }));
                invalidate();
                break;
            case Z_CHECKS:
                checksBusy = true;
                invalidate();
                Controlli.run(ctx, sc -> {
                    checksBusy = false;
                    showBanner(L.f(R.string.s_checks_result, sc[0], sc[1]));
                });
                break;
            case Z_LICENSE:
                licPage = 1;
                invalidate();
                break;
            case Z_LIC_FULL:
                licPage = 2;
                licScroll = 0;
                invalidate();
                break;
            case Z_LIC_CLOSE:   // dal testo completo si torna alle informazioni, dalle informazioni si chiude
                licPage = licPage == 2 ? 1 : 0;
                invalidate();
                break;
            case Z_UNINSTALL:
                confirm(L.s(R.string.q_uninstall), L.s(R.string.s_uninstall_sub), () -> {
                    Store.event(ctx, "disinstallazione chiesta dalle impostazioni");
                    Context app = ctx.getApplicationContext();
                    new Thread(() -> Disinstalla.start(app, (ok, why) -> {
                        if (!ok) showBanner(L.s(R.string.u_uninstall_failed));   // 0.1.7: strada di riserva chiara
                    }), "mg4-radio-disinstalla").start();
                });
                break;
            case Z_NEWS_OK:
                newsItems = null;
                Store.event(ctx, "novità: chiusa con OK");
                invalidate();
                break;
            case Z_OFF_DAYS:
                offDays = z.arg;
                invalidate();
                break;
            case Z_OFF_GO: {
                int d = offDays;
                long end = OfficinaStato.scadenza(System.currentTimeMillis(), d);
                confirm(L.s(R.string.of_q_title), L.f(R.string.of_q_text, Officina.date(end), Officina.time(end)),
                        () -> Officina.start(ctx, d));
                break;
            }
            case Z_OFF_END:
                confirm(L.s(R.string.of_end_title), L.f(R.string.of_end_text, Officina.date(Officina.until(ctx)), Officina.time(Officina.until(ctx))),
                        () -> Officina.stop(ctx));
                break;
            case Z_OFF_STORE:
                openStore();
                break;
            case Z_FIX_INSTALL:
                fixInstallAsk();
                break;
            case Z_FIX_RESTORE:
                confirm(L.s(R.string.rf_restore_title), L.s(R.string.rf_restore_text), () -> RadioFix.restore(ctx));
                break;
            case Z_DLG_CANCEL:
                dlgTitle = null;
                dlgOk = null;
                invalidate();
                break;
            case Z_DLG_OK: {
                Runnable ok = dlgOk;
                dlgTitle = null;
                dlgOk = null;
                if (ok != null) ok.run();
                invalidate();
                break;
            }
            default:
                break;
        }
    }

    private void favorite(Stazione s) {
        boolean add = !radio().isFavorite(s);
        radio().favorite(s, add, err -> {
            showBanner(err != null ? L.s(R.string.b_failed) : L.s(add ? R.string.b_fav_added : R.string.b_fav_removed));
            invalidate();
        });
    }
}
