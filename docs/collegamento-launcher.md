# Collegamento MG4 Radio ↔ MG4 Launcher (contratto, versione 1)

Da MG4 Radio 0.1.9. Quando MG4 Radio è installata, il launcher prende da lei stazione, nome, preferite, loghi e
comandi, così home e app mostrano sempre la stessa cosa. Senza MG4 Radio il launcher fa da solo come oggi.

## Come capire se c'è
- Pacchetto `com.mg4.radio` installato con il meta-data `mg4.radio_collegamento` = 1 (versione del contratto).
- `Settings.Global mg4_radio_attiva` resta com'è: 1 = il tasto Radio del launcher apre MG4 Radio.

## Permesso
- `com.mg4.radio.permission.COLLEGAMENTO`, protectionLevel `signature`: lo hanno solo le app firmate con la stessa
  chiave di piattaforma (i launcher MG4). Il launcher deve dichiarare
  `<uses-permission android:name="com.mg4.radio.permission.COLLEGAMENTO" />`.

## Provider (sola lettura)
Authority `com.mg4.radio.collegamento`. Chi legge fa leggere la radio a MG4 Radio anche a schermata chiusa per i 60 s
successivi; senza letture MG4 Radio non legge niente in sottofondo. Il provider risponde anche prima dello sblocco
dell'utente, ma i loghi arrivano solo dopo lo sblocco.

### content://com.mg4.radio.collegamento/stato
Una riga. Colonne:

| colonna | tipo | significato |
|---|---|---|
| banda | testo | `FM`, `DAB`, oppure vuoto se nessuna stazione |
| frequenza | intero | kHz in FM (es. 101500), 0 in DAB |
| sid, eid, indice, canale | intero | identificativi DAB (0 in FM) |
| nome | testo | nome già pulito, come lo mostra MG4 Radio (vuoto = solo frequenza) |
| testo | testo | RDS RadioText o DLS del DAB |
| in_riproduzione | intero | 1 suona, 0 in pausa |
| preferita | intero | 1 se è tra le preferite |
| logo | testo | uri `content://com.mg4.radio.collegamento/logo/<chiave>` oppure vuoto |
| genere | testo | `notizie`, `sport`, `parlato`, `pop`, `rock`, `classica`, `jazz`, `musica`, `traffico` o vuoto |
| pty | intero | codice PTY della stazione |
| pronta | intero | 1 se la radio risponde |

### content://com.mg4.radio.collegamento/preferite
Una riga per preferita, nell'ordine di MG4 Radio: `posizione`, `nome`, `banda`, `frequenza`, `sid`, `eid`, `indice`,
`canale`, `logo`.

### content://com.mg4.radio.collegamento/logo/<chiave>
Il file del logo (openFile, solo modalità `r`), con lo stesso abbinamento della schermata di MG4 Radio (AbbinaLogo:
nome esatto, alias del pacchetto, inizio di parola sicuro; poi il logo DAB salvato). Si usa l'uri della colonna `logo`.

### Notifiche
`notifyChange` su `/stato` e `/preferite` a ogni cambio, al più una volta ogni 250 ms. Basta registrare un
ContentObserver e rileggere.

## Comandi
Broadcast esplicito a `com.mg4.radio` (ricevitore `com.mg4.radio.Comandi`, protetto dallo stesso permesso), azione
`com.mg4.radio.action.COMANDO`. Extra:

| extra | valori |
|---|---|
| cmd | `play`, `pausa`, `avanti`, `indietro`, `cerca_su`, `cerca_giu`, `preferita_succ`, `preferita_prec`, `sintonizza` |
| banda | `FM` o `DAB` (solo per `sintonizza`) |
| frequenza | kHz, intero (`sintonizza` FM) |
| sid | identificativo DAB, long (`sintonizza` DAB: la stazione deve essere negli elenchi di MG4 Radio) |
| rispondi_a | pacchetto a cui mandare l'esito (facoltativo) |
| id | testo libero, restituito nell'esito (facoltativo) |

Si eseguono come i tasti dell'app, con le stesse regole e protezioni. `play` e `pausa` non fanno niente se la radio è già
in quello stato. `cerca_su` e `cerca_giu` fanno quello che fa il tasto «Aggiorna» dell'app sulla banda in onda (su
SWI69/SWI132 la ricerca FM ferma la musica: il tocco sul launcher vale come conferma). `preferita_succ` e
`preferita_prec` girano in cerchio sulle preferite nell'ordine di MG4 Radio.

### Esito
Broadcast `com.mg4.radio.action.ESITO` al pacchetto di `rispondi_a`, mandato con il permesso (solo chi lo ha lo riceve).
Extra: `cmd`, `id`, `esito` = `riuscito` | `rifiutato` | `non_pronta`, `motivo` (testo, in italiano).

## Regole
- Nessun dato personale nel provider; mai la posizione.
- In marcia niente di diverso da oggi: i comandi seguono le stesse regole dei tasti dell'app.
- Se nessun launcher usa il contratto, MG4 Radio si comporta come prima.
- Nei log di MG4 Radio: `collegamento.launcher` (chi si collega, prima lettura, comandi del giorno) e
  `verifica.collegamento`.
