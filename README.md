# MG4 Radio

<p align="center"><img src="docs/hero.png" alt="MG4 Radio sull'infotainment MG4, tema notte e giorno, con l'icona scura e chiara (simulazione) · MG4 Radio on the MG4 infotainment, night and day theme, with the dark and light icon (mock-up)" width="100%"></p>

<p align="center">
<b>Radio FM e DAB con la grafica MG4 per l'infotainment MG4: SWI68, SWI69, SWI132 e SWI133</b><br>
<i>FM and DAB radio with the MG4 look for the MG4 infotainment: SWI68, SWI69, SWI132 and SWI133</i>
</p>

<p align="center">
<a href="releases/MG4Radio-0.1.8.apk"><img alt="Scarica / Download 0.1.8 ALPHA" src="https://img.shields.io/badge/Scarica%20%2F%20Download-0.1.8%20ALPHA-2ea44f?style=for-the-badge&logo=android&logoColor=white"></a>
<a href="https://paypal.me/ErnestoMicco?locale.x=it_IT&country.x=IT"><img alt="Sostieni il progetto con PayPal · Support the project with PayPal" src="https://img.shields.io/badge/Sostieni%20%2F%20Support-PayPal-0070BA?style=for-the-badge&logo=paypal&logoColor=white"></a>
</p>

<p align="center">
🇮🇹 <a href="#italiano">Italiano</a> · 🇬🇧 <a href="#english">English</a> ·
<a href="#versioni">Novità</a> / <a href="#changelog">What's new</a>
</p>

> ⚠️ **Compatibilità / Compatibility:** **un unico APK** per **SWI68 SAIC 1.0+** (anche DBI68), **SWI69 Color Radio**,
> **SWI132** e **SWI133**: il software dell'auto si riconosce da solo. Versione **ALPHA, molto acerba**, provata finora
> su poche auto SWI68, SWI69 e SWI133.
> <br>**One APK** for **SWI68 SAIC 1.0+** (DBI68 too), **SWI69 Color Radio**, **SWI132** and **SWI133**: the car software
> is detected by itself. **ALPHA version, very early**, tested so far on a few SWI68, SWI69 and SWI133 cars.

> [!CAUTION]
> **Progetto amatoriale e non ufficiale**, non affiliato a MG Motor o SAIC Motor. Usa il servizio radio originale
> dell'auto senza modificarlo: installala e usala **a tuo rischio**. Può far decadere la garanzia dell'infotainment.
>
> **Hobby project, not official**, not affiliated with MG Motor or SAIC Motor. It uses the car's original radio service
> without changing it: install and use it **at your own risk**. It may void the infotainment warranty.

---

## Schermate / Screenshots

<table>
<tr>
<td width="50%" valign="top"><img src="docs/in-onda-0.1.8-fm-notte.png" alt="In onda FM (notte) · Now playing FM (night)" width="100%"><br>
<sub><b>In onda</b>: logo, nome, frequenza, testo RDS, comandi grandi e preferiti in basso · <i><b>Now playing</b>: logo, name, frequency, RDS text, big controls and favourites at the bottom</i></sub></td>
<td width="50%" valign="top"><img src="docs/in-onda-0.1.8-dab-giorno.png" alt="In onda DAB (giorno) · Now playing DAB (day)" width="100%"><br>
<sub><b>DAB</b>: canale, multiplex, testo e immagine della stazione; elenco sempre a destra · <i><b>DAB</b>: channel, ensemble, text and station image; list always on the right</i></sub></td>
</tr>
<tr>
<td width="50%" valign="top"><img src="docs/piu-ascoltate-0.1.8-notte.png" alt="Più ascoltate (notte) · Most played (night)" width="100%"><br>
<sub><b>Più ascoltate</b>: senza preferiti la striscia mostra le stazioni che ascolti di più · <i><b>Most played</b>: with no favourites the strip shows the stations you listen to most</i></sub></td>
<td width="50%" valign="top"><img src="docs/radio-non-pronta-0.1.8-giorno.png" alt="Radio non pronta (giorno) · Radio not ready (day)" width="100%"><br>
<sub><b>Radio non pronta</b>: il motivo, Riprova e Radio originale · <i><b>Radio not ready</b>: the reason, Retry and Original radio</i></sub></td>
</tr>
<tr>
<td width="50%" valign="top"><img src="docs/impostazioni-0.1.8-radio-notte.png" alt="Impostazioni Radio (notte) · Radio settings (night)" width="100%"><br>
<sub><b>Impostazioni</b> come nel launcher: AF, TA, regionale, EON, DAB-FM dove l'auto li permette · <i><b>Settings</b> as in the launcher: AF, TA, regional, EON, DAB-FM where the car allows them</i></sub></td>
<td width="50%" valign="top"><img src="docs/apertura-0.1.8-giorno.png" alt="Apertura (giorno) · Opening (day)" width="100%"><br>
<sub><b>Apertura</b>: al posto della radio originale solo dopo la verifica · <i><b>Opening</b>: instead of the original radio only after the check</i></sub></td>
</tr>
<tr>
<td width="50%" valign="top"><img src="docs/officina-0.1.8-notte.png" alt="Sistema con la modalità officina (notte) · System with service mode (night)" width="100%"><br>
<sub><b>Sistema</b>: aggiornamenti, log, controllo funzioni, modalità officina, Licenza e Disinstalla · <i><b>System</b>: updates, logs, function check, service mode, License and Uninstall</i></sub></td>
<td width="50%" valign="top"><img src="docs/novita-0.1.8-giorno.png" alt="Finestra Novità (giorno) · What's new window (day)" width="100%"><br>
<sub><b>Novità</b>: dopo un aggiornamento, una volta per versione · <i><b>What's new</b>: after an update, once per version</i></sub></td>
</tr>
</table>

<sub>Simulazioni della grafica, valori di esempio · <i>Design mock-ups, example values.</i></sub>

---

## Italiano

### Cosa fa

MG4 Radio è una radio FM e DAB con la grafica del launcher MG4. Non ha una radio sua: parla con il **servizio radio
originale** dell'auto, lo stesso dell'app radio di serie, e non lo modifica mai.

- **In onda**: logo, nome, frequenza o canale DAB, testo RDS o DAB, immagine DAB dove l'auto la dà. Comandi grandi:
  preferito, precedente, play e pausa, successiva, Aggiorna.
- **FM e DAB** in alto a sinistra ed **elenco sempre a destra** con Preferiti, FM e DAB.
- **Preferiti condivisi con il launcher MG4**. Su SWI69 e SWI132 stanno nella cartella comune `MG4` insieme all'elenco DAB.
- **Loghi** dagli stessi pacchetti del launcher: in Wi-Fi si scaricano da soli, con i dati dell'auto prima si chiede.
- **Al posto dell'app radio originale**, ma solo dopo una verifica riuscita su quella versione della radio.
- **Modalità officina** per 1, 3 o 7 giorni: si apre la radio originale, poi tutto torna da solo.
- **Impostazioni** come nel launcher, tema giorno e notte, **8 lingue**.

### Sicurezza

- Il servizio radio originale non viene mai modificato e i suoi dati non vengono mai cancellati.
- I comandi partono solo da un tuo tocco o dalla verifica; a schermata chiusa MG4 Radio non legge niente.
- All'accensione non fa partire la radio da sola.
- In marcia le impostazioni non si aprono.

### Installazione

**Da MG4 Store**: cercala in [MG4 Store](https://github.com/ernestomicco2026-cell/store) e tocca **Installa**.

**Da chiavetta USB**
1. Scarica l'APK con il pulsante in alto e copialo su una chiavetta **FAT32** o **exFAT**.
2. Nell'auto apri un file manager e tocca l'APK.
3. Se Android lo chiede, attiva **Consenti da questa fonte**, torna indietro e tocca **Installa**.

**Da computer, con [adb](https://developer.android.com/tools/releases/platform-tools)**

```bash
adb install -r -f MG4Radio-0.1.8.apk
```

Alla prima apertura MG4 Radio attiva da sola il suo servizio di accessibilità: serve solo a sapere quando si apre l'app
radio originale, non legge lo schermo. Per la cartella comune servono launcher SWI68 1.4.0, SWI69 0.7.0, SWI132 0.6.0,
SWI133 0.6.0 o più recenti.

### Aggiornamenti

MG4 Radio controlla da sola se c'è una versione nuova. In **Wi-Fi** la scarica e la installa; con la **connessione dati
dell'auto** prima chiede, dicendo quanto pesa. Si scarica e si aggiorna anche da **MG4 Store**.

### Tornare all'app originale

- **Per un momento:** pulsante **Apri** in Impostazioni → Apertura (per 2 minuti l'originale non viene coperta).
- **Per l'assistenza:** Impostazioni → Sistema → **Modalità officina**, per 1, 3 o 7 giorni.
- **Sempre:** spegni l'interruttore in Impostazioni → Apertura.
- **Disinstallare:** Impostazioni → Sistema → **Disinstalla**: l'originale torna subito. Se non riesce, disinstallala da MG4 Store.

### Segnalare un problema

Tocca **Invia** in Impostazioni → Sistema (nessun dato personale), poi apri una
[segnalazione](https://github.com/ernestomicco2026-cell/MG4-Radio/issues) o scrivi nel gruppo Telegram, dicendo il
software dell'auto (per esempio SWI68 R69) e cosa è successo.

### Sostieni il progetto

MG4 Radio è e resterà **gratuita**. Se ti è utile puoi lasciare un'offerta **volontaria**, senza importo minimo: anche
**2 €** sono un aiuto prezioso. Lo sono anche una stella al repository o una segnalazione. Grazie!

[![Offrimi un caffè con PayPal](https://img.shields.io/badge/Offrimi%20un%20caff%C3%A8-PayPal-0070BA?style=for-the-badge&logo=paypal&logoColor=white)](https://paypal.me/ErnestoMicco?locale.x=it_IT&country.x=IT)

### Versioni

#### 0.1.8

**Correzioni**
- Corretto l'arresto dell'app all'accensione dell'auto: prima che il sistema sbloccasse la memoria dell'utente, MG4 Radio
  leggeva le impostazioni della modalità officina e si chiudeva. Ora officina, Novità e tema stanno nella memoria
  disponibile fin dall'accensione (quelle già salvate si spostano da sole). Cartella comune, loghi, aggiornamenti e
  verifica partono dopo lo sblocco. La pausa ricordata all'accensione funziona come prima.

Versioni precedenti: [CHANGELOG.md](CHANGELOG.md).

---

## English

### Features

MG4 Radio is an FM and DAB radio with the MG4 launcher look. It has no radio of its own: it talks to the car's
**original radio service**, the same one the stock radio app uses, and never changes it.

- **Now playing**: logo, name, frequency or DAB channel, RDS or DAB text, DAB image where the car provides it. Big
  controls: favourite, previous, play and pause, next, Refresh.
- **FM and DAB** at the top left and a **list always on the right** with Favourites, FM and DAB.
- **Favourites shared with the MG4 launcher**. On SWI69 and SWI132 they live in the shared `MG4` folder with the DAB list.
- **Logos** from the same packs as the launcher: on Wi-Fi they download by themselves, on the car's data it asks first.
- **Instead of the original radio app**, but only after a passed check on that radio version.
- **Service mode** for 1, 3 or 7 days: the original radio opens, then everything comes back by itself.
- **Settings** as in the launcher, day and night theme, **8 languages**.

### Safety

- The original radio service is never changed and its data is never deleted.
- Commands only start from your tap or from the check; with the screen closed MG4 Radio reads nothing.
- At power-on it does not start the radio by itself.
- Settings do not open while driving.

### Installation

**From MG4 Store**: look for it in [MG4 Store](https://github.com/ernestomicco2026-cell/store) and tap **Install**.

**From a USB stick**
1. Download the APK with the button at the top and copy it to a **FAT32** or **exFAT** stick.
2. In the car open a file manager and tap the APK.
3. If Android asks, turn on **Allow from this source**, go back and tap **Install**.

**From a computer, with [adb](https://developer.android.com/tools/releases/platform-tools)**

```bash
adb install -r -f MG4Radio-0.1.8.apk
```

On first opening MG4 Radio turns on its accessibility service by itself: it is only used to know when the original radio
app opens, it does not read the screen. The shared folder needs launcher SWI68 1.4.0, SWI69 0.7.0, SWI132 0.6.0, SWI133
0.6.0 or newer.

### Updates

MG4 Radio checks by itself for a new version. On **Wi-Fi** it downloads and installs it; on the **car's data
connection** it asks first, telling you the size. It can also be downloaded and updated from **MG4 Store**.

### Back to the original app

- **For a moment:** **Open** button in Settings → Opening (the original is not covered for 2 minutes).
- **For servicing:** Settings → System → **Service mode**, for 1, 3 or 7 days.
- **For good:** turn off the switch in Settings → Opening.
- **Uninstall:** Settings → System → **Uninstall**: the original is back straight away. If it fails, uninstall it from MG4 Store.

### Reporting a problem

Tap **Send** in Settings → System (no personal data), then open an
[issue](https://github.com/ernestomicco2026-cell/MG4-Radio/issues) or write in the Telegram group, telling the car
software (for example SWI68 R69) and what happened.

### Support the project

MG4 Radio is and will stay **free**. If you find it useful you can leave a **voluntary** donation, with no minimum
amount: even **€2** is a real help. So is a star on the repository or a bug report. Thank you!

[![Buy me a coffee with PayPal](https://img.shields.io/badge/Buy%20me%20a%20coffee-PayPal-0070BA?style=for-the-badge&logo=paypal&logoColor=white)](https://paypal.me/ErnestoMicco?locale.x=it_IT&country.x=IT)

### Changelog

#### 0.1.8

**Fixes**
- Fixed the app crash at power-on: before the system unlocked the user's storage, MG4 Radio read the service mode
  settings and crashed. Service mode, What's new and theme now live in the storage available from power-on (values
  already saved move by themselves). Shared folder, logos, updates and the check start after unlocking. The pause
  remembered at power-on works as before.

Earlier versions: [CHANGELOG.md](CHANGELOG.md).

---

## Licenza / License

**IT:** MG4 Radio è software libero: il codice di questo repository è pubblicato con licenza [GNU GPL-3.0 o successive (GPL-3.0-or-later)](LICENSE). Puoi usarlo, studiarlo, modificarlo e ridistribuirlo, a condizione di mantenere la stessa licenza, i crediti e il codice sorgente pubblico. È fornito senza alcuna garanzia. Copyright © 2026 ernestomicco2026-cell e gli autori dei contributi. Marchi, loghi, file e materiali di terzi (compresi quelli di MG e SAIC) restano dei rispettivi proprietari.

**EN:** MG4 Radio is free software: the code in this repository is released under the [GNU GPL-3.0 or later (GPL-3.0-or-later)](LICENSE) license. You may use, study, modify and redistribute it, provided you keep the same license, the credits and the source code public. It comes with no warranty. Copyright © 2026 ernestomicco2026-cell and the authors of the contributions. Third-party trademarks, logos, files and materials (including those of MG and SAIC) belong to their owners.
