// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright © 2026 ernestomicco2026-cell e gli autori dei contributi
package com.mg4.radio;

import android.accessibilityservice.AccessibilityService;
import android.content.ComponentName;
import android.content.Context;
import android.content.Intent;
import android.os.Handler;
import android.os.Looper;
import android.os.SystemClock;
import android.provider.Settings;
import android.text.TextUtils;
import android.view.accessibility.AccessibilityEvent;

import java.util.ArrayDeque;

/**
 * Affianca l'app radio originale senza toccarla (come ClimaGuard di MG4 Clima e il Guardiano di MG4 Energia). Quando la
 * schermata principale della radio originale va in primo piano apre sopra MG4 Radio. Solo eventi di cambio finestra:
 * nessun contenuto dello schermo.
 * <ul>
 *   <li>SWI68 / SWI133: com.saicmotor.hmi.radio / .app.RadioHomeActivity (aperta anche dal servizio radio,
 *       startRadioActivity);</li>
 *   <li>SWI69 / SWI132: com.saicmotor.radio / .view.RadioMainActivity. Su questi modelli il servizio radio è dentro la
 *       stessa app: l'originale non si disattiva MAI, si copre soltanto.</li>
 * </ul>
 * Protezioni: solo con la tabella dei codici nota e la verifica riuscita su quest'auto per quella versione dell'app e
 * del servizio; interruttore in Impostazioni → Apertura; sospensione quando l'originale si apre apposta; anti-ciclo (più
 * di 3 sostituzioni in 30 s → pausa di 2 minuti); finestre di dialogo e popup (annunci sul traffico, finestre del
 * servizio radio) non si toccano. Se MG4 Radio non c'è o va in crash, l'originale resta usabile.
 * <p>
 * Chiave di sistema {@link #KEY} (blocco 3): "1" con verifica riuscita e sostituzione accesa, "0" altrimenti; il launcher
 * MG4 la legge per aprire MG4 Radio dal suo riquadro radio. Si rimette a "0" prima della disinstallazione.
 */
public final class Guardiano extends AccessibilityService {
    static final String KEY = "mg4_radio_attiva";
    static final String VOICE = "com.mg4.voice";

    /** {pacchetto, schermata} dell'app radio originale del modello. */
    private static String[] original(Context c) {
        if (Model.saic(c)) return new String[]{"com.saicmotor.hmi.radio", "com.saicmotor.hmi.radio.app.RadioHomeActivity"};
        return new String[]{"com.saicmotor.radio", "com.saicmotor.radio.view.RadioMainActivity"};
    }

    static String originalPkg(Context c) {
        return original(c)[0];
    }

    static String originalCls(Context c) {
        return original(c)[1];
    }

    static boolean hasOriginal(Context c) {
        try {
            c.getPackageManager().getActivityInfo(new ComponentName(originalPkg(c), originalCls(c)), 0);
            return true;
        } catch (Throwable e) {
            return false;
        }
    }

    /** Verifica riuscita su quest'auto per la versione attuale dell'app e del servizio radio (e tabella nota). */
    static boolean verified(Context c) {
        Radio r = Radio.get(c);
        return r.tableKnown() && Store.isVerified(c, r.verifyKey());
    }

    /** La sostituzione è attiva adesso (verifica riuscita e interruttore acceso, fuori dalla modalità officina). */
    static boolean active(Context c) {
        return Store.replace(c) && verified(c) && hasOriginal(c) && !Officina.active(c);
    }

    static String originalLine(Context c) {
        Radio r = Radio.get(c);
        return originalPkg(c) + " " + r.appVersion() + (hasOriginal(c) ? "" : " (schermata assente)") + " · servizio "
                + r.serviceVersion() + (verified(c) ? " · verificata su quest'auto" : r.tableKnown() ? " · non ancora verificata"
                : " · tabella dei codici non nota: niente sostituzione");
    }

    /** Scrive la chiave mg4_radio_attiva se è cambiata (WRITE_SECURE_SETTINGS, firma platform). */
    static void updateKey(Context c, String why) {
        String want = active(c) ? "1" : "0";
        try {
            String cur = Settings.Global.getString(c.getContentResolver(), KEY);
            if (want.equals(cur)) return;
            boolean ok = Settings.Global.putString(c.getContentResolver(), KEY, want);
            Store.event(c, "chiave " + KEY + " = " + want + (ok ? "" : " NON scritta") + " (" + why + ")");
        } catch (Throwable e) {
            Store.event(c, "chiave " + KEY + " non scritta (" + e.getClass().getSimpleName() + "): il launcher apre l'originale");
        }
    }

    /** Prima della disinstallazione: chiave a 0 e servizio di accessibilità tolto (l'originale resta com'era). */
    static void beforeUninstall(Context c) {
        try {
            Settings.Global.putString(c.getContentResolver(), KEY, "0");
        } catch (Throwable ignored) {
        }
        try {
            String me = new ComponentName(c, Guardiano.class).flattenToString();
            String cur = Settings.Secure.getString(c.getContentResolver(), Settings.Secure.ENABLED_ACCESSIBILITY_SERVICES);
            if (!TextUtils.isEmpty(cur)) {
                StringBuilder sb = new StringBuilder();
                for (String s : cur.split(":")) if (!s.equalsIgnoreCase(me) && !s.isEmpty()) sb.append(sb.length() == 0 ? "" : ":").append(s);
                Settings.Secure.putString(c.getContentResolver(), Settings.Secure.ENABLED_ACCESSIBILITY_SERVICES, sb.toString());
            }
        } catch (Throwable ignored) {
        }
        Store.event(c, "prima della disinstallazione: chiave " + KEY + " = 0, accessibilità tolta");
    }

    static String keyValue(Context c) {
        try {
            String v = Settings.Global.getString(c.getContentResolver(), KEY);
            return v == null ? "assente" : v;
        } catch (Throwable e) {
            return "?";
        }
    }

    /** Apre l'app radio originale e per 2 minuti non la copre. */
    static boolean openOriginal(Context c) {
        try {
            Store.bypass(c, 2 * 60_000L);
            c.startActivity(new Intent(Intent.ACTION_MAIN).setComponent(new ComponentName(originalPkg(c), originalCls(c)))
                    .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK));
            Store.event(c, "app radio originale aperta apposta (2 minuti senza sostituzione)");
            return true;
        } catch (Throwable e) {
            Store.event(c, "app radio originale non aperta: " + e.getClass().getSimpleName());
            return false;
        }
    }

    /** Attiva il servizio in modo permanente (WRITE_SECURE_SETTINGS), senza toccare gli altri. */
    static void ensureEnabled(Context c) {
        try {
            String me = new ComponentName(c, Guardiano.class).flattenToString();
            String cur = Settings.Secure.getString(c.getContentResolver(), Settings.Secure.ENABLED_ACCESSIBILITY_SERVICES);
            boolean listed = false;
            if (!TextUtils.isEmpty(cur)) for (String s : cur.split(":")) if (s.equalsIgnoreCase(me)) listed = true;
            if (!listed) {
                Settings.Secure.putString(c.getContentResolver(), Settings.Secure.ENABLED_ACCESSIBILITY_SERVICES,
                        TextUtils.isEmpty(cur) ? me : cur + ":" + me);
                Store.event(c, "accessibilità attivata");
            }
            if (Settings.Secure.getInt(c.getContentResolver(), Settings.Secure.ACCESSIBILITY_ENABLED, 0) != 1) {
                Settings.Secure.putInt(c.getContentResolver(), Settings.Secure.ACCESSIBILITY_ENABLED, 1);
            }
        } catch (Throwable e) {
            Store.event(c, "accessibilità: errore " + e.getClass().getSimpleName());
        }
    }

    static String enabledState(Context c) {
        try {
            String me = new ComponentName(c, Guardiano.class).flattenToString();
            String cur = Settings.Secure.getString(c.getContentResolver(), Settings.Secure.ENABLED_ACCESSIBILITY_SERVICES);
            return cur != null && cur.toLowerCase().contains(me.toLowerCase()) ? "attiva" : "non attiva";
        } catch (Throwable e) {
            return "?";
        }
    }

    /** Ultima finestra di MG4 Voice vista (uptime ms): con Voice attivo niente verifica. */
    static volatile long voiceSeenAt = -600_000;
    static volatile boolean connected;

    // ---- servizio ------------------------------------------------------------------------------------------------

    private static final long LOOP_WINDOW_MS = 30_000, LOOP_PAUSE_MS = 2 * 60_000L, DUP_MS = 1500, GAP_MS = 4000;
    private static final int LOOP_MAX = 3;
    private final ArrayDeque<Long> seen = new ArrayDeque<>();
    private long lastReplaceAt = -60_000, pausedUntil = -1;
    private String pkg = "", cls = "";
    private final Handler handler = new Handler(Looper.getMainLooper());
    private final Runnable every = new Runnable() {
        @Override
        public void run() {
            Officina.check(Guardiano.this, "controllo periodico");
            boolean unlocked = afterUnlock("controllo periodico");   // 0.1.8: fino allo sblocco solo memoria protetta
            if (unlocked && !Officina.active(Guardiano.this)) Verifica.maybeAuto(Guardiano.this);   // 0.1.7: niente verifica in officina
            updateKey(Guardiano.this, "controllo periodico");
            LogSend.daily(Guardiano.this);
            if (unlocked) Loghi.get(Guardiano.this).tick(false);
            RadioFix.tick(Guardiano.this);   // 0.1.9: ritorni all'originale rimandati alla sosta, officina finita
            if (unlocked) StudioRadio.maybe(Guardiano.this);   // 0.1.9: studio in sola lettura dell'hardware radio
            handler.postDelayed(this, 60_000);
        }
    };

    @Override
    protected void onServiceConnected() {
        connected = true;
        L.ensure(this);   // 0.1.6
        Diag.init(this);
        pkg = originalPkg(this);
        cls = originalCls(this);
        Store.event(this, "servizio collegato · " + Model.get(this) + " · originale " + originalLine(this));
        Memoria.avvio(this);   // 0.1.8
        Tema.start(this);
        Officina.observe(this);   // 0.1.7: prima della chiave (in officina resta a 0)
        updateKey(this, "avvio");
        if (!afterUnlock("servizio collegato")) {
            Store.event(this, "radio.avvio: prima dello sblocco: sì · rimandati allo sblocco: " + String.join(", ", Sblocco.rimandati(false)));
            try {   // lo sblocco arriva qui (in più c'è il controllo di ogni minuto)
                unlockReceiver = new android.content.BroadcastReceiver() {
                    @Override
                    public void onReceive(Context c, android.content.Intent i) {
                        afterUnlock("utente sbloccato");
                    }
                };
                registerReceiver(unlockReceiver, new android.content.IntentFilter(android.content.Intent.ACTION_USER_UNLOCKED));
            } catch (Throwable e) {
                unlockReceiver = null;
            }
        }
        handler.postDelayed(every, 60_000);
    }

    // ---- 0.1.8: lavori che toccano la memoria cifrata, solo dopo lo sblocco ------------------------------------------

    private boolean unlockedDone;
    private android.content.BroadcastReceiver unlockReceiver;

    /** Fa una volta sola, appena sbloccati, quello che era rimandato. true se sbloccati. */
    private boolean afterUnlock(String why) {
        if (unlockedDone) return true;
        if (!Memoria.sbloccato(this)) return false;
        unlockedDone = true;
        Store.event(this, "radio.avvio: sbloccato (" + why + ") · avvio di cartella comune, aggiornamenti automatici e loghi");
        Context app = getApplicationContext();
        Officina.check(app, "utente sbloccato");   // spostamento delle preferenze vecchie e officina propria della 0.1.7
        new Thread(() -> Condivisa.check(app, Tentativi.Quando.AVVIO), "mg4-radio-cartella").start();   // file e permesso: fuori dal thread principale
        Updater.get(this).startAuto();
        RadioFix.atBoot(app);   // 0.1.9: patch installata: firmware cambiato? servizio che risponde?
        if (unlockReceiver != null) {
            try {
                unregisterReceiver(unlockReceiver);
            } catch (Throwable ignored) {
            }
            unlockReceiver = null;
        }
        return true;
    }

    @Override
    public void onAccessibilityEvent(AccessibilityEvent e) {
        if (e == null || e.getEventType() != AccessibilityEvent.TYPE_WINDOW_STATE_CHANGED || e.getPackageName() == null) return;
        if (VOICE.contentEquals(e.getPackageName())) {
            voiceSeenAt = SystemClock.uptimeMillis();
            return;
        }
        if (!pkg.contentEquals(e.getPackageName())) return;
        CharSequence c = e.getClassName();
        if (c == null || !cls.contentEquals(c)) return;   // solo la schermata principale della radio
        if (!Store.replace(this)) {
            Store.event(this, "radio originale lasciata (sostituzione spenta)");
            return;
        }
        if (!Memoria.sbloccato(this)) {   // 0.1.8: prima dello sblocco MG4 Radio non si apre (la sua memoria non è pronta)
            Store.event(this, "radio originale lasciata (prima dello sblocco)");
            return;
        }
        if (Officina.active(this)) {   // 0.1.7
            Store.event(this, "radio originale lasciata (modalità officina)");
            return;
        }
        if (Store.bypassed(this)) {
            Store.event(this, "radio originale lasciata (aperta apposta)");
            return;
        }
        if (!verified(this)) {
            Store.event(this, "radio originale lasciata: " + (Radio.get(this).tableKnown() ? "verifica non ancora riuscita"
                    : "tabella dei codici non nota") + " (" + Radio.get(this).verifyKey() + ")");
            return;
        }
        long now = SystemClock.elapsedRealtime();
        if (pausedUntil > now) {
            Store.event(this, "radio originale lasciata (pausa anti-ciclo)");
            return;
        }
        if (now - lastReplaceAt < DUP_MS) return;
        if (now - lastReplaceAt < GAP_MS) {
            Store.event(this, "radio originale riaperta subito dopo la sostituzione: lasciata");
            return;
        }
        seen.addLast(now);
        while (!seen.isEmpty() && now - seen.peekFirst() > LOOP_WINDOW_MS) seen.removeFirst();
        if (seen.size() > LOOP_MAX) {
            pausedUntil = now + LOOP_PAUSE_MS;
            seen.clear();
            Store.event(this, "sostituzione sospesa 2 minuti (la radio originale si è riaperta troppe volte)");
            return;
        }
        try {
            lastReplaceAt = now;
            startActivity(new Intent(this, RadioActivity.class)
                    .putExtra(RadioActivity.EXTRA_FROM_ORIGINAL, true)
                    .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_NO_ANIMATION));
            Store.event(this, "radio originale sostituita");
        } catch (Throwable t) {
            Store.event(this, "sostituzione non riuscita: " + t.getClass().getSimpleName());
        }
    }

    @Override
    public void onInterrupt() {
    }

    @Override
    public void onDestroy() {
        connected = false;
        handler.removeCallbacksAndMessages(null);
        if (unlockReceiver != null) {   // 0.1.8
            try {
                unregisterReceiver(unlockReceiver);
            } catch (Throwable ignored) {
            }
            unlockReceiver = null;
        }
        super.onDestroy();
    }
}
