#!/usr/bin/env python3
# SPDX-License-Identifier: GPL-3.0-or-later
# Copyright © 2026 ernestomicco2026-cell e gli autori dei contributi
"""Prova automatica (0.1.5): ogni file di codice del progetto ha la riga SPDX della licenza in cima.
0.1.6: in codice, testi dell'app, README e changelog non deve comparire il nome e cognome della persona (regola di
Ernesto): al massimo l'account GitHub ernestomicco2026-cell. Escluso solo CLAUDE.md.

Uso: python3 tools/controlla-spdx.py          controlla (esce con 1 se manca qualcosa)
     python3 tools/controlla-spdx.py --metti  aggiunge la riga dove manca (solo commenti, nessuna riga di codice cambia)
"""
import os
import sys

ROOT = os.path.dirname(os.path.dirname(os.path.abspath(__file__)))
SPDX = "SPDX-License-Identifier: GPL-3.0-or-later"
COPY = "Copyright © 2026 ernestomicco2026-cell e gli autori dei contributi"
NOME = "Ernesto " + "Micco"   # scritto in due pezzi, così questo file non contiene il nome
TESTI = (".xml", ".md", ".json", ".txt", ".yml")
NOME_SKIP = {"CLAUDE.md", "LICENSE"}
CODE = (".java", ".kt", ".py", ".sh")
# cartelle non del progetto o generate: non si controllano
SKIP_DIRS = {".git", "build", "__pycache__", "keys", "releases", "docs"}
# file di terzi (tengono la loro intestazione e la loro licenza): per ora nessuno in MG4 Radio
TERZI = set()


def files():
    for d, dirs, names in os.walk(ROOT):
        dirs[:] = [x for x in dirs if x not in SKIP_DIRS]
        for n in sorted(names):
            p = os.path.join(d, n)
            rel = os.path.relpath(p, ROOT)
            if rel in TERZI:
                continue
            if n.endswith(CODE) or n == "build.sh":
                yield rel, p


def has(text):
    return SPDX in "\n".join(text.splitlines()[:5])


def add(path, text):
    hash_style = path.endswith((".py", ".sh"))
    pre = "# " if hash_style else "// "
    head = pre + SPDX + "\n" + pre + COPY + "\n"
    lines = text.splitlines(True)
    if lines and lines[0].startswith("#!"):
        return lines[0] + head + "".join(lines[1:])
    return head + text


def main():
    fix = "--metti" in sys.argv
    missing = []
    for rel, p in files():
        with open(p, encoding="utf-8") as f:
            t = f.read()
        if has(t):
            continue
        if fix:
            with open(p, "w", encoding="utf-8") as f:
                f.write(add(p, t))
            print("aggiunta:", rel)
        else:
            missing.append(rel)
    names = []
    for d, dirs, ns in os.walk(ROOT):
        dirs[:] = [x for x in dirs if x not in SKIP_DIRS]
        for n in ns:
            if n in NOME_SKIP or not (n.endswith(CODE) or n.endswith(TESTI) or n == "build.sh"):
                continue
            p = os.path.join(d, n)
            try:
                with open(p, encoding="utf-8") as f:
                    if NOME.lower() in f.read().lower():
                        names.append(os.path.relpath(p, ROOT))
            except UnicodeDecodeError:
                pass
    if missing or names:
        if missing:
            print("Manca la riga SPDX in %d file:" % len(missing))
            for m in missing:
                print("  ", m)
        if names:
            print("Nome e cognome trovati in %d file (usare ernestomicco2026-cell):" % len(names))
            for m in names:
                print("  ", m)
        sys.exit(1)
    print("SPDX e nome: tutto a posto")


if __name__ == "__main__":
    main()
