// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright © 2026 ernestomicco2026-cell e gli autori dei contributi
package com.mg4.radio;

import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.RectF;
import android.graphics.Typeface;

/**
 * Palette MG4 (fissa, da ui/Theme.java del launcher SWI68 e Confirm.DANGER per Disinstalla) e primitive di disegno delle schermate
 * (pannelli, chip, interruttori, icone), come nelle simulazioni B2 approvate. Coordinate in px della schermata 1920×720.
 */
final class Ui {
    final boolean day;
    /** 0.1.7: fondo scurito delle finestre sopra (regola comune Novità, come Confirm.notice del launcher). */
    final int dim;
    final int bg, panel, chip, track, text, sub, glow, shadow, battery, warm, warmBg, overlay, cold, danger;
    /** 0.1.9: giallo BETA della palette MG4 (F5B335), per l'avviso della Radio Fix non provata, come lo Store. */
    final int beta = 0xFFF5B335;

    /** 0.1.5: tema dell'ultima schermata disegnata (null = ancora nessuna), per verifica.icone. */
    static volatile Boolean lastDay;

    Ui(boolean day) {
        this.day = day;
        dim = day ? 0x66000000 : 0xB3000000;
        lastDay = day;
        if (day) {
            bg = 0xFFE6E8EB; panel = 0xFFFFFFFF; chip = 0xFFF1F3F5; track = 0xFFE1E4E8; text = 0xFF111318; sub = 0xFF555C66;
            glow = 0xFFC9D3E0; overlay = 0xEBFFFFFF; shadow = 0x1A000000; battery = 0xFF1E9E5A; warm = 0xFFFF7A3D; warmBg = 0xFFFFF1EA;
            cold = 0xFF0B6BCB;
        } else {
            bg = 0xFF0A0B0D; panel = 0xFF15171B; chip = 0xFF1E2126; track = 0xFF262A30; text = 0xFFF2F3F5; sub = 0xFF9BA1A9;
            glow = 0xFF1F2A3A; overlay = 0xEB15171B; shadow = 0x8C000000; battery = 0xFF34C77B; warm = 0xFFFF7A3D; warmBg = 0xFF2E241F;
            cold = 0xFF4FB3FF;
        }
        // rosso di avviso della palette (Confirm.DANGER del launcher SWI68): solo per "Disinstalla", decisione del 06/12
        danger = 0xFFE5484D;
    }

    static final Typeface REG = Typeface.create("sans-serif", Typeface.NORMAL);
    static final Typeface MED = Typeface.create("sans-serif-medium", Typeface.NORMAL);
    /** Come il launcher MG4: niente grassetto, i titoli sono medium e i numeri grandi light. */
    static final Typeface LIGHT = Typeface.create("sans-serif-light", Typeface.NORMAL);
    static final Typeface BOLD = MED;

    Canvas c;
    final Paint f = new Paint(Paint.ANTI_ALIAS_FLAG);
    final Paint t = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final RectF r = new RectF();

    void panel(float l, float tp, float rt, float b) {
        panel(l, tp, rt, b, panel);
    }

    /** Riquadro con un colore preciso. */
    void panel(float l, float tp, float rt, float b, int color) {
        f.setStyle(Paint.Style.FILL);
        f.setColor(shadow);
        r.set(l, tp + 4, rt, b + 6);
        c.drawRoundRect(r, 28, 28, f);
        f.setColor(color);
        r.set(l, tp, rt, b);
        c.drawRoundRect(r, 28, 28, f);
    }

    void rect(float l, float tp, float rt, float b, float rad, int color) {
        f.setStyle(Paint.Style.FILL);
        f.setColor(color);
        r.set(l, tp, rt, b);
        c.drawRoundRect(r, rad, rad, f);
    }

    void circle(float cx, float cy, float rad, int color) {
        f.setStyle(Paint.Style.FILL);
        f.setColor(color);
        c.drawCircle(cx, cy, rad, f);
    }

    void line(float l, float y, float rt, int color) {
        f.setStyle(Paint.Style.FILL);
        f.setColor(color);
        c.drawRect(l, y - 1, rt, y + 1, f);
    }

    float text(String s, float x, float y, float size, int color, Typeface tf) {
        prep(size, color, tf, Paint.Align.LEFT);
        c.drawText(s, x, y, t);
        return t.measureText(s);
    }

    void textC(String s, float cx, float y, float size, int color, Typeface tf) {
        prep(size, color, tf, Paint.Align.CENTER);
        c.drawText(s, cx, y, t);
    }

    void textR(String s, float rx, float y, float size, int color, Typeface tf) {
        prep(size, color, tf, Paint.Align.RIGHT);
        c.drawText(s, rx, y, t);
    }

    /** Testo che non supera la larghezza (rimpicciolito fino a 0,7 e poi tagliato). */
    float textFit(String s, float x, float y, float size, float maxW, int color, Typeface tf) {
        float sz = size;
        while (sz > size * 0.7f && width(s, sz, tf) > maxW) sz -= 1;
        String out = s;
        while (out.length() > 2 && width(out, sz, tf) > maxW) out = out.substring(0, out.length() - 2) + "…";
        return text(out, x, y, sz, color, tf);
    }

    /** 0.1.7: righe di un testo a capo sulle parole, senza disegnare (per misurare la finestra Novità). */
    java.util.List<String> lines(String s, float size, float maxW, Typeface tf) {
        java.util.List<String> out = new java.util.ArrayList<>();
        StringBuilder row = new StringBuilder();
        for (String w : s.split(" ")) {
            String next = row.length() == 0 ? w : row + " " + w;
            if (width(next, size, tf) > maxW && row.length() > 0) {
                out.add(row.toString());
                row = new StringBuilder(w);
            } else {
                row = new StringBuilder(next);
            }
        }
        if (row.length() > 0) out.add(row.toString());
        return out;
    }

    /** Testo su più righe (a capo sulle parole); restituisce la y dopo l'ultima riga. */
    float wrap(String s, float x, float y, float size, float maxW, float lineH, int color, Typeface tf) {
        String[] words = s.split(" ");
        StringBuilder row = new StringBuilder();
        for (String w : words) {
            String next = row.length() == 0 ? w : row + " " + w;
            if (width(next, size, tf) > maxW && row.length() > 0) {
                text(row.toString(), x, y, size, color, tf);
                y += lineH;
                row = new StringBuilder(w);
            } else {
                row = new StringBuilder(next);
            }
        }
        if (row.length() > 0) {
            text(row.toString(), x, y, size, color, tf);
            y += lineH;
        }
        return y;
    }

    /** Numeri e valori grandi (da 44 px in su) in light, come «278 km» e l'orologio del launcher. */
    private static Typeface face(float size, Typeface tf) {
        return size >= 44 && tf != REG ? LIGHT : tf;
    }

    private void prep(float size, int color, Typeface tf, Paint.Align a) {
        t.setTextSize(size);
        t.setColor(color);
        t.setTypeface(face(size, tf));
        t.setTextAlign(a);
    }

    float width(String s, float size, Typeface tf) {
        t.setTextSize(size);
        t.setTypeface(face(size, tf));
        return t.measureText(s);
    }

    /** Chip: selezionato = sfondo testo e scritta pannello (accento = testo). enabled=false: scritta attenuata. */
    void chip(String s, float l, float tp, float w, float h, boolean sel, boolean enabled) {
        rect(l, tp, l + w, tp + h, h / 2, sel ? (enabled ? text : sub) : chip);
        int col = sel ? panel : enabled ? text : sub;
        float size = 28;
        while (size > 18 && width(s, size, MED) > w - 24) size -= 1;
        textC(s, l + w / 2, tp + h / 2 + size * 0.36f, size, col, MED);
    }

    void button(String s, float l, float tp, float w, float h, boolean filled, boolean enabled) {
        float size = 30;
        while (size > 20 && width(s, size, BOLD) > w - 32) size -= 1;
        if (filled) {
            rect(l, tp, l + w, tp + h, h / 2, enabled ? text : track);
            textC(s, l + w / 2, tp + h / 2 + size * 0.36f, size, enabled ? panel : sub, BOLD);
        } else {
            rect(l, tp, l + w, tp + h, h / 2, chip);
            textC(s, l + w / 2, tp + h / 2 + size * 0.36f, size, enabled ? text : sub, BOLD);
        }
    }

    /**
     * Bottone di scelta come nelle impostazioni del launcher: angoli arrotondati, scelto = pieno scuro (chiaro di notte),
     * gli altri del colore del riquadro. danger = testo caldo (Disinstalla).
     */
    void choice(String s, float l, float tp, float w, float h, boolean sel, boolean enabled, boolean danger) {
        rect(l, tp, l + w, tp + h, 14, sel ? (enabled ? text : sub) : panel);
        int col = sel ? panel : !enabled ? sub : danger ? this.danger : text;
        float size = 24;
        while (size > 16 && width(s, size, REG) > w - 24) size -= 1;
        textC(s, l + w / 2, tp + h / 2 + size * 0.36f, size, col, REG);
    }

    void toggle(float l, float tp, boolean on, boolean enabled) {
        rect(l, tp, l + 88, tp + 48, 24, on ? (enabled ? text : sub) : track);
        f.setColor(on ? panel : 0xFFFFFFFF);
        c.drawCircle(on ? l + 64 : l + 24, tp + 24, 19, f);
    }

    void bitmap(Bitmap b, float l, float tp, float w, float h) {
        if (b == null || b.isRecycled()) return;
        r.set(l, tp, l + w, tp + h);
        c.drawBitmap(b, null, r, new Paint(Paint.FILTER_BITMAP_FLAG));
    }

    /** Immagine (logo, copertina) dentro un riquadro con gli angoli arrotondati, senza deformarla (centrata). */
    void bitmapRound(Bitmap b, float l, float tp, float w, float h, float rad) {
        if (b == null || b.isRecycled()) return;
        c.save();
        Path p = new Path();
        r.set(l, tp, l + w, tp + h);
        p.addRoundRect(r, rad, rad, Path.Direction.CW);
        c.clipPath(p);
        float s = Math.min(w / b.getWidth(), h / b.getHeight());
        float bw = b.getWidth() * s, bh = b.getHeight() * s;
        r.set(l + (w - bw) / 2, tp + (h - bh) / 2, l + (w + bw) / 2, tp + (h + bh) / 2);
        c.drawBitmap(b, null, r, new Paint(Paint.FILTER_BITMAP_FLAG));
        c.restore();
    }

    /** Barre del segnale (0–4, -1 = non noto: non si disegna). */
    void signal(float l, float bottom, int level, int on, int off) {
        if (level < 0) return;
        for (int i = 0; i < 4; i++) {
            float hh = 12 + i * 7;
            rect(l + i * 12, bottom - hh, l + i * 12 + 8, bottom, 3, i < level ? on : off);
        }
    }

    // ---- icone semplici (tratto) ---------------------------------------------------------------------------------

    private Paint ink(int color) {
        Paint s = new Paint(Paint.ANTI_ALIAS_FLAG);
        s.setColor(color);
        s.setStyle(Paint.Style.STROKE);
        s.setStrokeWidth(5);
        s.setStrokeCap(Paint.Cap.ROUND);
        s.setStrokeJoin(Paint.Join.ROUND);
        return s;
    }

    /** Contesto per le icone (impostato dalla schermata). */
    static android.content.Context res;
    private static final java.util.Map<String, android.graphics.drawable.Drawable> icons = new java.util.HashMap<>();

    /**
     * Icone vettoriali dello stesso disegno del launcher MG4 (stessi file ic_*.xml: 24×24, contorno 1.8, estremità
     * arrotondate), colorate con la palette. size = lato in px (di serie 48).
     */
    void icon(String name, float cx, float cy, int color) {
        icon(name, cx, cy, 48, color);
    }

    void icon(String name, float cx, float cy, float size, int color) {
        android.graphics.drawable.Drawable d = drawable(name);
        if (d == null) return;
        int h = Math.round(size / 2);
        draw(d, Math.round(cx) - h, Math.round(cy) - h, Math.round(cx) + h, Math.round(cy) + h, color);
    }

    /** Icona in un riquadro w×h (come icon() di MG4 Clima, per la X di chiusura). */
    void iconBox(String name, float l, float tp, float w, float h, int color) {
        android.graphics.drawable.Drawable d = drawable(name);
        if (d != null) draw(d, Math.round(l), Math.round(tp), Math.round(l + w), Math.round(tp + h), color);
    }

    private static android.graphics.drawable.Drawable drawable(String name) {
        if (res == null) return null;
        android.graphics.drawable.Drawable d = icons.get(name);
        if (d != null) return d;
        int id;
        switch (name) {
            case "radio": id = R.drawable.ic_radio; break;
            case "radiooff": id = R.drawable.ic_radio_off; break;
            case "star": id = R.drawable.ic_star; break;
            case "starf": id = R.drawable.ic_star_fill; break;
            case "prev": id = R.drawable.ic_prev; break;
            case "next": id = R.drawable.ic_next; break;
            case "play": id = R.drawable.ic_play; break;
            case "pause": id = R.drawable.ic_pause; break;
            case "refresh": id = R.drawable.ic_refresh; break;
            case "grid": id = R.drawable.ic_grid; break;
            case "gear": id = R.drawable.ic_gear; break;
            case "close": id = R.drawable.ic_close; break;
            case "check": id = R.drawable.ic_check; break;
            case "info": id = R.drawable.ic_info; break;
            case "palette": id = R.drawable.ic_palette; break;
            case "swap": id = R.drawable.ic_swap; break;
            case "x": id = R.drawable.ic_x; break;
            case "note": id = R.drawable.ic_note; break;
            case "news": id = R.drawable.ic_news; break;
            case "ball": id = R.drawable.ic_ball; break;
            case "talk": id = R.drawable.ic_talk; break;
            case "road": id = R.drawable.ic_road; break;
            default: return null;
        }
        try {
            d = res.getDrawable(id).mutate();
        } catch (Throwable e) {
            return null;
        }
        icons.put(name, d);
        return d;
    }

    private void draw(android.graphics.drawable.Drawable d, int l, int t, int r, int b, int color) {
        d.setBounds(l, t, r, b);
        d.setTint(color);
        d.draw(c);
    }
}
