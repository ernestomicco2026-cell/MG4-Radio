// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright © 2026 ernestomicco2026-cell e gli autori dei contributi
package com.mg4.radio;

import android.content.Context;
import android.content.SharedPreferences;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.os.Handler;
import android.os.HandlerThread;
import android.os.Looper;
import android.util.LruCache;

import org.json.JSONArray;
import org.json.JSONObject;

import java.io.ByteArrayOutputStream;
import java.io.File;
import java.io.FileOutputStream;
import java.io.InputStream;
import java.net.HttpURLConnection;
import java.net.URL;
import java.security.MessageDigest;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.TreeSet;
import java.util.zip.ZipEntry;
import java.util.zip.ZipInputStream;

/**
 * Loghi delle stazioni: stessi pacchetti per paese, stessa fonte e stesso formato del launcher MG4 (LogoPacks e
 * StationLogos), ma nella cartella comune {@code MG4/loghi/} (blocco 1): un pacchetto scaricato da una delle due app vale
 * per tutte e due.
 * <ul>
 *   <li>fonte: loghi/indice.json e loghi/&lt;CC&gt;.zip del repository del launcher di quel modello, SHA-256 controllato
 *       prima di sostituire; estrazione in una cartella temporanea e rinomina (mai un pacchetto a metà);</li>
 *   <li>paese automatico come il launcher (RDS delle stazioni DAB → lingua e regione → fuso → regione → lingua → IT);
 *       quando le stazioni DAB ascoltate indicano un altro paese si aggiunge il suo pacchetto;</li>
 *   <li>in Wi-Fi da soli, al massimo una volta alla settimana (subito se manca il pacchetto del paese); con la
 *       connessione dati dell'auto si chiede prima, col peso;</li>
 *   <li>{@code MG4/loghi/_stazioni/}: loghi trasmessi dalle stazioni DAB, salvati solo per quelle senza logo nel
 *       pacchetto (il logo del pacchetto vince sempre);</li>
 *   <li>nei log le stazioni ascoltate senza logo (nome, banda, paese), per completare i pacchetti.</li>
 * </ul>
 */
final class Loghi {
    private static final long WEEK_MS = 7L * 24 * 3600 * 1000, RETRY_MS = 30 * 60_000L;
    private static final String STATIONS = "_stazioni";

    interface Ask {
        /** Con la connessione dati: chiedere se scaricare (what, peso in byte); ok = scarica. */
        void ask(String cc, long bytes, Runnable ok);
    }

    static final class Pack {
        String cc;
        int version, logos;
        final Map<String, File> files = new HashMap<>();
        final Map<String, String> alias = new HashMap<>();
    }

    private static volatile Loghi instance;

    static synchronized Loghi get(Context c) {
        if (instance == null) instance = new Loghi(c.getApplicationContext());
        return instance;
    }

    private final Context ctx;
    private final SharedPreferences sp;
    private final Handler bg, main = new Handler(Looper.getMainLooper());
    private volatile Map<String, Pack> packs = new HashMap<>();
    private final LruCache<String, Bitmap> cache = new LruCache<>(60);
    private final Map<String, Long> misses = new HashMap<>();
    private volatile String status = "non ancora controllati";
    private volatile boolean busy;
    private long nextTry;
    private final Set<String> withoutLogo = new TreeSet<>();
    private final Map<Long, String> rdsSeen = new HashMap<>();
    volatile Ask asker;
    volatile Runnable onChange;

    private Loghi(Context c) {
        ctx = c;
        sp = c.createDeviceProtectedStorageContext().getSharedPreferences("mg4radio_loghi", Context.MODE_PRIVATE);
        HandlerThread t = new HandlerThread("mg4-radio-loghi");
        t.start();
        bg = new Handler(t.getLooper());
        bg.post(this::loadAll);
    }

    /** Repository del launcher di questo modello (stessa fonte del launcher). */
    private String baseUrl() {
        return "https://raw.githubusercontent.com/ernestomicco2026-cell/Mg4-Launcher-" + Model.get(ctx) + "/main/loghi/";
    }

    private File root() {
        return Condivisa.usable(ctx) ? new File(Condivisa.root(), "loghi") : new File(ctx.getFilesDir(), "loghi");
    }

    // ---- ricerca ---------------------------------------------------------------------------------------------------

    /** Logo della stazione (pacchetto, poi logo trasmesso dalla stazione DAB), null se non c'è. Thread qualsiasi. */
    Bitmap logo(Stazione s) {
        if (s == null) return null;
        String norm = Stazione.norm(s.name);
        if (norm.isEmpty() && !s.dab()) return null;   // 0.1.7: solo frequenza, nessun nome RDS = nessun logo
        String key = s.logoKey();
        Bitmap b = cache.get(key);
        if (b != null) return b;
        synchronized (misses) {
            Long until = misses.get(key);
            if (until != null && until > System.currentTimeMillis()) return null;
        }
        File f = fileFor(s);
        if (f != null) {
            try {
                BitmapFactory.Options o = new BitmapFactory.Options();
                o.inSampleSize = 1;
                b = BitmapFactory.decodeFile(f.getPath(), o);
            } catch (Throwable ignored) {
            }
        }
        if (b != null) cache.put(key, b);
        else synchronized (misses) {
            misses.put(key, System.currentTimeMillis() + 30_000);
        }
        return b;
    }

    /**
     * 0.1.9: file del logo della stazione con lo stesso abbinamento della schermata (pacchetto, poi logo DAB salvato),
     * null se non c'è. Anche per il collegamento col launcher. Prima dello sblocco nessun file (memoria cifrata).
     */
    File fileFor(Stazione s) {
        if (s == null || !Memoria.sbloccato(ctx)) return null;
        String norm = Stazione.norm(s.name);
        if (norm.isEmpty() && !s.dab()) return null;
        File f = find(s.name);
        if (f == null && s.dab() && s.sid != 0) {
            // 0.1.7: i loghi aggiunti da MG4 Radio hanno il nome normalizzato esatto della stazione; si leggono
            // ancora quelli vecchi salvati col codice del servizio (dab_<sid>)
            File st = norm.isEmpty() ? null : new File(new File(root(), STATIONS), norm + ".png");
            if (st == null || !st.isFile()) st = new File(new File(root(), STATIONS), s.logoKey() + ".png");
            if (st.isFile()) f = st;
        }
        return f;
    }

    // 0.1.7: abbinamento come il launcher 2.0.2 (AbbinaLogo): esatto, alias, inizio parola sicuro; niente «furbizie».
    /** Cache degli abbinamenti nome della stazione → esito (null = nessun logo); si svuota quando cambiano i pacchetti. */
    private final Map<String, Object> matchCache = new HashMap<>();
    private static final Object NONE = new Object();

    /** File del logo per il nome della stazione, null se nessuna regola lo trova. */
    File find(String name) {
        AbbinaLogo.Esito e = match(name);
        if (e == null) return null;
        Pack pk = packs.get(e.cc);
        return pk == null ? null : pk.files.get(e.file);
    }

    AbbinaLogo.Esito match(String name) {
        if (name == null) return null;
        synchronized (matchCache) {
            Object o = matchCache.get(name);
            if (o != null) return o == NONE ? null : (AbbinaLogo.Esito) o;
        }
        Map<String, Pack> p = packs;
        List<String> order = new ArrayList<>(chosen());
        for (String cc : p.keySet()) if (!order.contains(cc)) order.add(cc);
        List<AbbinaLogo.Pacco> tutti = new ArrayList<>(), scelti = new ArrayList<>();
        for (String cc : order) {
            Pack pk = p.get(cc);
            if (pk == null) continue;
            AbbinaLogo.Pacco v = new AbbinaLogo.Pacco(cc, pk.files.keySet(), pk.alias);
            tutti.add(v);
            if (chosen().contains(cc)) scelti.add(v);
        }
        AbbinaLogo.Esito e = AbbinaLogo.trova(name, tutti, scelti);
        synchronized (matchCache) {
            matchCache.put(name, e == null ? NONE : e);
        }
        return e;
    }

    void clearMatches() {
        synchronized (matchCache) {
            matchCache.clear();
        }
    }

    /** verifica.loghi: stazione in onda, nome cercato, logo trovato sì/no e da dove. */
    String matchLine(Stazione s) {
        if (s == null) return Controlli.WAIT + " nessuna stazione in onda";
        String norm = Stazione.norm(s.name);
        if (norm.isEmpty()) return Controlli.SI + " " + s.logText() + " · solo frequenza, nessun nome RDS: niente logo (limite della radio)";
        boolean cached;
        synchronized (matchCache) {
            cached = matchCache.containsKey(s.name);
        }
        AbbinaLogo.Esito e = match(s.name);
        String from;
        if (e != null) from = e.fonte.name().toLowerCase(Locale.ROOT) + " (" + e.cc + "/" + e.file + ")";
        else if (s.dab() && s.sid != 0 && new File(new File(root(), STATIONS), Stazione.norm(s.name) + ".png").isFile()) from = "aggiunto";
        else from = null;
        return Controlli.SI + " stazione " + s.logText() + " · nome cercato «" + norm + "» · logo " + (from == null ? "no" : "sì, " + from)
                + (cached ? " · dalla cache" : "");
    }

    /**
     * Stazione ascoltata (dal client radio, a ogni lettura): salva il logo trasmesso dal DAB se nel pacchetto manca,
     * annota il paese RDS e scrive nei log le stazioni senza logo.
     */
    void noteListened(Stazione s, Bitmap dabLogo) {
        if (s == null || (s.name.isEmpty() && !s.dab())) return;
        if (!Memoria.sbloccato(ctx)) return;   // 0.1.9: letture per il launcher anche prima dello sblocco: niente file
        String key = s.logoKey();
        boolean inPack = find(s.name) != null;
        String exact = Stazione.norm(s.name);
        if (!inPack && s.dab() && s.sid != 0 && !exact.isEmpty() && dabLogo != null && !dabLogo.isRecycled()) {
            File dir = new File(root(), STATIONS);
            File f = new File(dir, exact + ".png");   // 0.1.7: sempre col nome normalizzato esatto della stazione
            if (!f.isFile()) {
                try {
                    ByteArrayOutputStream bo = new ByteArrayOutputStream();
                    dabLogo.compress(Bitmap.CompressFormat.PNG, 100, bo);
                    Condivisa.writeAtomic(f, bo.toByteArray());
                    synchronized (misses) {
                        misses.remove(key);
                    }
                    Diag.put("loghi.stazioni", "salvato il logo trasmesso da " + s.name);
                } catch (Throwable e) {
                    Diag.error("loghi.stazioni", e.getClass().getSimpleName());
                }
            }
        }
        if (!inPack && !s.name.isEmpty()) {
            String line = s.name + " (" + (s.dab() ? "DAB" : "FM") + ", " + chosen() + ")";
            boolean added;
            synchronized (withoutLogo) {
                added = withoutLogo.add(line);
            }
            if (added) Diag.put("loghi.senzaLogo", String.join(" · ", withoutLogoCopy()));
        }
        if (s.dab() && s.sid > 0) noteRds(s.sid);
    }

    private List<String> withoutLogoCopy() {
        synchronized (withoutLogo) {
            List<String> l = new ArrayList<>(withoutLogo);
            return l.size() > 20 ? l.subList(l.size() - 20, l.size()) : l;
        }
    }

    // ---- paese automatico (come LogoPacks del launcher) ----------------------------------------------------------

    private static final Map<String, String> RDS_COUNTRY = new HashMap<>();
    private static final Map<String, String> LANG_COUNTRY = new HashMap<>();
    private static final Map<String, String> TZ_COUNTRY = new HashMap<>();
    static final String[] COUNTRIES = {"AD", "AL", "AT", "AX", "BA", "BE", "BG", "BY", "CH", "CY", "CZ", "DE", "DK",
            "EE", "ES", "FI", "FO", "FR", "GB", "GI", "GR", "HR", "HU", "IE", "IM", "IS", "IT", "LI", "LT", "LU", "LV", "MC",
            "MD", "ME", "MK", "MT", "NL", "NO", "PL", "PT", "RO", "RS", "RU", "SE", "SI", "SK", "SM", "TR", "UA", "VA", "XK",
            "AU", "AR", "BO", "BR", "CL", "CO", "EC", "GY", "PY", "PE", "SR", "UY", "VE"};

    static {
        String[] m = {
                "E0:1=DE", "E0:3=AD", "E0:5=IT", "E0:6=BE", "E0:7=RU", "E0:9=AL", "E0:A=AT", "E0:B=HU", "E0:C=MT", "E0:D=DE",
                "E1:1=GR", "E1:2=CY", "E1:3=SM", "E1:4=CH", "E1:6=FI", "E1:7=LU", "E1:8=BG", "E1:9=DK", "E1:A=GI", "E1:C=GB",
                "E1:E=RO", "E1:F=FR",
                "E2:2=CZ", "E2:3=PL", "E2:4=VA", "E2:5=SK", "E2:9=LI", "E2:A=IS", "E2:B=MC", "E2:C=LT", "E2:D=RS", "E2:E=ES",
                "E2:F=NO",
                "E3:1=ME", "E3:2=IE", "E3:3=TR", "E3:4=MK", "E3:8=NL", "E3:9=LV", "E3:C=HR", "E3:E=SE", "E3:F=BY",
                "E4:1=MD", "E4:2=EE", "E4:6=UA", "E4:7=XK", "E4:8=PT", "E4:9=SI", "E4:F=BA"};
        for (String s : m) RDS_COUNTRY.put(s.substring(0, 4), s.substring(5));
        String[][] l = {{"it", "IT"}, {"en", "GB"}, {"es", "ES"}, {"de", "DE"}, {"pt", "PT"}, {"fr", "FR"}, {"tr", "TR"}, {"pl", "PL"}};
        for (String[] x : l) LANG_COUNTRY.put(x[0], x[1]);
        String[][] tz = {
                {"AD", "Europe/Andorra"}, {"AL", "Europe/Tirane"}, {"AT", "Europe/Vienna"}, {"BA", "Europe/Sarajevo"},
                {"BE", "Europe/Brussels"}, {"BG", "Europe/Sofia"}, {"BY", "Europe/Minsk"}, {"CH", "Europe/Zurich"},
                {"CY", "Asia/Nicosia"}, {"CZ", "Europe/Prague"}, {"DE", "Europe/Berlin"}, {"DK", "Europe/Copenhagen"},
                {"EE", "Europe/Tallinn"}, {"ES", "Europe/Madrid", "Atlantic/Canary"}, {"FI", "Europe/Helsinki"},
                {"FR", "Europe/Paris"}, {"GB", "Europe/London"}, {"GR", "Europe/Athens"}, {"HR", "Europe/Zagreb"},
                {"HU", "Europe/Budapest"}, {"IE", "Europe/Dublin"}, {"IS", "Atlantic/Reykjavik"}, {"IT", "Europe/Rome"},
                {"LT", "Europe/Vilnius"}, {"LU", "Europe/Luxembourg"}, {"LV", "Europe/Riga"}, {"MT", "Europe/Malta"},
                {"NL", "Europe/Amsterdam"}, {"NO", "Europe/Oslo"}, {"PL", "Europe/Warsaw"},
                {"PT", "Europe/Lisbon", "Atlantic/Madeira", "Atlantic/Azores"}, {"RO", "Europe/Bucharest"},
                {"RS", "Europe/Belgrade"}, {"RU", "Europe/Moscow"}, {"SE", "Europe/Stockholm"}, {"SI", "Europe/Ljubljana"},
                {"SK", "Europe/Bratislava"}, {"TR", "Europe/Istanbul"}, {"UA", "Europe/Kiev", "Europe/Kyiv"},
                {"AU", "Australia/Sydney", "Australia/Melbourne", "Australia/Brisbane", "Australia/Adelaide", "Australia/Perth"},
                {"BR", "America/Sao_Paulo"}, {"AR", "America/Argentina/Buenos_Aires"}, {"CL", "America/Santiago"}};
        for (String[] r : tz) for (int i = 1; i < r.length; i++) TZ_COUNTRY.put(r[i], r[0]);
    }

    private static boolean known(String cc) {
        return cc != null && Arrays.asList(COUNTRIES).contains(cc);
    }

    private void noteRds(long sid) {
        String v;
        if (sid > 0xFFFFL) {
            int ecc = (int) ((sid >> 24) & 0xFF);
            char d = Character.toUpperCase(Character.forDigit((int) ((sid >> 20) & 0xF), 16));
            String cc = RDS_COUNTRY.get(String.format(Locale.US, "%02X:%c", ecc, d));
            v = d + (cc == null ? "" : ":" + cc);
        } else {
            v = String.valueOf(Character.toUpperCase(Character.forDigit((int) ((sid >> 12) & 0xF), 16)));
        }
        if (v.charAt(0) == '0') return;
        boolean changed;
        String before = chosen().isEmpty() ? "" : chosen().get(0);
        synchronized (rdsSeen) {
            changed = rdsSeen.put(sid, v) == null;
        }
        if (changed && !before.equals(autoCountry())) {
            Diag.put("loghi.paese", "le stazioni DAB ascoltate indicano " + autoCountry() + " (prima " + before + ")");
            tick(false);
        }
    }

    /** Paese automatico: RDS (almeno 3 servizi DAB, 3 su 4 d'accordo) → lingua e regione → fuso → regione → lingua → IT. */
    String autoCountry() {
        Map<Character, Integer> count = new HashMap<>();
        Map<Character, String> exact = new HashMap<>();
        int services;
        synchronized (rdsSeen) {
            services = rdsSeen.size();
            for (String v : rdsSeen.values()) {
                char d = v.charAt(0);
                count.put(d, count.containsKey(d) ? count.get(d) + 1 : 1);
                if (v.length() >= 4) exact.put(d, v.substring(2));
            }
        }
        char digit = 0;
        int best = 0;
        for (Map.Entry<Character, Integer> e : count.entrySet()) if (e.getValue() > best) {
            best = e.getValue();
            digit = e.getKey();
        }
        if (best < 3 || best * 4 < services * 3) digit = 0;
        String lang = L.lang();
        String langCountry = LANG_COUNTRY.get(lang);
        String regionCountry = null;
        try {
            String c = L.systemLocale().getCountry().toUpperCase(Locale.ROOT);
            if (known(c)) regionCountry = c;
        } catch (Throwable ignored) {
        }
        String tzCountry = TZ_COUNTRY.get(java.util.TimeZone.getDefault().getID());
        String agree = known(langCountry) && langCountry.equals(regionCountry) && !"en".equals(lang) ? langCountry : null;
        if (digit != 0) {
            String ex = exact.get(digit);
            if (known(ex)) return ex;
            List<String> cand = new ArrayList<>();
            for (Map.Entry<String, String> e : RDS_COUNTRY.entrySet()) if (e.getKey().charAt(3) == digit && !cand.contains(e.getValue())) cand.add(e.getValue());
            if (cand.size() == 1) return cand.get(0);
            for (String s : new String[]{agree, tzCountry, regionCountry, langCountry}) if (s != null && cand.contains(s)) return s;
        }
        if (agree != null) return agree;
        if (known(tzCountry)) return tzCountry;
        if (regionCountry != null) return regionCountry;
        if (known(langCountry)) return langCountry;
        return "IT";
    }

    /** Paesi da avere: quello automatico più quelli già scaricati (anche dal launcher). */
    List<String> chosen() {
        List<String> out = new ArrayList<>();
        out.add(autoCountry());
        return out;
    }

    // ---- stato ----------------------------------------------------------------------------------------------------

    Map<String, Pack> installed() {
        return packs;
    }

    boolean busy() {
        return busy;
    }

    String status() {
        return status;
    }

    String stateLine() {
        StringBuilder sb = new StringBuilder();
        for (Pack p : packs.values()) sb.append(sb.length() == 0 ? "" : ", ").append(p.cc).append(" v").append(p.version)
                .append(' ').append(p.logos).append(" loghi");
        String[] st = new File(root(), STATIONS).list();
        return "cartella " + root().getPath() + " · pacchetti " + (sb.length() == 0 ? "nessuno" : sb) + " · paese automatico "
                + autoCountry() + " · loghi trasmessi " + (st == null ? 0 : st.length) + " · " + status;
    }

    // ---- caricamento ---------------------------------------------------------------------------------------------

    private volatile boolean loadPending;   // 0.1.8: caricamento rimandato allo sblocco

    private void loadAll() {
        if (!Memoria.cifrata(ctx, "loghi")) {   // 0.1.8: file dell'app e cartella comune solo dopo lo sblocco
            loadPending = true;
            return;
        }
        loadPending = false;
        Map<String, Pack> out = new HashMap<>();
        File[] dirs = root().listFiles();
        JSONObject idx = localIndex();
        if (dirs != null) for (File d : dirs) {
            if (!d.isDirectory() || d.getName().length() != 2) continue;
            Pack p = load(d);
            if (p != null) {
                JSONObject o = idx.optJSONObject(p.cc);
                p.version = o == null ? 0 : o.optInt("versione", 0);
                out.put(p.cc, p);
            }
        }
        packs = out;
        clearMatches();   // 0.1.7: pacchetti cambiati (anche dopo un riscaricamento): abbinamenti da rifare
        cache.evictAll();
        synchronized (misses) {
            misses.clear();
        }
        Runnable r = onChange;
        if (r != null) main.post(r);
    }

    private static Pack load(File d) {
        Pack p = new Pack();
        p.cc = d.getName();
        File[] fs = d.listFiles();
        if (fs == null) return null;
        for (File f : fs) {
            String n = f.getName();
            int dot = n.lastIndexOf('.');
            if (dot <= 0) continue;
            String ext = n.substring(dot + 1).toLowerCase(Locale.ROOT);
            if (ext.equals("webp") || ext.equals("png") || ext.equals("jpg")) p.files.put(n.substring(0, dot), f);
        }
        byte[] al = Condivisa.read(new File(d, "alias.txt"));
        if (al != null) {
            try {
                for (String line : new String(al, "UTF-8").split("\n")) {
                    line = line.trim();
                    int eq = line.indexOf('=');
                    if (line.isEmpty() || line.startsWith("#") || eq <= 0) continue;
                    p.alias.put(Stazione.norm(line.substring(0, eq)), Stazione.norm(line.substring(eq + 1)));
                }
            } catch (Exception ignored) {
            }
        }
        if (p.files.isEmpty()) return null;
        p.logos = p.files.size();
        return p;
    }

    /*
     * 0.1.1: indice.json nello STESSO formato del launcher (SharedMg4 1.3.3 / 0.6.3):
     *   {"formato":1,"pacchetti":{"IT":{"versione":2,"sha256":"…","fonte":"internet","app":"…","data":"2026-12-06"}}}
     * La 0.1.0 scriveva {"versione":1,"paesi":{…}} e così non vedeva il pacchetto messo dal launcher (pacchetto scaricato
     * due volte). Le voci vecchie "paesi" si leggono ancora e alla prima scrittura passano in "pacchetti".
     */
    private File indexFile() {
        return new File(root(), "indice.json");
    }

    /** 0.1.1: indice scritto dalla 0.1.0 ({"versione":1,"paesi":…}): passa al formato comune, senza rete né download. */
    private void migrateIndex() {
        try {
            if (!indexAll().has("paesi")) return;
            Condivisa.locked(ctx, () -> {
                JSONObject all = indexAll();
                if (!all.has("paesi")) return;
                JSONObject p = localIndex();
                all.remove("paesi");
                all.remove("versione");
                all.put("formato", 1);
                all.put("pacchetti", p);
                Condivisa.writeAtomic(indexFile(), all.toString(1).getBytes("UTF-8"));
            });
            Diag.put("loghi.indice", "indice della 0.1.0 passato al formato comune del launcher");
        } catch (Throwable e) {
            Diag.error("loghi.indice", "passaggio al formato comune non riuscito: " + e.getClass().getSimpleName());
        }
    }

    /** Riga per i Controlli: l'indice comune e i pacchetti presenti hanno le loro voci? Solo lettura di file. */
    String indexLine() {
        JSONObject all = indexAll();
        if (packs.isEmpty()) return "… nessun pacchetto ancora";
        JSONObject p = all.optJSONObject("pacchetti");
        StringBuilder sb = new StringBuilder();
        boolean ok = p != null && !all.has("paesi");
        for (String cc : packs.keySet()) {
            JSONObject e = p == null ? null : p.optJSONObject(cc);
            if (e == null) ok = false;
            sb.append(sb.length() == 0 ? "" : ", ").append(cc).append(e == null ? " senza voce"
                    : " v" + e.optInt("versione", 0) + " (" + e.optString("app", "?") + ", " + e.optString("fonte", "?") + ")");
        }
        return (ok ? "✓ formato comune · " : "… da sistemare al prossimo controllo · ") + sb;
    }

    /** Tutto il file (con l'ultima copia buona .bak se il file è rotto), oggetto vuoto se non c'è niente. */
    private JSONObject indexAll() {
        for (File f : new File[]{indexFile(), new File(root(), "indice.json.bak")}) {
            try {
                byte[] b = Condivisa.read(f);
                if (b != null) return new JSONObject(new String(b, "UTF-8"));
            } catch (Throwable ignored) {
            }
        }
        return new JSONObject();
    }

    /** Voci per paese: "pacchetti" (formato comune) più le vecchie "paesi" della 0.1.0 che mancano. */
    private JSONObject localIndex() {
        JSONObject all = indexAll(), out = new JSONObject();
        try {
            JSONObject old = all.optJSONObject("paesi"), cur = all.optJSONObject("pacchetti");
            if (old != null) for (java.util.Iterator<String> it = old.keys(); it.hasNext(); ) {
                String k = it.next();
                out.put(k, old.get(k));
            }
            if (cur != null) for (java.util.Iterator<String> it = cur.keys(); it.hasNext(); ) {
                String k = it.next();
                out.put(k, cur.get(k));
            }
        } catch (Throwable ignored) {
        }
        return out;
    }

    /** Scrive la voce del paese nel formato comune. Da chiamare dentro Condivisa.locked (rilettura, modifica, scrittura). */
    private void saveIndex(String cc, int version, String sha, String source) {
        try {
            JSONObject all = indexAll();
            JSONObject p = localIndex();   // comprende le voci vecchie da passare in "pacchetti"
            p.put(cc, new JSONObject().put("versione", version).put("sha256", sha).put("fonte", source)
                    .put("app", "com.mg4.radio").put("data", new java.text.SimpleDateFormat("yyyy-MM-dd", Locale.US).format(new java.util.Date())));
            all.remove("paesi");       // formato della 0.1.0
            all.remove("versione");
            all.put("formato", 1);
            all.put("pacchetti", p);
            Condivisa.writeAtomic(indexFile(), all.toString(1).getBytes("UTF-8"));   // il file vecchio resta come .bak
        } catch (Throwable e) {
            Diag.error("loghi.indice", e.getClass().getSimpleName());
        }
    }

    // ---- aggiornamento --------------------------------------------------------------------------------------------

    /** Controllo: subito se manca il paese, altrimenti al massimo una volta alla settimana; force = "Aggiorna" a mano. */
    void tick(boolean force) {
        if (!Memoria.sbloccato(ctx)) return;   // 0.1.8
        if (loadPending) bg.post(this::loadAll);
        if (force) {   // 0.1.7: riscaricamento chiesto dall'utente: si svuotano anche gli abbinamenti stazione → logo
            clearMatches();
            cache.evictAll();
            synchronized (misses) {
                misses.clear();
            }
        }
        bg.post(() -> {
            migrateIndex();
            boolean missing = false;
            JSONObject idx = localIndex();
            for (String cc : chosen()) if (!packs.containsKey(cc) || !idx.has(cc)) missing = true;   // 0.1.1: anche voce mancante
            long lastCheck = sp.getLong("controllo", 0);
            if (force || (missing || System.currentTimeMillis() - lastCheck > WEEK_MS) && System.currentTimeMillis() >= nextTry) check(force);
        });
    }

    private void check(boolean force) {
        if (busy) return;
        int net = Rete.kind(ctx);
        if (net == Rete.NONE) {
            status = "senza rete";
            return;
        }
        busy = true;
        try {
            JSONObject idx = new JSONObject(new String(fetch(baseUrl() + "indice.json", 1_000_000), "UTF-8"));
            JSONArray arr = idx.getJSONArray("paesi");
            Map<String, JSONObject> byCc = new HashMap<>();
            for (int i = 0; i < arr.length(); i++) byCc.put(arr.getJSONObject(i).getString("codice"), arr.getJSONObject(i));
            JSONObject local = localIndex();
            StringBuilder res = new StringBuilder();
            for (String cc : chosen()) {
                JSONObject o = byCc.get(cc);
                if (o == null) {
                    res.append(cc).append(": nessun pacchetto; ");
                    continue;
                }
                String sha = o.optString("sha256", "");
                int ver = o.optInt("versione", 1);
                JSONObject have = local.optJSONObject(cc);
                Pack present = packs.get(cc);
                String why;
                if (present != null && have == null) {
                    // 0.1.1: pacchetto già nella cartella comune (messo dal launcher) ma senza voce nell'indice:
                    // si ricostruisce l'indice, non si riscarica
                    Condivisa.locked(ctx, () -> saveIndex(cc, ver, sha, "ricostruito"));
                    Diag.put("loghi.giaPresente", cc + ": " + present.logos + " loghi già nella cartella comune, indice ricostruito (v" + ver + ")");
                    res.append(cc).append(": già presente, indice ricostruito; ");
                    continue;
                }
                if (present != null) {
                    int haveVer = have.optInt("versione", 0);
                    if (ver <= haveVer) {
                        Diag.put("loghi.giaPresente", cc + ": v" + haveVer + " già nella cartella comune (" + have.optString("app", "?")
                                + "), nella fonte v" + ver + (sha.equalsIgnoreCase(have.optString("sha256", "")) ? "" : " con SHA-256 diverso")
                                + ": niente download");
                        res.append(cc).append(": aggiornato; ");
                        continue;
                    }
                    why = "più nuovo (v" + haveVer + " → v" + ver + ")";
                } else {
                    why = "mancante";
                }
                if (force) why += ", controllo a mano";
                long size = o.optLong("dimensione", -1);
                if (Rete.kind(ctx) != Rete.WIFI) {
                    // connessione dati: si chiede sempre prima (col peso); se nessuna schermata è aperta si riprova più tardi
                    Ask a = asker;
                    String w = why;
                    if (a != null) main.post(() -> a.ask(cc, size, () -> bg.post(() -> {
                        Diag.put("loghi.download", download(cc, o) + "motivo " + w + " · connessione dati, dopo l'ok · " + Rete.mb(size) + " MB");
                    })));
                    res.append(cc).append(": in attesa dell'ok (connessione dati, ").append(Rete.mb(size)).append(" MB); ");
                    continue;
                }
                res.append(download(cc, o)).append("motivo ").append(why).append(" · Wi-Fi · ").append(Rete.mb(size)).append(" MB; ");
            }
            sp.edit().putLong("controllo", System.currentTimeMillis()).apply();
            status = "controllati " + new java.text.SimpleDateFormat("dd/MM HH:mm", Locale.US).format(new java.util.Date());
            Diag.put("loghi.download", res.toString().trim());
            // 0.1.1: in attesa dell'ok con la connessione dati: niente indice riletto ogni minuto (MB dell'auto)
            // e niente giro ogni minuto se un paese non ha pacchetto nella fonte o il download non è riuscito
            String r0 = res.toString();
            nextTry = r0.contains("in attesa dell'ok") || r0.contains("nessun pacchetto") || r0.contains("non riuscito")
                    || r0.contains("SHA-256 diverso") ? System.currentTimeMillis() + 30 * 60_000L : 0;
        } catch (Exception e) {
            nextTry = System.currentTimeMillis() + RETRY_MS;
            status = "controllo non riuscito (" + e.getClass().getSimpleName() + ")";
            Diag.error("loghi.download", e.getClass().getSimpleName() + " " + e.getMessage());
        } finally {
            busy = false;
            loadAll();
        }
    }

    /** Scarica, controlla lo SHA-256, estrae in una cartella temporanea e la sostituisce (mai a metà). */
    private String download(String cc, JSONObject o) {
        try {
            long size = o.optLong("dimensione", -1);
            if (size > 40_000_000) throw new IllegalStateException("troppo grande");
            byte[] zip = fetch(baseUrl() + o.optString("file", cc + ".zip"), 40_000_000);
            String sha = o.optString("sha256", "");
            String got = sha256(zip);
            if (!sha.isEmpty() && !got.equalsIgnoreCase(sha)) return cc + ": SHA-256 diverso, scartato; ";
            int[] n = {0};
            Condivisa.locked(ctx, () -> {   // la cartella dei loghi è anche del launcher: scambio sotto MG4/.lock
                n[0] = install(cc, zip);
                saveIndex(cc, o.optInt("versione", 1), got, "internet");
            });
            loadAll();
            return cc + ": scaricato (" + n[0] + " loghi); ";
        } catch (Exception e) {
            return cc + ": non riuscito (" + e.getClass().getSimpleName() + "); ";
        }
    }

    private int install(String cc, byte[] zip) throws Exception {
        File base = root();
        File tmp = new File(base, cc + ".tmp-" + android.os.Process.myPid());
        deleteTree(tmp);
        //noinspection ResultOfMethodCallIgnored
        tmp.mkdirs();
        int n = 0;
        try (ZipInputStream z = new ZipInputStream(new java.io.ByteArrayInputStream(zip))) {
            ZipEntry e;
            byte[] buf = new byte[16384];
            while ((e = z.getNextEntry()) != null) {
                if (e.isDirectory()) continue;
                String name = new File(e.getName()).getName();   // niente percorsi dentro lo zip
                String low = name.toLowerCase(Locale.ROOT);
                boolean img = low.endsWith(".webp") || low.endsWith(".png") || low.endsWith(".jpg");
                if (!img && !low.equals("alias.txt")) continue;
                try (FileOutputStream out = new FileOutputStream(new File(tmp, name))) {
                    int r;
                    long total = 0;
                    while ((r = z.read(buf)) > 0) {
                        total += r;
                        if (total > 2_000_000) throw new IllegalStateException("file troppo grande: " + name);
                        out.write(buf, 0, r);
                    }
                }
                if (img) n++;
            }
        }
        if (n == 0) {
            deleteTree(tmp);
            throw new IllegalStateException("nessun logo nello zip");
        }
        File dst = new File(base, cc);
        File old = new File(base, cc + ".old-" + android.os.Process.myPid());
        if (dst.exists() && !dst.renameTo(old)) throw new IllegalStateException("cartella occupata");
        if (!tmp.renameTo(dst)) {
            //noinspection ResultOfMethodCallIgnored
            old.renameTo(dst);
            throw new IllegalStateException("rinomina non riuscita");
        }
        deleteTree(old);
        return n;
    }

    private static void deleteTree(File f) {
        if (!f.exists()) return;
        File[] fs = f.listFiles();
        if (fs != null) for (File x : fs) deleteTree(x);
        //noinspection ResultOfMethodCallIgnored
        f.delete();
    }

    static String sha256(byte[] b) throws Exception {
        byte[] d = MessageDigest.getInstance("SHA-256").digest(b);
        StringBuilder sb = new StringBuilder();
        for (byte x : d) sb.append(String.format(Locale.US, "%02x", x));
        return sb.toString();
    }

    private static byte[] fetch(String url, int maxBytes) throws Exception {
        HttpURLConnection c = (HttpURLConnection) new URL(url).openConnection();
        c.setConnectTimeout(10000);
        c.setReadTimeout(20000);
        c.setRequestProperty("User-Agent", "MG4Radio/0.1");
        c.setRequestProperty("Cache-Control", "no-cache");
        try {
            int code = c.getResponseCode();
            if (code != 200) throw new java.io.IOException("HTTP " + code);
            try (InputStream in = c.getInputStream()) {
                ByteArrayOutputStream bo = new ByteArrayOutputStream();
                byte[] buf = new byte[16384];
                int n, total = 0;
                while ((n = in.read(buf)) > 0) {
                    total += n;
                    if (total > maxBytes) throw new IllegalStateException("troppo grande");
                    bo.write(buf, 0, n);
                }
                return bo.toByteArray();
            }
        } finally {
            c.disconnect();
        }
    }
}
