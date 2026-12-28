#!/usr/bin/env python3
# SPDX-License-Identifier: GPL-3.0-or-later
"""Copia l'elenco e gli APK della Radio Fix nella cartella radiofix/ di questo repository.

Il repository della Radio Fix è privato: l'auto non può leggerlo. MG4 Radio legge invece
radiofix/radiofix.json di questo repository (pubblico). Uso:

    python3 tools/copia-radiofix.py <cartella del repository MG4-Radio-Fix-SAIC1.0>

Controlla dimensione e sha256 di ogni APK, riscrive i percorsi «apk» in radiofix/<nome> e
toglie gli APK che l'elenco non usa più. Non tocca releases/ (lì ci sono solo gli APK di MG4 Radio).
"""
import hashlib
import json
import os
import shutil
import sys

QUI = os.path.dirname(os.path.dirname(os.path.abspath(__file__)))
DEST = os.path.join(QUI, "radiofix")


def sha(p):
    h = hashlib.sha256()
    with open(p, "rb") as f:
        for b in iter(lambda: f.read(1 << 20), b""):
            h.update(b)
    return h.hexdigest()


def main():
    if len(sys.argv) != 2:
        sys.exit("uso: copia-radiofix.py <repository MG4-Radio-Fix-SAIC1.0>")
    src = os.path.abspath(sys.argv[1])
    elenco = os.path.join(src, "releases", "radiofix.json")
    d = json.load(open(elenco, encoding="utf-8"))
    os.makedirs(DEST, exist_ok=True)
    usati = set()
    for v in d["voci"]:
        nome = os.path.basename(v["apk"])
        da = os.path.join(src, v["apk"])
        if os.path.getsize(da) != v["size"] or sha(da) != v["sha256"]:
            sys.exit("✗ " + nome + ": dimensione o sha256 diversi dall'elenco")
        a = os.path.join(DEST, nome)
        if not os.path.exists(a) or sha(a) != v["sha256"]:
            shutil.copyfile(da, a)
        v["apk"] = "radiofix/" + nome
        usati.add(nome)
    for f in os.listdir(DEST):
        if f.endswith(".apk") and f not in usati:
            os.remove(os.path.join(DEST, f))
    with open(os.path.join(DEST, "radiofix.json"), "w", encoding="utf-8") as f:
        f.write(json.dumps(d, ensure_ascii=False, indent=2) + "\n")
    print("✓ radiofix/: %d voci, %d APK, fix %s" % (len(d["voci"]), len(usati), d.get("fix", "?")))


if __name__ == "__main__":
    main()
