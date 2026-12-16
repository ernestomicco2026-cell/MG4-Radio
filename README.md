# MG4 Radio

<p align="center"><img src="docs/hero.png" alt="MG4 Radio per l'infotainment MG4, tema notte e giorno (dati di prova) · MG4 Radio for the MG4 infotainment, night and day theme (test data)" width="100%"></p>

<p align="center">
<b>Radio FM e DAB con la grafica MG4 per l'infotainment MG4: SWI68, SWI69, SWI132 e SWI133</b><br>
<i>FM and DAB radio with the MG4 look for the MG4 infotainment: SWI68, SWI69, SWI132 and SWI133</i>
</p>

<p align="center">
<a href="releases/MG4Radio-0.1.4.apk"><img alt="Scarica / Download 0.1.4 ALPHA" src="https://img.shields.io/badge/Scarica%20%2F%20Download-0.1.4%20ALPHA-0B6BCB?style=for-the-badge&logo=android&logoColor=white"></a>
<a href="https://paypal.me/ErnestoMicco?locale.x=it_IT&country.x=IT"><img alt="Sostieni il progetto con PayPal · Support the project with PayPal" src="https://img.shields.io/badge/Sostieni%20%2F%20Support-PayPal-0070BA?style=for-the-badge&logo=paypal&logoColor=white"></a>
</p>

<p align="center">
🇮🇹 <a href="#italiano">Italiano</a> · 🇬🇧 <a href="#english">English</a> ·
<a href="#versioni">Versioni</a> / <a href="#changelog">Changelog</a>
</p>

> [!WARNING]
> **Versione ALPHA, molto acerba.** Provata finora su poche auto SWI68, SWI69 e SWI133. Installala solo se sai come
> toglierla e se ti va di mandare i log.
>
> **ALPHA version, very early.** Tested so far on a few SWI68, SWI69 and SWI133 cars. Install it only if you know how to
> remove it and are happy to send logs.

> ⚠️ **Compatibilità / Compatibility:** **un unico APK** per **SWI68 SAIC 1.0+** (anche DBI68), **SWI69 Color Radio**,
> **SWI132** e **SWI133**: il software dell'auto si riconosce da solo · **one APK** for **SWI68 SAIC 1.0+** (DBI68 too),
> **SWI69 Color Radio**, **SWI132** and **SWI133**: the car software is detected by itself.

> [!CAUTION]
> **Progetto amatoriale, sperimentale e non ufficiale**: non è affiliato né approvato da MG Motor o SAIC Motor. Usa il
> servizio radio originale dell'auto senza modificarlo: installalo e usalo **a tuo rischio**. Può far decadere la
> garanzia dell'infotainment; nessuna responsabilità dell'autore per danni o problemi. I nomi MG / MG4 servono solo a
> indicare l'auto compatibile.
>
> **Hobby project, experimental and not official**: not affiliated with or endorsed by MG Motor or SAIC Motor. It uses
> the car's original radio service without changing it: install and use it **at your own risk**. It may void the
> infotainment warranty; no liability of the author for damage or problems. The MG / MG4 names only identify the
> compatible car.

---

## Schermate / Screenshots

<table>
<tr>
<td width="50%" valign="top"><img src="docs/1-in-onda-fm-notte.png" alt="In onda FM" width="100%"><br>
<sub><b>In onda</b>: FM e DAB grandi, logo come nel launcher, preferiti sempre a destra · <i><b>Now playing</b>: big FM and DAB, logo as in the launcher, favourites always on the right</i></sub></td>
<td width="50%" valign="top"><img src="docs/2-in-onda-dab-giorno.png" alt="In onda DAB" width="100%"><br>
<sub><b>DAB</b>: ensemble, testo e copertina della stazione, elenco con Aggiorna · <i><b>DAB</b>: ensemble, text and station artwork, list with Refresh</i></sub></td>
</tr>
<tr>
<td width="50%" valign="top"><img src="docs/3-radio-non-pronta-notte.png" alt="Radio non pronta" width="100%"><br>
<sub><b>Radio non pronta</b>: perché, Riprova e Radio originale · <i><b>Radio not ready</b>: why, Retry and Original radio</i></sub></td>
<td width="50%" valign="top"><img src="docs/4-impostazioni-1-radio-giorno.png" alt="Impostazioni Radio" width="100%"><br>
<sub><b>Impostazioni</b> come nel launcher: Radio (AF, TA, regionale, EON, DAB-FM dove l'auto li permette) · <i><b>Settings</b> as in the launcher: Radio (AF, TA, regional, EON, DAB-FM where the car allows them)</i></sub></td>
</tr>
<tr>
<td width="50%" valign="top"><img src="docs/4-impostazioni-3-apertura-notte.png" alt="Apertura" width="100%"><br>
<sub><b>Apertura</b>: al posto della radio originale solo dopo la verifica · <i><b>Opening</b>: instead of the original radio only after the check</i></sub></td>
<td width="50%" valign="top"><img src="docs/4-impostazioni-5-sistema-giorno.png" alt="Sistema" width="100%"><br>
<sub><b>Sistema</b>: aggiornamenti, log, controllo funzioni, Disinstalla · <i><b>System</b>: updates, logs, function check, Uninstall</i></sub></td>
</tr>
</table>

<sub>Schermate generate con dati di prova (Robolectric, 1920×720): stazioni e loghi inventati · <i>Screenshots made with test data (Robolectric, 1920×720): made-up stations and logos</i></sub>

---

## Italiano

### Cosa fa

MG4 Radio è una radio FM e DAB con la grafica del launcher MG4. Non ha una radio sua: parla con il **servizio radio
originale** dell'auto, lo stesso che usa l'app radio di serie, e non lo modifica mai.

- **In onda**: logo della stazione nel riquadro come nel launcher, nome, frequenza o canale DAB, testo RDS o DAB,
  copertina DAB e segnale dove l'auto li dà. Comandi grandi: precedente, play e pausa, successiva, preferito.
- **FM e DAB** grandi in alto a sinistra, per cambiare banda con un tocco.
- **Elenco sempre a destra** con i filtri Preferiti, FM e DAB: tocchi una stazione e parte, tocchi la stella e va nei
  preferiti.
- **Preferiti condivisi con il launcher MG4**: sono gli stessi. Su SWI68 e SWI133 li tiene il servizio radio; su SWI69 e
  SWI132, dove il servizio non li dà, stanno nella cartella comune `MG4` insieme all'elenco DAB delle stazioni
  ascoltate.
- **Loghi delle stazioni** dagli stessi pacchetti del launcher, nella stessa cartella `MG4/loghi`: quelli che mancano o
  sono vecchi si scaricano da soli in Wi-Fi. Con la connessione dati dell'auto prima si chiede, col peso.
- **Impostazioni** come nel launcher: Radio, Loghi, Apertura, Aspetto e lingua, Sistema. Le voci che l'auto non permette
  non si vedono (per esempio su SWI69 e SWI132 le impostazioni RDS si cambiano solo nell'app originale).
- **Tema** giorno e notte come il launcher, oppure Chiaro o Scuro. **8 lingue**: italiano, inglese, spagnolo, tedesco,
  portoghese, francese, turco e polacco.

Da dove arrivano i dati:

| Software | App radio originale | Servizio usato |
|---|---|---|
| SWI68, SWI133 | com.saicmotor.hmi.radio | servizio radio SAIC (com.saicmotor.service.radio) |
| SWI69, SWI132 | com.saicmotor.radio | servizio radio dentro l'app (IRadioManager e sessione multimediale) |

### Sicurezza

- Il servizio radio originale **non viene mai modificato**, e i suoi dati non vengono mai cancellati.
- Nessun comando che scrive i promemoria DAB: sulle radio SAIC un promemoria vuoto fa cadere il servizio.
- Radio vecchie (R40-R59): MG4 Radio non avvia il servizio da sola, aspetta 30 secondi prima del primo comando e, se il
  servizio si riavvia più volte, lo lascia stare fino alla prossima accensione.
- I comandi partono solo da un tuo tocco o dalla verifica. A schermata chiusa MG4 Radio non legge niente.
- In marcia le impostazioni non si aprono.
- Su SWI69 e SWI132 «Aggiorna» sull'FM fa la ricerca della radio originale, che ferma la musica: prima si chiede.

### App radio originale

L'app originale **non viene modificata né disattivata**. MG4 Radio si apre al suo posto solo dopo una **verifica
automatica** riuscita su quella versione del servizio radio:

1. auto ferma in **P**, radio già in onda, almeno 3 minuti dopo l'accensione e mai con MG4 Voice attivo;
2. legge stazione ed elenco;
3. passa alla stazione successiva e controlla che cambi;
4. torna alla stazione di partenza e controlla che ci sia arrivata.

Se la verifica non riesce resta l'originale (al massimo 3 tentativi automatici per versione). Si può rifare da
Impostazioni → Apertura → **Verifica ora**. Quando la verifica è riuscita MG4 Radio scrive la chiave `mg4_radio_attiva`,
così anche il launcher MG4 sa che può aprirla.

- Interruttore **«Apri MG4 Radio al posto dell'originale»** in Apertura.
- Pulsante **«Apri»** dell'app radio originale: la apre e per 2 minuti non la copre.
- Protezione anti-ciclo: se l'originale si riapre troppe volte di seguito, la sostituzione si ferma per 2 minuti.

### Installazione

```bash
adb install -r -f MG4Radio-0.1.4.apk
```

L'APK è firmato con la chiave di piattaforma, come le altre app MG4. Alla prima apertura MG4 Radio attiva da sola il suo
servizio di accessibilità (serve solo per sapere quando si apre l'app radio originale, non legge lo schermo).

Per usare la cartella comune con il launcher servono le versioni del launcher che la conoscono: SWI68 1.4.0, SWI69
0.7.0, SWI132 0.6.0, SWI133 0.6.0 o più recenti.

### Aggiornamenti

MG4 Radio controlla da sola gli aggiornamenti. In **Wi-Fi** li scarica e li installa da sola, a schermata chiusa. Con la
**connessione dati dell'auto** prima chiede, dicendo quanto pesa l'aggiornamento (l'auto ha pochi MB). Si può
controllare anche a mano: Impostazioni → Sistema → **Controlla**.

### Tornare all'app originale

Spegni l'interruttore in Impostazioni → Apertura, oppure Impostazioni → Sistema → **Disinstalla** (la chiave
`mg4_radio_attiva` torna a 0 e l'originale torna subito), oppure:

```bash
adb uninstall com.mg4.radio
```

### Segnalare un problema

Impostazioni → Sistema → **Invia** (nessun dato personale: niente telaio, posizione o contatti). Poi scrivi nel gruppo
Telegram o apri una issue, dicendo il software dell'auto (es. SWI68 R69) e cosa è successo.

### Sostieni il progetto

MG4 Radio è e resterà **gratuita**. Se ti è utile e ti va di contribuire alle ore passate a svilupparla e provarla in
auto, puoi lasciare un'offerta: è del tutto **volontaria** e **non c'è un importo minimo**, puoi donare quello che vuoi.
Anche una stella al repository o una segnalazione di un problema sono un aiuto prezioso. Grazie!

Anche solo **2 €** sono un aiuto prezioso per continuare a sviluppare e provare in auto le nuove versioni.

[![Offrimi un caffè con PayPal](https://img.shields.io/badge/Offrimi%20un%20caff%C3%A8-PayPal-0070BA?style=for-the-badge&logo=paypal&logoColor=white)](https://paypal.me/ErnestoMicco?locale.x=it_IT&country.x=IT)

### Versioni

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

---

## English

### Features

MG4 Radio is an FM and DAB radio with the MG4 launcher look. It has no radio of its own: it talks to the car's
**original radio service**, the same one the stock radio app uses, and never changes it.

- **Now playing**: station logo in a tile as in the launcher, name, frequency or DAB channel, RDS or DAB text, DAB
  artwork and signal where the car provides them. Big controls: previous, play and pause, next, favourite.
- **FM and DAB** in big buttons at the top left, to switch band with one tap.
- **List always on the right** with the Favourites, FM and DAB filters: tap a station to play it, tap the star to add
  it to the favourites.
- **Favourites shared with the MG4 launcher**: they are the same. On SWI68 and SWI133 the radio service keeps them; on
  SWI69 and SWI132, where the service does not provide them, they live in the shared `MG4` folder together with the DAB
  list of the stations you listened to.
- **Station logos** from the same packs as the launcher, in the same `MG4/loghi` folder: missing or old ones download by
  themselves on Wi-Fi. On the car's data connection it asks first, with the size.
- **Settings** as in the launcher: Radio, Logos, Opening, Look and language, System. Items the car does not allow are
  hidden (for example on SWI69 and SWI132 the RDS settings can only be changed in the original app).
- Day and night **theme** like the launcher, or Light or Dark. **8 languages**: Italian, English, Spanish, German,
  Portuguese, French, Turkish and Polish.

Where the data comes from:

| Software | Original radio app | Service used |
|---|---|---|
| SWI68, SWI133 | com.saicmotor.hmi.radio | SAIC radio service (com.saicmotor.service.radio) |
| SWI69, SWI132 | com.saicmotor.radio | radio service inside the app (IRadioManager and media session) |

### Safety

- The original radio service is **never changed** and its data is never deleted.
- No command that writes DAB reminders: on SAIC radios an empty reminder makes the service crash.
- Old radios (R40-R59): MG4 Radio does not start the service by itself, waits 30 seconds before the first command and,
  if the service restarts several times, leaves it alone until the next start-up.
- Commands only start from your tap or from the check. With the screen closed MG4 Radio reads nothing.
- Settings do not open while driving.
- On SWI69 and SWI132 «Refresh» on FM runs the original radio's search, which stops the music: it asks first.

### Original radio app

The original app is **neither changed nor disabled**. MG4 Radio opens in its place only after an **automatic check**
passed on that version of the radio service:

1. car stopped in **P**, radio already playing, at least 3 minutes after start-up and never with MG4 Voice active;
2. it reads the station and the list;
3. it moves to the next station and checks that it changes;
4. it goes back to the starting station and checks that it got there.

If the check fails the original stays (at most 3 automatic tries per version). You can run it again from Settings →
Opening → **Check now**. Once the check has passed MG4 Radio writes the `mg4_radio_attiva` key, so the MG4 launcher also
knows it can open it.

- **«Open MG4 Radio instead of the original»** switch in Opening.
- **«Open»** button for the original radio app: it opens it and does not cover it for 2 minutes.
- Anti-loop protection: if the original reopens too many times in a row, the replacement stops for 2 minutes.

### Installation

```bash
adb install -r -f MG4Radio-0.1.4.apk
```

The APK is signed with the platform key, like the other MG4 apps. On first opening MG4 Radio turns on its accessibility
service by itself (it is only used to know when the original radio app opens, it does not read the screen).

The shared folder with the launcher needs launcher versions that know it: SWI68 1.4.0, SWI69 0.7.0, SWI132 0.6.0,
SWI133 0.6.0 or newer.

### Updates

MG4 Radio checks for updates by itself. On **Wi-Fi** it downloads and installs them by itself, with the screen closed.
On the **car's data connection** it asks first, telling you the size of the update (the car has few MB). You can also
check by hand: Settings → System → **Check**.

### Back to the original app

Turn off the switch in Settings → Opening, or Settings → System → **Uninstall** (the `mg4_radio_attiva` key goes back
to 0 and the original is back straight away), or:

```bash
adb uninstall com.mg4.radio
```

### Reporting a problem

Settings → System → **Send** (no personal data: no VIN, location or contacts). Then write in the Telegram group or open
an issue, telling the car software (e.g. SWI68 R69) and what happened.

### Support the project

MG4 Radio is and will stay **free**. If you find it useful and would like to support the hours spent developing and
testing it in the car, you can leave a donation: it is completely **voluntary** and **there is no minimum amount**,
give what you like. A star on the repository or a bug report are a great help too. Thank you!

Even just **€2** is a real help to keep developing and testing new versions in the car.

[![Buy me a coffee with PayPal](https://img.shields.io/badge/Buy%20me%20a%20coffee-PayPal-0070BA?style=for-the-badge&logo=paypal&logoColor=white)](https://paypal.me/ErnestoMicco?locale.x=it_IT&country.x=IT)

### Changelog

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
