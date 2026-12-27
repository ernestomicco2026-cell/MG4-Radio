// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright © 2026 ernestomicco2026-cell e gli autori dei contributi
package com.mg4.radio;

import android.app.Activity;
import android.content.Context;
import android.content.Intent;
import android.content.res.Configuration;
import android.os.Bundle;
import android.view.View;
import android.view.Window;
import android.view.WindowManager;

/**
 * Schermata di MG4 Radio (1920×720). Si apre dall'elenco app, dal launcher MG4 (azione com.mg4.radio.APRI) o dal
 * Guardiano al posto dell'app radio originale, ma solo dopo la verifica riuscita su questa versione del servizio.
 * Le letture della radio girano solo a schermata aperta ({@link Radio#setVisible}).
 */
public final class RadioActivity extends Activity implements Radio.Listener, RadioView.Host {
    static final String EXTRA_FROM_ORIGINAL = "daOriginale";

    private RadioView view;
    private boolean fromOriginal;

    /** Come MG4 Clima ed Energia: niente barre di sistema, la schermata occupa tutti i 1920×720. */
    private static final int IMMERSIVE = View.SYSTEM_UI_FLAG_FULLSCREEN | View.SYSTEM_UI_FLAG_HIDE_NAVIGATION
            | View.SYSTEM_UI_FLAG_IMMERSIVE_STICKY | View.SYSTEM_UI_FLAG_LAYOUT_FULLSCREEN | View.SYSTEM_UI_FLAG_LAYOUT_HIDE_NAVIGATION;

    @Override
    protected void onCreate(Bundle b) {
        super.onCreate(b);
        Diag.init(this);
        L.init(this, Store.language(this));
        requestWindowFeature(Window.FEATURE_NO_TITLE);
        getWindow().addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON);
        getWindow().getDecorView().setSystemUiVisibility(IMMERSIVE);
        view = new RadioView(this, this);
        setContentView(view);
        handle(getIntent());
        Ritorno.onOpen(this, getIntent(), fromOriginal);
        Guardiano.ensureEnabled(this);
        Tema.start(this);
        Tema.listener = () -> {
            if (view != null) view.setDay(Tema.isDay(this));
        };
        Store.event(this, "schermata aperta" + (fromOriginal ? " al posto dell'originale" : "") + " · " + Model.get(this)
                + " · " + Guardiano.originalLine(this));
        new Thread(() -> {
            Condivisa.check(getApplicationContext());
            Guardiano.updateKey(getApplicationContext(), "schermata aperta");
        }, "mg4-radio-apertura").start();
    }

    @Override
    protected void onNewIntent(Intent i) {
        super.onNewIntent(i);
        handle(i);
        Ritorno.onOpen(this, i, fromOriginal);
    }

    private void handle(Intent i) {
        fromOriginal = i != null && i.getBooleanExtra(EXTRA_FROM_ORIGINAL, false);
    }

    @Override
    protected void onResume() {
        super.onResume();
        if (L.init(this, Store.language(this))) view.invalidate();
        getWindow().getDecorView().setSystemUiVisibility(IMMERSIVE);
        view.setDay(Tema.isDay(this));
        Radio r = Radio.get(this);
        r.setListener(this);
        r.setVisible(true);
        view.onState(r.state());
        Loghi.get(this).asker = view::askLogos;
        Loghi.get(this).tick(false);
        Updater u = Updater.get(this);
        Updater.screenOpen = true;
        // 0.1.4: se la cartella comune non era riuscita, all'apertura della schermata si riprova (al più una volta al minuto)
        Context app = getApplicationContext();
        new Thread(() -> Condivisa.check(app), "mg4-radio-cartella").start();
        Officina.check(app, "schermata aperta");   // 0.1.7
        RadioFix.setListener(view::postInvalidate);   // 0.1.9: «Correggi la radio originale»
        RadioFix.refresh(app, false);
        if (RadioFix.takeNotice(app)) view.showBanner(L.s(R.string.rf_safety_notice));
        new Thread(() -> Novita.check(app, view), "mg4-radio-novita").start();   // 0.1.7: legge la marcia, fuori dal thread principale
        u.onNewer = view::offerUpdate;
        u.startAuto();
        u.checkIfOld();
        view.offerUpdate();   // versione nuova già trovata dal controllo automatico (connessione dati)
    }

    @Override
    public void onWindowFocusChanged(boolean hasFocus) {
        super.onWindowFocusChanged(hasFocus);
        if (hasFocus) getWindow().getDecorView().setSystemUiVisibility(IMMERSIVE);
    }

    @Override
    protected void onPause() {
        Radio r = Radio.get(this);
        r.setVisible(false);
        r.setListener(null);
        RadioFix.setListener(null);
        Loghi.get(this).asker = null;
        Updater.screenOpen = false;
        Updater.get(this).onNewer = null;
        super.onPause();
    }

    @Override
    public void onConfigurationChanged(Configuration c) {
        super.onConfigurationChanged(c);
        Tema.onConfigurationChanged(this);
    }

    @Override
    public void changed() {
        view.onState(Radio.get(this).state());
    }

    @Override
    public void onBackPressed() {
        if (view.closeOverlay()) return;
        close("tasto indietro o swipe dal bordo");
    }

    /** Chiusura con la X o con il tasto indietro: si torna all'app di prima, mai alla radio originale che sta sotto. */
    @Override
    public void close(String how) {
        if (isFinishing()) return;
        Store.event(this, Ritorno.back(this, how));
        finish();
    }

    @Override
    public void openOriginal() {
        if (Guardiano.openOriginal(this)) finish();
    }
}
