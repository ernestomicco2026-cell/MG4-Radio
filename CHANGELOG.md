# MG4 Radio: versioni / changelog

[Italiano](#italiano) · [English](#english)

## Italiano

#### 0.1.9

**Novità**
- **Correggi la radio originale** (Impostazioni → Apertura): le correzioni della Radio Fix si installano da qui,
  solo a mano e ad auto ferma, e si torna all'originale quando vuoi. La correzione si propone solo se combacia con la
  versione esatta del servizio radio dell'auto; quelle non ancora provate hanno un avviso giallo. Se dopo
  l'installazione la radio non risponde, MG4 Radio torna da sola all'originale.
- **Collegamento con MG4 Launcher**: il launcher può prendere da MG4 Radio stazione, preferite, loghi e comandi.
- **Una sola modalità officina per tutte le app MG4**, accendibile da qui o da MG4 Store.
- **Il tema giorno e notte segue MG4 Launcher** quando c'è.
- Rispetta «Salta questa versione» di MG4 Store.
- Studio in sola lettura dell'hardware radio, solo nei log.

#### 0.1.8 (ALPHA)

**Correzioni**
- Corretto l'arresto dell'app all'accensione dell'auto: prima che il sistema sbloccasse la memoria dell'utente, MG4 Radio
  leggeva le impostazioni della modalità officina e si chiudeva. Ora officina, Novità e tema stanno nella memoria
  disponibile fin dall'accensione (quelle già salvate si spostano da sole). Cartella comune, loghi, aggiornamenti e
  verifica partono dopo lo sblocco. La pausa ricordata all'accensione funziona come prima.

#### 0.1.7 (ALPHA, molto acerba)
- **Loghi più precisi, come nel launcher 2.0.2**: il logo si sceglie solo se il nome della stazione è uguale a quello
  del logo, se ne è l'inizio esatto (almeno 4 caratteri, una parola intera, un solo logo possibile) o se il pacchetto
  ha un alias. Niente più abbinamenti «a intuito», che davano loghi sbagliati. Una stazione con la sola frequenza,
  senza nome RDS, resta senza logo. I loghi DAB salvati dall'app hanno il nome esatto della stazione e, quando si
  riscaricano i loghi, gli abbinamenti si rifanno da capo. Nuova verifica `verifica.loghi`.
- **All'accensione la radio non parte più da sola** (segnalazione su SWI133): MG4 Radio non dà mai il play da sola.
  Se la radio era in pausa quando l'auto si è spenta e all'accensione riparte da sola, MG4 Radio la rimette in pausa
  una volta, solo nei primi 2 minuti e solo se tu non hai toccato niente. Nuove righe `radio.avvio` e `verifica.avvio`.
- **Disinstallazione con la strada di MG4 Store** (segnalazione su SWI133, dove non partiva): niente più schermata di
  sistema. Prima rimette tutto com'era
  (radio originale, chiave del launcher, accessibilità); se non riesce rimette a posto l'app e dice di disinstallarla
  da MG4 Store. L'esito va sempre nel log.
- **Modalità officina**: in Impostazioni → Sistema, per 1, 3 o 7 giorni, con «Termina». In officina si apre la radio
  originale e si fermano aggiornamenti automatici e avvisi; alla scadenza torna tutto da solo, anche dopo un riavvio.
  MG4 Radio segue anche l'officina comune di MG4 Store. Nuova verifica `verifica.officina`.
- **Finestra Novità**: dopo un aggiornamento, alla prima apertura, un riquadro con le novità della versione (mai alla
  prima installazione, mai in marcia, in retromarcia o durante una chiamata). Nuova verifica `verifica.novita`.

#### 0.1.6 (ALPHA, molto acerba)
- **Copyright con il nome dell'account**: nella voce Licenza, nel README e in cima ai file di codice il copyright ora è
  «ernestomicco2026-cell e gli autori dei contributi». La prova automatica controlla anche che il nome della persona non
  compaia nel codice e nei testi.
- **Voce Licenza mai vuota**: su alcune auto i controlli fatti senza aprire la schermata trovavano i testi non ancora
  pronti e la voce Licenza risultava senza titolo. Ora i testi si preparano sempre, e se un testo manca nella lingua
  scelta si usa l'inglese, poi l'italiano. Con una lingua dell'auto non tradotta (per esempio olandese) l'app è in
  inglese. Nuova verifica `verifica.testi`.

#### 0.1.5 (ALPHA, molto acerba)
- **Aggiornamenti senza internet**: se l'auto ha la rete ma internet non risponde (nome non trovato, connessione
  rifiutata, tempo scaduto), il controllo dice «rinviato: senza internet» e riprova la volta dopo, invece di segnare un
  errore. L'errore resta solo per i problemi veri (risposta del server sbagliata, file non valido, firma o SHA-256
  diversi). Nel log al massimo una riga al giorno per lo stesso motivo.
- **X e ingranaggio come in tutte le app MG4**: riquadri con angoli 22, ingranaggio 40×40 nel colore secondario, 16 di
  spazio tra ingranaggio e X.
- **Licenza**: nuova voce in Impostazioni → Sistema, sopra «Disinstalla», con copyright, licenza GNU GPL-3.0 o
  successive, nessuna garanzia, indirizzo del codice sorgente, parti di terzi e il testo completo della licenza
  (funziona anche senza internet). Riga SPDX in cima a ogni file di codice.
- **Icone col tema**: l'icona scura resta quella dell'app, la chiara si legge dal meta-data `mg4.icona_giorno`, così
  launcher, Store e Task Manager mostrano quella giusta per il tema.

#### 0.1.4 (ALPHA, molto acerba)
- **Cartella comune più robusta**: se all'avvio la memoria non è pronta o la cartella `MG4` non si crea, MG4 Radio
  riprova da sola (dopo 30 secondi, dopo 2 minuti, poi all'apertura della schermata, al massimo 5 volte). Appena
  funziona, i preferiti e l'elenco DAB salvati nel frattempo nell'app si uniscono ai file comuni, così il launcher li vede.
- **Compilazione più chiara**: se manca la chiave di firma (`keys/platform.p12`, che non sta nel repository),
  `build.sh` si ferma subito e dice dove prenderla.
- **Icona per tema chiaro e scuro**: riquadro bianco con radio scura col tema chiaro, riquadro scuro con radio chiara col
  tema scuro, come i pannelli del launcher; riga blu nella tinta di ciascun tema.

#### 0.1.3 (ALPHA, molto acerba)
- **Grafica nuova, più piena**: nome della stazione più grande con le etichette sotto (canale o frequenza, multiplex,
  genere); in alto a destra l'immagine DAB oppure un'icona del genere della stazione (notizie, sport, musica...), se la
  stazione lo trasmette; in basso una striscia con i preferiti da toccare e scorrere.
- **Più ascoltate**: senza preferiti, la striscia mostra le stazioni che ascolti di più.
- **Aggiorna elenco** fra i comandi tondi (su SWI69 e SWI132 chiede prima conferma, perché la ricerca FM ferma la musica).
- **Radio che rifiuta i comandi**: se in onda c'è un'altra sorgente o la radio non è pronta, compare un avviso con il
  pulsante per aprire la radio originale, invece di tanti «comando non eseguito».
- Log giornaliero più chiaro quando la schermata non è stata ancora aperta in quell'accensione.

#### 0.1.2 (ALPHA, molto acerba)
- **La sostituzione funziona anche su SWI69 e SWI132**: la velocità ora si legge come nel launcher; se l'auto non la
  dà, con la marcia in P l'auto si considera ferma e la verifica può partire.

#### 0.1.1 (ALPHA, molto acerba)
- **Aggiornamenti che funzionano**: il controllo trova di nuovo `latest.json` (prima rispondeva HTTP 404); prima di
  installare si controlla sempre lo SHA-256; un errore o la rete assente scrivono una riga sola al giorno.
- **Loghi non più scaricati due volte**: MG4 Radio legge l'indice dei loghi nello stesso formato del launcher; se il
  pacchetto è già nella cartella `MG4` non lo riscarica, e se manca solo l'indice lo ricostruisce.
- **Segnale della stazione**: nessun servizio radio SWI68 passa il segnale alle altre app, quindi la tacca si vede solo
  dove il valore arriva davvero; altrove il controllo dice «non disponibile».
- **Log più corti**: i controlli compaiono una volta sola, i log a mano e giornalieri hanno solo gli eventi nuovi;
  «Invia» manda un log alla volta e per 30 secondi dice «Inviato».
- Radio vecchie (R40-R59): verifica solo con il servizio radio attivo da almeno 60 secondi; dopo un crash del promemoria
  DAB in quell'avvio niente comandi e niente verifica fino all'accensione successiva.
- Preferiti AM del launcher (SWI69/SWI132) conservati nella cartella comune.
- Icona nuova come le altre app MG4.

#### 0.1.0 (ALPHA, molto acerba)
- Prima versione: radio FM e DAB con la grafica MG4, stazione in onda a sinistra ed elenco sempre a destra con
  Preferiti, FM e DAB; comandi precedente, play e pausa, successiva, preferito.
- Usa il servizio radio originale senza modificarlo, con i codici giusti per ogni versione della radio SWI68 e SWI133;
  su SWI69 e SWI132 il servizio radio dell'app originale.
- Preferiti condivisi con il launcher MG4; su SWI69 e SWI132 preferiti ed elenco DAB nella cartella comune `MG4`.
- Loghi dagli stessi pacchetti del launcher, aggiornati da soli in Wi-Fi.
- Al posto della radio originale solo dopo la verifica automatica ad auto ferma.
- Impostazioni come nel launcher, tema giorno e notte, 8 lingue, log, aggiornamenti automatici in Wi-Fi.

## English

#### 0.1.9

**What's new**
- **Fix the original radio** (Settings → Opening): the Radio Fix corrections install from here, by hand only and with
  the car parked, and you can go back to the original whenever you want. A fix is offered only if it matches the exact
  version of the car's radio service; untested ones carry a yellow warning. If the radio stops answering after the
  installation, MG4 Radio goes back to the original by itself.
- **Link with MG4 Launcher**: the launcher can take station, favourites, logos and commands from MG4 Radio.
- **One service mode for all MG4 apps**, turned on from here or from MG4 Store.
- **The day and night theme follows MG4 Launcher** when it is there.
- Respects MG4 Store's «Skip this version».
- Read-only study of the radio hardware, in the logs only.

#### 0.1.8 (ALPHA)

**Fixes**
- Fixed the app crash at power-on: before the system unlocked the user's storage, MG4 Radio read the service mode
  settings and crashed. Service mode, What's new and theme now live in the storage available from power-on (values
  already saved move by themselves). Shared folder, logos, updates and the check start after unlocking. The pause
  remembered at power-on works as before.

#### 0.1.7 (ALPHA, very early)
- **More accurate logos, as in launcher 2.0.2**: a logo is chosen only if the station name is the same as the logo
  name, if it is its exact start (at least 4 characters, a whole word, a single possible logo) or if the pack has an
  alias. No more "best guess" matches, which gave wrong logos. A station with only its frequency and no RDS name has
  no logo. DAB logos saved by the app use the exact station name, and when logos are downloaded again the matches start
  from scratch. New check `verifica.loghi`.
- **The radio no longer starts by itself at power-on** (reported on SWI133): MG4 Radio never presses play by itself.
  If the radio was paused when the car was switched off and it starts by itself at power-on, MG4 Radio pauses it again
  once, only in the first 2 minutes and only if you have not touched anything. New lines `radio.avvio` and
  `verifica.avvio`.
- **Uninstall through the MG4 Store route** (reported on SWI133, where it did not start): no more system screen. It first puts everything back
  (original radio, launcher key, accessibility); if it fails it restores the app and tells you to uninstall it from
  MG4 Store. The result always goes to the log.
- **Service mode**: in Settings → System, for 1, 3 or 7 days, with "End". In service mode the original radio opens and
  automatic updates and notices stop; when it expires everything comes back by itself, even after a restart. MG4 Radio
  also follows the shared service mode of MG4 Store. New check `verifica.officina`.
- **What's new window**: after an update, on first opening, a box with the version's news (never on first install,
  never while driving, reversing or during a call). New check `verifica.novita`.

#### 0.1.6 (ALPHA, very early)
- **Copyright with the account name**: in the License item, in the README and at the top of the code files the
  copyright now reads «ernestomicco2026-cell and the authors of the contributions». The automatic check also makes
  sure the person's name does not appear in code and texts.
- **License item never empty**: on some cars the checks run without opening the screen found the texts not ready yet,
  so the License item had no title. Texts are now always prepared, and if a text is missing in the chosen language
  English is used, then Italian. With a car language that is not translated (e.g. Dutch) the app is in English. New
  check `verifica.testi`.

#### 0.1.5 (ALPHA, very early)
- **Updates without internet**: when the car has a network but internet does not answer (host not found, connection
  refused, timeout), the check says «postponed: no internet» and tries again next time, instead of marking an error. The
  error stays only for real problems (wrong server answer, invalid file, different signature or SHA-256). At most one log
  line per day for the same reason.
- **X and gear as in every MG4 app**: tiles with radius 22, 40×40 gear in the secondary colour, 16 between gear and X.
- **License**: new item in Settings → System, above «Uninstall», with copyright, GNU GPL-3.0 or later, no warranty,
  source code address, third-party parts and the full license text (works offline too). SPDX line at the top of every
  code file.
- **Icons following the theme**: the dark icon stays the app icon, the light one is read from the `mg4.icona_giorno`
  meta-data, so launcher, Store and Task Manager show the right one for the theme.

#### 0.1.4 (ALPHA, very early)
- **More robust shared folder**: if at start the storage is not ready or the `MG4` folder cannot be created, MG4 Radio
  tries again by itself (after 30 seconds, after 2 minutes, then when the screen opens, at most 5 times). As soon as it
  works, favourites and the DAB list saved in the app meanwhile are merged into the shared files, so the launcher sees them.
- **Clearer build**: if the signing key (`keys/platform.p12`, which is not in the repository) is missing, `build.sh`
  stops at once and says where to get it.
- **Icon for light and dark theme**: white tile with a dark radio in the light theme, dark tile with a light radio in the
  dark theme, like the launcher panels; blue line in each theme's shade.

#### 0.1.3 (ALPHA, very early)
- **New, fuller layout**: bigger station name with labels below (channel or frequency, multiplex, genre); top right the
  DAB image or an icon for the station's genre (news, sport, music...), when the station sends it; at the bottom a strip
  of favourites to tap and scroll.
- **Most played**: with no favourites, the strip shows the stations you listen to most.
- **Refresh list** among the round controls (on SWI69 and SWI132 it asks first, because the FM scan stops the music).
- **Radio refusing commands**: when another source is playing or the radio is not ready, a notice appears with a button
  to open the original radio, instead of many «command not carried out».
- Clearer daily log when the screen has not been opened yet since the car was switched on.

#### 0.1.2 (ALPHA, very early)
- **Replacement works on SWI69 and SWI132 too**: the speed is now read as in the launcher; if the car does not provide it,
  with the gear in P the car counts as stopped and the check can run.

#### 0.1.1 (ALPHA, very early)
- **Updates that work**: the check finds `latest.json` again (it answered HTTP 404 before); the SHA-256 is always
  checked before installing; an error or no network writes a single line per day.
- **Logos no longer downloaded twice**: MG4 Radio reads the logo index in the same format as the launcher; if the pack is
  already in the `MG4` folder it is not downloaded again, and if only the index is missing it is rebuilt.
- **Station signal**: no SWI68 radio service passes the signal to other apps, so the bars only show where the value
  really arrives; elsewhere the check says «not available».
- **Shorter logs**: checks appear once, manual and daily logs only carry new events; «Send» sends one log at a time and
  says «Sent» for 30 seconds.
- Old radios (R40-R59): the check runs only with the radio service up for at least 60 seconds; after a DAB reminder crash
  in that start-up, no commands and no check until the next start-up.
- AM favourites of the launcher (SWI69/SWI132) are kept in the shared folder.
- New icon like the other MG4 apps.

#### 0.1.0 (ALPHA, very early)
- First version: FM and DAB radio with the MG4 look, now playing on the left and the list always on the right with
  Favourites, FM and DAB; previous, play and pause, next, favourite.
- Uses the original radio service without changing it, with the right codes for each SWI68 and SWI133 radio version;
  on SWI69 and SWI132 the radio service of the original app.
- Favourites shared with the MG4 launcher; on SWI69 and SWI132 favourites and DAB list in the shared `MG4` folder.
- Logos from the same packs as the launcher, updated by themselves on Wi-Fi.
- In place of the original radio only after the automatic check with the car stopped.
- Settings as in the launcher, day and night theme, 8 languages, logs, automatic updates on Wi-Fi.
