// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright © 2026 ernestomicco2026-cell e gli autori dei contributi
package com.mg4.radio;

import android.content.Context;
import android.content.SharedPreferences;
import android.content.pm.PackageInfo;
import android.media.AudioManager;

import java.util.List;

/** 0.1.7: finestra Novità alla prima apertura dopo un aggiornamento (vedi {@link NovitaRegola}). */
final class Novita {
    /** Voci della versione attuale (2-5, brevi, senza dettagli tecnici). */
    static final int[] VOCI = {R.string.nv_1, R.string.nv_2, R.string.nv_3};
    private static final String P_VISTA = "novita_versione";
    private static volatile String line = Controlli.WAIT + " non ancora controllata (si controlla all'apertura della schermata)";
    private static volatile String lastLogged = "";

    private Novita() {
    }

    static String line() {
        return line;
    }

    private static SharedPreferences sp(Context c) {
        return c.getApplicationContext().getSharedPreferences("novita", Context.MODE_PRIVATE);
    }

    static boolean firstInstall(Context c) {
        try {
            PackageInfo pi = c.getPackageManager().getPackageInfo(c.getPackageName(), 0);
            return pi.firstInstallTime == pi.lastUpdateTime;
        } catch (Throwable e) {
            return false;
        }
    }

    static boolean inCall(Context c) {
        try {
            int m = ((AudioManager) c.getSystemService(Context.AUDIO_SERVICE)).getMode();
            return m == AudioManager.MODE_IN_CALL || m == AudioManager.MODE_IN_COMMUNICATION || m == AudioManager.MODE_RINGTONE;
        } catch (Throwable e) {
            return false;
        }
    }

    /** All'apertura della schermata, da un thread di lavoro (legge la marcia). show viene chiamata sul thread principale. */
    static void check(Context c, RadioView v) {
        Context app = c.getApplicationContext();
        String ver = BuildInfo.version(app);
        String seen = sp(app).getString(P_VISTA, null);
        NovitaRegola.Esito e = NovitaRegola.decidi(ver, seen, firstInstall(app));
        L.ensure(app);
        List<String> items = NovitaRegola.voci(texts());
        String base = " · versione " + ver + " · lingua " + L.lang() + " · voci " + items.size();
        if (e == NovitaRegola.Esito.GIA_VISTA) {
            set(app, Controlli.SI + " già vista" + base);
            return;
        }
        if (e == NovitaRegola.Esito.PRIMA_INSTALLAZIONE) {
            sp(app).edit().putString(P_VISTA, ver).apply();
            set(app, Controlli.SI + " prima installazione: non mostrata" + base);
            return;
        }
        String why = NovitaRegola.rimanda(Officina.active(app), Veicolo.get(app).parked(), inCall(app), false);
        if (why != null) {
            set(app, Controlli.WAIT + " rimandata: " + why + base);
            return;
        }
        v.post(() -> {
            if (!v.isAttachedToWindow() || !v.canShowNews()) {
                set(app, Controlli.WAIT + " rimandata: un'altra finestra è aperta" + base);
                return;
            }
            sp(app).edit().putString(P_VISTA, ver).apply();   // una volta per versione
            v.showNews(L.f(R.string.nv_title, ver), null, items.toArray(new String[0]));
            set(app, Controlli.SI + " mostrata" + base);
        });
    }

    static String[] texts() {
        String[] t = new String[VOCI.length];
        for (int i = 0; i < VOCI.length; i++) t[i] = L.s(VOCI[i]);
        return t;
    }

    private static void set(Context c, String l) {
        line = l;
        String key = l.replaceAll(" · .*", "");
        if (!key.equals(lastLogged)) {   // nel log solo i cambi
            lastLogged = key;
            Store.event(c, "novità: " + l);
        }
    }
}
