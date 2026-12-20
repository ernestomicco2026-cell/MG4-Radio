// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright © 2026 ernestomicco2026-cell e gli autori dei contributi
package com.mg4.radio;

import java.io.File;
import java.io.FileNotFoundException;
import java.util.Arrays;

/**
 * 0.1.4: la prova di scrittura nella cartella comune, separata da Android per provarla sul banco. Controlla che la
 * memoria sia pronta, crea le cartelle controllando che ci siano davvero, poi scrive, rilegge e cancella un file.
 */
final class ProvaCartella {
    /** Il file system, finto nelle prove. */
    interface Fs {
        String storageState();   // Environment.getExternalStorageState()

        boolean mkdirs(File d);

        boolean isDirectory(File d);

        boolean exists(File f);

        boolean canWrite(File f);

        void write(File f, byte[] b) throws Exception;

        byte[] read(File f);

        boolean delete(File f);
    }

    static final String MOUNTED = "mounted";

    static final class Risultato {
        final Tentativi.Esito esito;
        final String why;

        Risultato(Tentativi.Esito e, String w) {
            esito = e;
            why = w;
        }
    }

    private ProvaCartella() {
    }

    /**
     * @param grantedNow permesso concesso dall'app in questo avvio (all'avvio del processo non c'era): su Android 9
     *                   vale per il processo solo dal prossimo avvio, quindi un errore di scrittura vuol dire questo.
     */
    static Risultato run(Fs fs, File root, String pkg, boolean grantedNow, long stamp) {
        String st = fs.storageState();
        if (!MOUNTED.equals(st)) return new Risultato(Tentativi.Esito.RIMANDATA, "memoria comune non pronta (stato " + st + ")");
        for (String sub : new String[]{"radio", "loghi"}) {
            File d = new File(root, sub);
            if (fs.isDirectory(d)) continue;
            boolean made = fs.mkdirs(d);
            if (!fs.isDirectory(d)) {
                String why = "cartella " + d.getPath() + " non creata (mkdirs " + (made ? "riuscito" : "fallito")
                        + " · " + parentLine(fs, d.getParentFile()) + ")";
                return new Risultato(grantedNow ? Tentativi.Esito.PERMESSO_NUOVO : Tentativi.Esito.FALLITA, why);
            }
        }
        File probe = new File(new File(root, "radio"), ".prova-" + pkg);
        byte[] data;
        try {
            data = ("prova " + stamp).getBytes("UTF-8");
            fs.write(probe, data);
        } catch (Throwable e) {
            String why = "scrittura del file di prova: " + e.getClass().getSimpleName() + (e.getMessage() == null ? "" : " " + e.getMessage());
            boolean access = e instanceof FileNotFoundException || e instanceof SecurityException
                    || String.valueOf(e.getMessage()).contains("EACCES") || String.valueOf(e.getMessage()).contains("denied");
            return new Risultato(grantedNow && access ? Tentativi.Esito.PERMESSO_NUOVO : Tentativi.Esito.FALLITA, why);
        }
        byte[] back = fs.read(probe);
        boolean same = back != null && Arrays.equals(back, data);
        boolean del = fs.delete(probe);
        if (same && del) return new Risultato(Tentativi.Esito.OK, "scrittura, lettura e cancellazione riuscite in " + root.getPath());
        return new Risultato(Tentativi.Esito.FALLITA, "prova non riuscita (" + (same ? "cancellazione" : "rilettura") + ")");
    }

    private static String parentLine(Fs fs, File p) {
        if (p == null) return "cartella superiore assente";
        return p.getPath() + (fs.exists(p) ? " c'è" : " NON c'è") + (fs.canWrite(p) ? ", scrivibile" : ", NON scrivibile");
    }
}
