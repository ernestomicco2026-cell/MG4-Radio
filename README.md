# MG4 Radio

<!-- AVVISO-INIZIO (nota temporanea, da rimuovere entro il 2026-12-30) -->
> **Due parole da chi fa queste app** 🙂
>
> Queste app MG4 le faccio nel tempo libero, per passione e senza guadagnarci niente: non sono un programmatore di mestiere, e anzi ci metto anche dei soldi miei. In queste settimane ci ho messo tante ore, tolte al riposo e alle mie cose.
>
> Un chiarimento sul codice, perché voglio essere trasparente. Una parte legata all'avvio del launcher era partita dal progetto di Skittle (MG4Dash): l'avevo riadattata, ma veniva dal suo. Lavorando con l'AI mi sono fidato in buona fede e non me ne sono accorto. È stato un mio errore e mi sono scusato con lui. Skittle è stato corretto e disponibile: appena me l'ha fatto notare ho tolto e riscritto quella parte, e ho messo tutte le app sotto licenza GPL-3.0 con il suo credito, d'accordo con lui. Una cosa ci tengo a dirla: lui non mi ha mai attaccato. Le accuse sono arrivate da qualche utente, ed è soprattutto questo che mi ha amareggiato.
>
> Quel codice era nel launcher, dalle versioni di fine ottobre (SWI68 0.9.6, SWI69 0.3.9, SWI132 0.2.6, SWI133 0.2.6) fino alle ultime prima dell'aggiornamento della licenza (SWI68 1.4.5, SWI69 0.7.5, SWI132 0.6.5, SWI133 0.6.4). Nelle versioni attuali non c'è più: SWI68 2.0.0 e SWI69/SWI132/SWI133 1.0.0. Chi è aggiornato è a posto.
>
> Dietro queste app ci sono io e basta, non un'azienda. Quando sbaglio lo ammetto e correggo subito, come ho fatto stavolta. Vado avanti volentieri, perché ci tengo. Le app restano gratuite e libere (GPL-3.0), e nessuno è obbligato a usarle: chi le installa lo fa a proprio rischio. Grazie di cuore a chi capisce com'è nata questa cosa.
>
> ---
>
> **A word from the person behind these apps** 🙂
>
> I make these MG4 apps in my free time, out of passion and without earning anything from it: I'm not a professional developer, and I actually spend my own money on it. These past weeks I've put in a lot of hours, taken from my rest and my own things.
>
> A note about the code, because I want to be transparent. A part tied to the launcher's startup had come from Skittle's project (MG4Dash): I had reworked it, but it came from his. Working with AI I trusted it in good faith and didn't notice. It was my mistake, and I apologised to him. Skittle was fair and helpful: as soon as he pointed it out, I removed and rewrote that part, and I moved all the apps to the GPL-3.0 licence with credit to him, in agreement with him. One thing I want to make clear: he never attacked me. The accusations came from a few users, and that's mostly what upset me.
>
> That code was in the launcher, from the late-October versions (SWI68 0.9.6, SWI69 0.3.9, SWI132 0.2.6, SWI133 0.2.6) up to the last ones before the licence update (SWI68 1.4.5, SWI69 0.7.5, SWI132 0.6.5, SWI133 0.6.4). It's no longer in the current versions: SWI68 2.0.0 and SWI69/SWI132/SWI133 1.0.0. If you're updated, you're fine.
>
> Behind these apps there's just me, not a company. When I make a mistake I admit it and fix it right away, as I did this time. I'll keep going gladly, because I care about it. The apps stay free and open (GPL-3.0), and no one is required to use them: anyone who installs them does so at their own risk. Thank you to everyone who understands the spirit of this.
<!-- AVVISO-FINE -->

<p align="center"><img src="docs/hero.png" alt="MG4 Radio per l'infotainment MG4, tema notte e giorno (dati di prova) · MG4 Radio for the MG4 infotainment, night and day theme (test data)" width="100%"></p>

<p align="center">
<b>Radio FM e DAB con la grafica MG4 per l'infotainment MG4: SWI68, SWI69, SWI132 e SWI133</b><br>
<i>FM and DAB radio with the MG4 look for the MG4 infotainment: SWI68, SWI69, SWI132 and SWI133</i>
</p>

<p align="center">
<a href="releases/MG4Radio-0.1.7.apk"><img alt="Scarica / Download 0.1.7 ALPHA" src="https://img.shields.io/badge/Scarica%20%2F%20Download-0.1.7%20ALPHA-0B6BCB?style=for-the-badge&logo=android&logoColor=white"></a>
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
<sub><b>Sistema</b>: aggiornamenti, log, controllo funzioni, modalità officina, Licenza, Disinstalla · <i><b>System</b>: updates, logs, function check, service mode, License, Uninstall</i></sub></td>
</tr>
<tr>
<td width="50%" valign="top"><img src="docs/7-licenza-notte.png" alt="Licenza" width="100%"><br>
<sub><b>Licenza</b>: GNU GPL-3.0 o successive, codice sorgente, parti di terzi · <i><b>License</b>: GNU GPL-3.0 or later, source code, third-party parts</i></sub></td>
<td width="50%" valign="top"><img src="docs/1b-piu-ascoltate-giorno.png" alt="Più ascoltate" width="100%"><br>
<sub><b>Più ascoltate</b>: senza preferiti la striscia mostra le stazioni più ascoltate · <i><b>Most played</b>: with no favourites the strip shows the most played stations</i></sub></td>
</tr>
<tr>
<td width="50%" valign="top"><img src="docs/8-novita-corta-giorno.png" alt="Novità" width="100%"><br>
<sub><b>Novità</b>: dopo un aggiornamento, una volta per versione · <i><b>What's new</b>: after an update, once per version</i></sub></td>
<td width="50%" valign="top"><img src="docs/8-sistema-officina-attiva-notte.png" alt="Modalità officina" width="100%"><br>
<sub><b>Modalità officina</b>: radio originale per qualche giorno, poi torna tutto da solo · <i><b>Service mode</b>: original radio for a few days, then everything comes back by itself</i></sub></td>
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
adb install -r -f MG4Radio-0.1.7.apk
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

Le versioni precedenti sono in [`CHANGELOG.md`](CHANGELOG.md).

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
adb install -r -f MG4Radio-0.1.7.apk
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

Earlier versions are in [`CHANGELOG.md`](CHANGELOG.md).

---

## Licenza / License

**IT:** MG4 Radio è software libero: il codice di questo repository è pubblicato con licenza [GNU GPL-3.0 o successive (GPL-3.0-or-later)](LICENSE). Puoi usarlo, studiarlo, modificarlo e ridistribuirlo, a condizione di mantenere la stessa licenza, i crediti e il codice sorgente pubblico. È fornito senza alcuna garanzia. Copyright © 2026 ernestomicco2026-cell e gli autori dei contributi. Marchi, loghi, file e materiali di terzi (compresi quelli di MG e SAIC) restano dei rispettivi proprietari.

**EN:** MG4 Radio is free software: the code in this repository is released under the [GNU GPL-3.0 or later (GPL-3.0-or-later)](LICENSE) license. You may use, study, modify and redistribute it, provided you keep the same license, the credits and the source code public. It comes with no warranty. Copyright © 2026 ernestomicco2026-cell and the authors of the contributions. Third-party trademarks, logos, files and materials (including those of MG and SAIC) belong to their owners.
