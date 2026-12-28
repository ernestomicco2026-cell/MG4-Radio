# MG4 Radio: regole del progetto

## Che cos'è
- MG4 Radio (`com.mg4.radio`) è un'**unica app** per SWI68, SWI69, SWI132 e SWI133 (DBI68 si riconosce come SWI68):
  radio FM e DAB con la grafica MG4. Il modello si riconosce da solo (`Model.java`, come MG4 Clima ed Energia).
- Parla con il **servizio radio ORIGINALE**, che non si modifica mai:
  - SWI68 e SWI133: `RadioSaic.java`, servizio `com.saicmotor.service.radio` (AIDL `IRadioAppService`), codici fino al 20
    uguali ovunque, dal 21 per versione del servizio (tabella standard, spostata 3A111/35301, sconosciuta = niente
    codici dal 21 e niente sostituzione). Studio completo in `ProgettiMG4/Radio/Occorrente/studio/STUDIO.md`.
  - SWI69 e SWI132: `RadioCar.java`, IRadioManager dentro `com.saicmotor.radio` + sessione RadioMBService. Il servizio
    non dà preferiti né elenco DAB: stanno nella cartella comune (`Condivisa.java`).
- Versione **BETA** dalla 0.1.9 (decisione di Ernesto del 27/12, prima ALPHA): va scritto nel README, nell'immagine in
  cima (etichetta gialla F5B335) e nello Store (`fonti.json`: «beta»).

## Regole che non si toccano
- MAI orderProgram / cancelOrderProgram (23/24 tabella standard, 22/23 spostata): scrivono i promemoria DAB e fanno
  cadere il servizio. Mai cancellare dati del servizio radio (le riparazioni le fa solo il launcher).
- Radio vecchie (versione "RadioService.…" o apk RadioService_eh32): collegamento senza avvio (`setAutoCreate(false)`),
  nessuna chiamata nei primi 30 s dal collegamento, protezione del servizio fragile (3 morti in 60 s).
- Crash del promemoria DAB (ProgramAlarm) nel buffer crash di logcat in questo avvio (`RadioVecchia`, READ_LOGS): niente
  comandi e niente verifica fino al prossimo avvio. La verifica parte solo con il servizio radio attivo da 60 s.
- Auto ferma per la verifica (`Veicolo.stopped`): marcia P letta e velocità sotto 1 km/h; se la velocità non arriva
  (SWI69/SWI132 senza CAR_SPEED) la P basta. CAR_SPEED e CAR_POWERTRAIN l'app se li concede da sola come il launcher.
- Segnale: nessun servizio SWI68 studiato scrive `rssi` nel RadioBean; la tacca si mostra solo se arriva un valore
  diverso da 0, altrimenti «non disponibile».
- Comandi solo da un tocco dell'utente o dalla `Verifica`; nessun comando in risposta ai cambi di altre app (niente
  doppie riparazioni né comandi incrociati con launcher e MG4 Voice). Letture solo a schermata aperta, in verifica, mentre
  un launcher legge il collegamento (60 s dall'ultima lettura) o nella sorveglianza della Radio Fix.
- Su SWI69/SWI132 la ricerca FM (codice 8) ferma la musica: solo su richiesta, con conferma.

## Sostituzione dell'app originale
- `Guardiano.java` (accessibilità, solo cambi di finestra) apre MG4 Radio al posto di
  `com.saicmotor.hmi.radio/.app.RadioHomeActivity` (SWI68/133) o `com.saicmotor.radio/.view.RadioMainActivity`
  (SWI69/132) **solo dopo la verifica riuscita** su quella versione di app e servizio (`Store.isVerified`).
- `Verifica.java`: auto ferma in P, radio già sorgente in onda, almeno 60 s dall'accensione (automatica: 180 s), mai con
  MG4 Voice attivo; legge stazione ed elenco, successiva, ritorno alla partenza. Al massimo 3 tentativi automatici.
- Chiave `Settings.Global mg4_radio_attiva` = 1 solo con verifica riuscita e interruttore acceso; a 0 prima di
  disinstallare (`Guardiano.beforeUninstall`). Il launcher la legge per aprire MG4 Radio.
- L'originale non si disattiva mai. Anti-ciclo e bypass di 2 minuti come ClimaGuard.

## Novità della 0.1.7 (regole)
- Loghi (`AbbinaLogo`, classe pura, come il launcher 2.0.2): solo nome normalizzato ESATTO, ALIAS del pacchetto
  (`alias.txt`) o INIZIO di parola sicuro (logo ≥ 4 caratteri, finisce su un confine di parola, un solo candidato:
  caso «90s90s» SWI68 #81). Niente abbinamenti «furbi». Il pacchetto comune non si riscrive mai (alias compresi); i
  loghi DAB aggiunti da MG4 Radio si salvano in `_stazioni/<nome normalizzato esatto>.png`. Riscaricando i loghi si
  svuota la cache degli abbinamenti. Solo frequenza (nessun nome RDS) = nessun logo. Riga `verifica.loghi`.
- Avvio (`Avvio`, classe pura; issue MG4 Radio #1): MG4 Radio non manda mai play da sola. Stato del suono salvato a
  ogni lettura e ora dello spegnimento (`ACTION_SHUTDOWN`). Unica eccezione alla regola «nessun comando automatico»:
  se allo spegnimento era in pausa (visto al più 15 minuti prima), alla prima lettura dopo l'accensione suona, sono
  passati meno di 2 minuti, l'utente non ha dato comandi e MG4 Voice non è attivo, si rimette in pausa UNA volta.
  Righe `radio.avvio` e `verifica.avvio`.
- Disinstallazione (`Disinstalla`): `PackageInstaller.uninstall` come MG4 Store (permessi DELETE_PACKAGES), dopo
  `Guardiano.beforeUninstall`. Se non riesce: Guardiano e chiave rimessi, messaggio «Disinstalla da MG4 Store». Riga
  `disinstallazione esito` sempre nel log.
- Modalità officina: dalla 0.1.9 vale la Regola Officina comune (vedi sotto).
- Finestra Novità (regola comune del 20/12, `Novita` + `NovitaRegola` puro): come Confirm.notice del launcher SWI68
  2.0.x (riquadro 1000, angoli 28, fondo scurito 0x66000000/0xB3000000). Solo dopo un aggiornamento, una volta per
  versione, auto ferma in P, niente chiamata, niente officina. Voci in `Novita.VOCI` (2-5, testi `nv_*`). Riga
  `verifica.novita`.

## Correzione della 0.1.8 (avvio prima dello sblocco)
- L'app è directBootAware (riceve LOCKED_BOOT_COMPLETED, il Guardiano può partire prima dello sblocco): MAI memoria
  cifrata prima dello sblocco. Preferenze sempre con `Memoria.prefs(c, nome)` o `createDeviceProtectedStorageContext`
  (officina, novita, mg4radio_tema spostate una volta da `Memoria`, con `Sblocco.daSpostare`: vince la memoria protetta).
  File dell'app, cache e cartella comune solo dopo `Memoria.cifrata(c, cosa)`, che prima dello sblocco rifiuta e annota.
- Prima dello sblocco: niente cartella comune, loghi, aggiornamenti automatici, verifica automatica né sostituzione;
  il Guardiano li fa partire allo sblocco (`ACTION_USER_UNLOCKED` o controllo di ogni minuto). Righe `radio.avvio`
  (prima dello sblocco sì/no, rimandati) e `verifica.avvioBloccato`.

## Novità della 0.1.9 (regole)
- Officina comune (Regola Officina comune, `Officina` + `OfficinaStato` puro): una sola officina per tutte le app MG4.
  `Settings.Global mg4_officina_fino` (ms UTC come testo; vuota/«0»/non numerica/passata = spenta) e `mg4_officina_da`
  (pacchetto, per i log). MG4 Radio la accende (1/3/7 giorni) e la spegne («Termina» scrive «0») con
  WRITE_SECURE_SETTINGS; senza permesso solo stato e «Apri MG4 Store». La vecchia officina propria si passa una volta
  alla comune (se più lontana). In officina: radio originale (chiave mg4_radio_attiva a 0), niente aggiornamenti,
  Novità, avvisi e verifica automatica, Radio Fix tolta e rimessa alla fine. Log `officina.stato`, `verifica.officina`.
- Tema dal launcher (`TemaFonte` puro): `Settings.Global mg4_tema` = «giorno»/«notte» vince su tutto, seguito dal vivo;
  la scelta del tema si nasconde («Il tema segue MG4 Launcher») ma resta salvata. Log `tema.cambio`, `verifica.tema`.
- «Salta questa versione» dello Store: `Settings.Global mg4_salta_com.mg4.radio` = versione saltata → niente
  installazione automatica né proposta (una versione obbligatoria vince). `EsitoAggiornamento.saltata`.
- Radio Fix (`RadioFix` + `RadioFixRegole` puro), in Impostazioni → Apertura «Correggi la radio originale». Elenco
  `radiofix/radiofix.json` di QUESTO repository (dalla 0.1.10: il repo della Radio Fix è privato e dall'auto risponde
  404). Si riempie con `python3 tools/copia-radiofix.py <repo MG4-Radio-Fix-SAIC1.0>` (controlla dimensione e sha256,
  percorsi `radiofix/<nome>`); MAI APK della Radio Fix in `releases/` (lo Store li prenderebbe per versioni). Per TUTTI i modelli la patch si scarica (decisione di
  Ernesto del 27/12: niente patch dentro l'APK). Si propone solo se modello, pacchetto, versionName E sha256 dell'APK
  originale in /system (MATCH_FACTORY_ONLY) combaciano. Solo a mano, auto ferma in P, conferma; «non provata» = avviso
  giallo (F5B335). Download Wi-Fi subito, dati con ok e peso; controllo dimensione, sha256, pacchetto e firma;
  PackageInstaller (REPLACE | INTERNAL | ALLOW_DOWNGRADE); dopo: versione riletta e sorveglianza 3 minuti (2 chiusure o
  nessuna risposta in 60 s = tolta per sicurezza alla prima sosta in P, non si ripropone finché non c'è una fix più
  nuova, avviso alla prossima apertura). A ogni accensione con la patch: firmware cambiato = tolta; sorveglianza. «Torna
  all'originale» = disinstalla l'aggiornamento (resta /system). MAI disattivare servizio o app radio. Log
  `radiofix.stato/installa/ritorno`, `verifica.radiofix`.
- Collegamento col launcher (`Collegamento` provider, `Comandi` ricevitore, `CollegamentoRegole` puro): permesso
  signature `com.mg4.radio.permission.COLLEGAMENTO`, meta-data `mg4.radio_collegamento` = 1, contratto in
  `docs/collegamento-launcher.md` (non cambiarlo senza alzare la versione). Log `collegamento.launcher` (conteggio
  giornaliero), `verifica.collegamento`.
- Studio dell'hardware radio (`StudioRadio` + `StudioRadioRegole` puro): sola lettura di /sys/bus/usb/devices (MAI
  «serial»), logcat -d limitato, nomi dei file dei driver, getprop «radio/tuner/dab» senza numeri identificativi. Una
  volta per versione e poi al mese, auto accesa da 60 s e ferma in P, al più 5 s. Log `studio.moduloRadio*`,
  `verifica.moduloRadio`. Nessun comando al modulo, nessuna voce nelle impostazioni.

## Cartella comune `/sdcard/MG4/` (condivisa con i launcher)
- `loghi/<CC>/`, `loghi/indice.json`, `loghi/_stazioni/` (loghi DAB trasmessi), `radio/preferiti.json`,
  `radio/dab-elenco.json`. Formati UGUALI a quelli del launcher (`SharedMg4` del launcher SWI68 1.3.3 / SWI69 0.6.3):
  - elenchi `{"formato":1,"app":"com.mg4.radio","stazioni":[{"band":1|4,"khz","sid","eid","index","pty","type","channel","name","ensemble"}]}`;
    le voci che MG4 Radio non usa (AM, band 0) si riscrivono tali e quali;
  - `indice.json` `{"formato":1,"pacchetti":{"IT":{"versione","sha256","fonte","app","data"}}}` (la 0.1.0 scriveva
    `{"versione":1,"paesi":…}`: si legge ancora e si converte). Si scarica un pacchetto solo se manca o se la fonte ha
    una versione più nuova; pacchetto presente senza voce = indice ricostruito, niente download.
- Scritture sotto `.lock` (FileLock), file temporaneo poi rename, copia `.bak`, unione invece di sovrascrittura.
- Permesso di scrittura concesso dall'app stessa (`grantRuntimePermission`); esito nel log come
  `radio.condivisa.permesso` ✓ / … rimandata / … nuovo tentativo N di 5 / ✗. Se non si può scrivere, tutto resta nella
  memoria dell'app.
- Prova della cartella (0.1.4, `ProvaCartella` + `Tentativi`, classi pure provate sul banco): memoria `mounted`,
  `mkdirs` controllato con `isDirectory`, file di prova scritto/riletto/cancellato. Se non riesce si riprova: 30 s,
  2 minuti, poi all'apertura della schermata (al più una volta al minuto), massimo 5 per avvio; mai raffiche.
  Permesso concesso solo in questo avvio + scrittura negata = stop fino al prossimo avvio dell'app. Appena riesce,
  preferiti ed elenco DAB rimasti nella memoria dell'app si uniscono ai file comuni (`Unione`, sotto `.lock`); il file
  dell'app diventa `.unito`. Verifica nel sistema `cartella.comune`: ✗ solo dopo tutti i tentativi.
- Loghi: stessi pacchetti dei launcher (`Mg4-Launcher-<modello>/loghi/indice.json`); in Wi-Fi si scaricano da soli,
  con la connessione dati dell'auto si chiede prima col peso.

## Come rispondere
- Rispondere sempre in italiano, in modo leggibile, con spiegazioni semplici.
- Se manca qualcosa (firmware, APK, file, strumento), fermarsi e chiedere a Ernesto. Non inventare.

## Git e GitHub
- Niente su GitHub senza l'ok esplicito di Ernesto: prima l'APK da provare, poi commit e push.
- Il repository `MG4-Radio` lo crea Ernesto quando serve.
- Commit sempre `Aggiornamento`, autore `ernestomicco2026-cell <ernesto.micco@gmail.com>`. Dettagli solo nel changelog.
- `releases/latest.json` (campi alla radice: `version`, `apk`, `size`, `sha256`, `notes`) solo dopo l'ok di Ernesto: la
  Release la crea l'azione "Release automatica". Non toccare APK vecchi né Release.

## File segreti ed esclusi da git
- `tools/android.jar`, `tools/d8.jar`, `tools/apksig.jar`, `tools/log-token.txt`, `tools/log-relay.txt` e ogni token:
  mai committati, mai stampati. Lo stesso vale per `keys/platform.p12` (esclusa da git con `keys/`).
- Log tramite il ponte Cloudflare, cartella `RADIO-<modello>` (`UNK00` se il modello non è riconosciuto). Finché il
  ponte non accetta `RADIO-`, un rifiuto ferma gli invii automatici fino al giorno dopo (una riga al giorno, niente
  coda); invii automatici al massimo uno ogni 10 minuti (`LogSend.java`).
- Nei log nessun dato personale (mai la posizione). Log sempre in italiano. Date con `Locale.US`.

## Testi, grafica, README
- Testi tutti in `MG4Radio/i18n.py` (8 lingue: it, en, es, de, pt, fr, tr, pl), poi `python3 i18n.py` e
  `python3 controlla-testi.py`. Nessun testo per l'utente scritto nel codice.
- Palette MG4 fissa (`Ui.java`): nessun colore nuovo senza chiedere. Rosso `E5484D` (Confirm.DANGER del launcher SWI68)
  solo per Disinstalla.
- Grafica A scelta da Ernesto (0.1.3, al posto della B2): a sinistra il "palco" (FM/DAB, logo, nome grande, etichette
  canale/multiplex/genere, testo della stazione, comandi stella/indietro/play/avanti/Aggiorna, in alto a destra immagine
  DAB o icona del genere PTY) e in basso la striscia dei preferiti (senza preferiti: più ascoltate, `Ascolti.java`, solo
  nella memoria dell'app); elenco sempre a destra con Preferiti/FM/DAB.
- `Result::NOT_INITIALIZED` (radio non sorgente attiva o DAB non pronto): avviso con pulsante Radio originale al posto
  della striscia per 45 s e 4 s di pausa sui comandi. Nessun comando automatico per far partire la radio.
  Impostazioni: Radio, Loghi, Apertura, Aspetto e lingua, Sistema; voci non permesse dall'auto nascoste.
- Icone (regola comune del 19/12, dalla 0.1.5): `android:icon` = `drawable/ic_app.xml` scura (riquadro 15171B, radio
  F2F3F5, riga 4FB3FF); la chiara `drawable/ic_app_giorno.xml` (riquadro FFFFFF, radio 111318, riga 0B6BCB) è nel
  meta-data `mg4.icona_giorno`. Niente più `drawable-night`. Stesso disegno e misure di MG4 Energia; si cambiano
  sempre tutte e due insieme. Le icone disegnate dall'app usano solo i colori del tema. Verifica `verifica.icone`.
- X e ingranaggio (regola comune del 19/12): TASTO GRANDE riquadro 72 angoli 22 fondo chip, X 54×40 e ingranaggio
  40×40 colore sub; ingranaggio 1720–1792, X 1808–1880, y 40–112. X piccola dei pannelli: cerchio 64, ic_close 30
  colore text. Costanti in `RadioView`, verifica `verifica.tasti`.
- Aggiornamenti (0.1.5, `EsitoAggiornamento`): host non risolto, connessione rifiutata, tempo scaduto = «rinviato:
  senza internet», niente ✗; ✗ solo per errori veri. Log al massimo una riga al giorno per lo stesso motivo. Verifica
  `verifica.aggiornamenti`.
- Screenshot in `docs/` (Robolectric, 1920×720, giorno e notte) e `docs/hero.png` con `tools/make_hero.py`.
- README: changelog IT + EN senza date, pulsante PayPal, nota BETA.

## A ogni nuova versione
- Alzare `VERSION_CODE` e `VERSION_NAME` in `MG4Radio/version.properties`.
- Changelog del README (IT + EN).

## Come compilare
```bash
cd MG4Radio && ./build.sh
```
- Serve Java (JDK 17+), `python3`, `zip`, `unzip`, `curl`. Gli strumenti mancanti li scarica da dl.google.com /
  maven.google.com controllando lo SHA-256.
- Passaggi: aapt2 → javac (bytecode 8) → D8 → firma v1+v2 con `keys/platform.p12`.
- `keys/platform.p12` **NON sta nel repository** (decisione di Ernesto del 16/12, vale per tutti i progetti MG4):
  sta solo nell'Occorrente. Per compilare si copia da `ProgettiMG4/Launcher/SWI68/Occorrente/segreti/platform.p12`
  (copia anche in `ProgettiMG4/Radio/Occorrente/segreti/`). SHA-256 del file giusto:
  `aba9e0b85fc8a87c50d0d37df6dd18eebbabd0764273337f435b99b783f7c18c`. Mai generarne una nuova: con una firma diversa
  l'app non si aggiorna più sulle auto. Se manca, chiederla a Ernesto; `build.sh` si ferma subito e dice dove prenderla.
- L'APK esce in `MG4Radio/build/MG4Radio-<VERSION_NAME>.apk` (cartella `build/` esclusa da git).

## README
- Il README resta corto: in "Versioni" e "Changelog" c'è solo l'ultima versione. A ogni nuova versione la sezione precedente
  si sposta in cima a `CHANGELOG.md` (italiano e inglese), poi si scrive quella nuova.

## Licenza
- Licenza: GNU GPL-3.0 o successive (file `LICENSE`, paragrafo nel README, voce Licenza in Sistema, riga SPDX in cima
  ai file di codice): non toglierli. Il codice sorgente resta pubblico.
- Riga SPDX controllata da `python3 tools/controlla-spdx.py` (`--metti` la aggiunge); `build.sh` copia `LICENSE` dentro
  l'APK come `assets/LICENSE`.
