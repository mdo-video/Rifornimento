# Rifornimento — roadmap verso 2.00

Le milestone originali restano i riferimenti; numeri intermedi indicano rilasci incrementali, non il completamento automatico della milestone.

| Versione | Milestone | Stato |
| --- | --- | --- |
| 1.58 | Sicurezza e stabilità | Test JVM; import ACI parziale, firma commerciale da migrare |
| 1.59 | Backup, ripristino e migrazione sicura firma | Backup e ripristino implementati; migrazione firma da completare e validare |
| 1.60–1.69 | Motore di calcolo intelligente | 1.63 companion BRouter provato dall'utente; 1.64 motore incorporato sperimentale; 1.65 download mappe e motore integrato provati dall’utente; 1.66 semplificazione trasversale dell’interfaccia; ottimizzazione deviazioni, confronto a parità di residuo, prestazioni e test restano aperti |
| 1.70 | Gestione completa automobile | Garage, serbatoi, alimentazioni, consumi, storico e copertura cataloghi |
| 1.80 | Mobilità professionale | ACI, trasferte, esportazioni, viaggi itineranti, costi e rendicontazione |
| 1.90 | Material 3 e nuova architettura | UI, modularizzazione, accessibilità, test e distribuzione |
| 2.00 | Versione stabile | Gate commerciali: sicurezza firma, privacy, licenze dati, test reali e qualità misurata |

Prima di passare a 1.70: verificare su dispositivo il motore incorporato, aggiungere gestione/download mappe con fonte autorizzata, profili viaggio, ridurre deviazioni e completare test del motore. Non dichiarare pronto per la vendita finché i gate di COMMERCIAL-READINESS.md sono aperti.

## Piano incrementale 1.66–1.69
- 1.66: semplificare Home, Viaggio, Garage, Storico e Impostazioni senza eliminare capacità o avvisi importanti; BRouter integrato predefinito per nuove configurazioni; dettagli progressivi.
- 1.67: ottimizzazione soste e deviazioni, profili viaggio e pedaggi; mantenere riserva e validazione stradale.
- 1.68: confronto risparmio a parità di residuo e costi effettivi.
- 1.69: debug, prestazioni, accessibilità e regressioni su dispositivo.

Principio UX per tutte le milestone: azione primaria evidente, informazioni essenziali subito, dettagli e impostazioni avanzate su richiesta. Il redesign architetturale Material 3 resta alla 1.90. Non dichiarare conclusa l'intera semplificazione in una release.

### 1.66.1 — rifiniture UX
Pulsanti indicazioni andata/ritorno equivalenti, avanzamento nel pulsante di annullamento basato su macro-fasi effettivamente completate (4 solo andata, 5 A/R), senza stima del tempo residuo. Regola permanente: azioni equivalenti con lo stesso stile; feedback di avanzamento per operazioni lunghe. Restano da estendere agli altri flussi e testare su dispositivo. La milestone 1.67 resta dedicata all'ottimizzazione.

### 1.67 — ottimizzazione e profili (implementazione iniziale)
Confronto fino a cinque combinazioni offline (due online), priorità ai prezzi recenti e ai piani entro budget quando disponibili; profili Equilibrato, Economico, Veloce, Evita pedaggi. Il profilo pedaggi penalizza le strade a pagamento, non garantisce assenza di pedaggi né importi. Test JVM sintetici aggiunti; verificare confronto reale Milano/Torino, tempi di calcolo e profili su Android. Prossimo obiettivo 1.68: risparmio effettivo con riferimento esplicito, non una promessa di risparmio.

### 1.67.1 — avanzamento dettagliato
Nome dell'operazione direttamente nel pulsante di annullamento, progresso ponderato per fasi e unità effettivamente elaborate, incluse combinazioni di soste e singoli tratti stradali. Nessun timer fittizio; l'interno del calcolo di un singolo tratto non espone una percentuale verificabile. Nessun cambio all'algoritmo delle soste. Prossimo obiettivo 1.68 invariato.

### 1.68 — risparmio stimato verificabile
Confronto con il piano verificato a minore tempo di deviazione, non con una spesa tradizionale ipotetica; prezzi recenti, alternativa distinta e parametri confrontabili. Parità di carburante finale, valorizzazione differenze con media prezzi recenti del corridoio. Spesa alla pompa separata; eventuale costo maggiore dichiarato; tempi e km separati. Test Android e prestazioni restano aperti. Prossimo obiettivo 1.69.

### 1.69 — consolidamento (prima revisione)
Filtro conservativo delle direzioni esplicite dei distributori su geometria locale del percorso e verifica delle tappe; non garantisce accessibilità quando le indicazioni mancano. Cache RAM limitata per singolo calcolo, riuso proiezioni, controlli delle risposte, cancellazione e valori veicolo. Test automatici aggiunti; verifiche su Android, misure RAM/CPU e audit completo dei moduli restano necessari. Non si introduce nuova architettura; milestone 1.70 invariata e gate commerciali aperti.

### Fase 1.70–1.79 — gestione automobile
- 1.70: pagina Garage con scheda auto attiva, selezione veicolo, autonomia, storico spese, letture contachilometri e scadenze manuali (bollo, assicurazione, revisione); dati separati per profilo e inclusi nel backup.
- 1.71–1.72: registrazione dettagliata rifornimenti, consumi reali pieno-pieno e costo carburante/km con intervalli attendibili.
- 1.73–1.74: manutenzione, tagliandi, pneumatici, costi e scadenze; notifiche opt-in da validare.
- 1.75–1.79: cataloghi e bifuel, statistiche e consolidamento, test Android, prestazioni e accessibilità. La numerazione intermedia è indicativa, non un impegno di rilascio; 1.80, 1.90 e 2.00 restano le milestone originali.

### 1.70.1 — cataloghi online (beta)
Pacchetto dati separato dall'APK, download HTTPS su richiesta e tentativo automatico limitato a una volta al giorno quando mancano dati, validazione prima della sostituzione e fallback locale. Pubblicazione su release dati separata; aggiornamento manuale ACI tramite workflow. Resta necessario ampliare le fonti e misurare la copertura; non è una ricerca Internet generica né un'API commerciale. 1.70.2: associazione fra cataloghi e verifica coverage; 1.70.3–1.70.5: ampliamento serbatoi/ACI/bifuel. Roadmap principale invariata.

### 1.70.2 — riconoscimento varianti e semplificazione Viaggio
Spostato tipo di viaggio sotto Opzioni viaggio, A/R predefinito e modalità visibile nell'intestazione. Normalizzazione alias marca nei cataloghi, tolleranza 1 CV solo per nome tecnico identico e altri dati coincidenti, ranking candidati ACI e serbatoi; conferma per match non esatti. Audit build 1.70.1: 19.771 righe serbatoi (13.127 benzina, 6.644 diesel, zero GPL/metano), 3.141 righe ACI (1.584 benzina, 1.338 diesel, 171 GPL, 48 metano). Sono righe, non automobili uniche o percentuali di copertura. Ampliamento fonti e bifuel ancora aperti.

### 1.70.3 — correzione parametri e prima estensione serbatoi
Consumi separati per veicolo, variante e alimentazione, migrazione conservativa del dato precedente, nessun riuso automatico tra carburanti. Conferma valori discordanti con schede ufficiali prima del viaggio, azzeramento dell'autonomia manuale quando varia capacità. Capacità utili GPL e kg metano distinti; dati ufficiali mirati Lancia, Fiat e Dacia, schema online predisposto per ulteriori righe GPL/CNG. Backup esteso e test JVM. Copertura generale ancora parziale; ricerca online resta aggiornamento archivi, non interrogazione del web per ogni automobile. Pianificazione mista simultanea dei due carburanti e audit prestazioni ancora aperti. 1.70.4 ampliamento ACI, 1.70.5 completamento bifuel.

### 1.70.4 — identità motorizzazione e bifuel
Alimentazione costruttiva distinta da carburante selezionato. Riconoscimento da sigle esplicite e profilo salvato; ACI unica per variante, esclusi riferimenti benzina-only per bifuel GPL/CNG. Garage con entrambi i serbatoi, livelli e consumi; scelta del carburante in Opzioni viaggio. Dati WLTP mirati Lancia 2021 con conferma se in conflitto. Aggiornamento immediato del riepilogo Garage dopo modifica. Test automatici aggiunti. Il calcolo resta per un carburante per volta; uso misto, ampliamento dei cataloghi e prestazioni restano aperti.

1.70.4: conferma serbatoio ufficiale in un passaggio per corrispondenze tecniche documentate; consumo suggerito accessibile anche dal Garage. La Ypsilon GPL generazione 2021 con intervallo aperto è riconosciuta esplicitamente tramite scheda e libretto MY23; nessuna estensione indiscriminata ad altre generazioni.

### 1.70.4.1 — correzione import ACI e copertura
Riconoscimento generale sigle MET/BENZ+MET, GPL e intestazioni di sezione nell'import ACI; test sintetici e reimportazione alla build. Qubo Natural Power: corrispondenza documentata con discrepanza cilindrata 1360/1368 e potenze 70/77, capacità e consumi di riferimento distinti. Feedback download più preciso. Copertura universale ancora bloccata dalla disponibilità di una fonte dati completa e licenziata; la modalità mista 1.70.5 resta separata. Non dichiarare tariffe ACI assenti dal file ufficiale importato.

1.70.4.2: isolamento vecchio pacchetto dati e riferimento Qubo verificato su GU; nuova release dati v2. Il vecchio ZIP rimane sul dispositivo ma non prevale più sul nuovo archivio. Audit quantitativo di copertura e selezione fornitore tecnico restano bloccanti prima di 1.70.5.

1.70.4.3: hotfix aggiornamenti. Il validatore accetta tag numerici con 2–6 componenti (inclusi 1.70.4.2 e 1.70.4.3) senza allentare SHA-256, URL, firma o controllo versione APK. Changelog copiato dalla versione del manifest durante ogni build; messaggi di errore più specifici. Le versioni con il vecchio validatore richiedono un aggiornamento manuale una tantum. Roadmap cataloghi invariata.

1.70.4.4: diagnostica BRouter (mappa mancante/danneggiata, partenza/destinazione non collegate, memoria, timeout, nessuna traccia), dettagli motore su richiesta, download mirato del quadrante indicato con conferma, unico retry offline a memoria maggiore entro budget disponibile. Nessun fallback online silenzioso o cambio del profilo. Prestazioni reali, causa del caso Firenze e copertura cataloghi ancora da verificare prima della 1.70.5.

1.70.4.5: recupero guidato arrivo in caso di target island, massimo 8 punti a 150/300 m, verifica stradale con stesso profilo anche ritorno se richiesto. Conferma esplicita, coordinate alternative visibili, nessun cambio silenzioso o rete online. Pulsante cambia indirizzo e classificazione corretta per errori del ritorno. Non garantisce disponibilità di un arrivo alternativo; test Firenze su Android ancora necessari. Roadmap bifuel invariata.

### 1.70.5 — modalità bifuel automatica (beta)
Modalità predefinita per bifuel, scelta singola disponibile. Livelli separati impostabili nel Garage, consumo sequenziale per priorità, due riserve rispettate, ricerca combinazioni limitata e verifica delle distanze stradali. Bilanci separati e soste con carburante esplicito. Blocco partenza già in riserva in modalità singola, invito al rifornimento o modalità combinata. Non ricerca ancora il distributore di pre-partenza; non amplia il recupero città generiche; nessuna garanzia di ottimo o accessibilità. Test su Android necessari prima di 1.71.

### 1.70.6 — consolidamento bifuel
Un serbatoio sotto riserva non blocca l'altro. Non viene consumato finché un rifornimento non lo rende utilizzabile sopra soglia; se rimane sotto riserva a fine viaggio, avviso esplicito, non dichiarazione di entrambe le riserve rispettate. Distanza/tempo rispetto al percorso base, ore/minuti, prezzi e dettagli sosta, punti di commutazione stimati. Test simmetrici serbatoio vuoto. Recupero città generiche, ricerca distributore pre-partenza, copertura e prestazioni ancora aperti. 1.71 e milestone successive invariate.

### 1.70.7 — gerarchia visiva Viaggio
Riepilogo principale con spesa, distanza, durata, soste; itinerario compatto diviso per direzione, dettagli espandibili, bilancio a serbatoi, ACI secondaria e dettagli tecnici. Footer condiviso con pannello arrotondato e indicatore viola come mockup approvato. Motore bifuel e monocarburante invariati; revisione grafica complessiva 1.90 resta prevista. Verifica Android su diverse larghezze e font necessaria.

### 1.70.8 — recupero destinazioni generiche
Distingue la ricerca per nome di località riconosciuta dal geocoder da un indirizzo preciso. Per errore di destinazione isolata il motore integrato prova automaticamente un massimo di 12 punti, entro 1,5 km dal centro, senza passare a routing online. Conferma obbligatoria prima di usare un punto diverso. Indirizzi precisi mantengono limite 400 m e recupero su richiesta. Nessuna modifica al motore rifornimenti o al footer 1.70.7. Il caso Firenze non è garantito: test reali necessari.

### 1.70.9 — rifinitura UX
Footer condiviso senza divisore interno e con altezza ridotta; sheet arrivo alternativo con nome, distanza, mappa su richiesta e conferma; titolo viaggio separato dall'avviso; timeline continua e denominazioni veicolo abbreviate solo nella presentazione. Calcolo, cataloghi e coordinate accettate invariati. Verifica Android necessaria; prossima milestone 1.71.

### 1.70.10 — layout Viaggio uniforme
Risultati a sosta singola, senza soste, multisosta e bifuel condividono riepilogo, itinerario, azioni per tratta, bilancio e ACI. Alternative e convenienza espandibili; avvisi visibili e nessuna conferma della riserva se dati non noti. Distanza a sosta singola ricavata dai tratti verificati; tempo base più deviazione stimata (non modifica del motore). Nessun cambiamento footer, Home o algoritmo. Prova grafica e navigazione su Android necessarie; 1.71 resta prossima.

### 1.70.11 — separazione azione Home e footer
Pulsante Ho fatto rifornimento centrato, larghezza adattata al contenuto, area tattile minima 48 dp, spazio di 12 dp prima del footer. Footer e registrazione invariati. Redesign Home completo e registro dettagliato restano alla 1.71. Verifica visiva Android necessaria.

### 1.70.12 — standard icone footer
Vettori outline dedicati ricostruiti dal riferimento approvato, stroke e dimensioni comuni, cerchio attivo invariato. Specifica permanente in NAVIGATION-DESIGN.md. Nessun divisore, nessun cambio al motore o al pulsante Home. Verifica visiva Android necessaria. Prossima milestone 1.71 invariata.

### 1.70.13 — revisione gerarchica trasversale
Impostazioni, Home, Garage, Storico, Viaggio, Aggiornamenti, Backup, Mappe e sheet condivisi. Ruoli grafici centralizzati, footer invariato. Registro dettagliato 1.71 e miglioramenti funzionali autonomia Home/costo bifuel rimangono separati. Test visivi e compilazione da verificare.

### 1.70.14 — iconografia condivisa
Unificati i 17 simboli i_* e le quattro icone del footer; compatibilità tramite alias, test di stile e riferimenti in CI. Nessuna modifica al layout, ai dati o alla logica. Roadmap funzionale invariata.

### 1.71 — registro dettagliato e Home bifuel
Registro per veicolo con importo, carburante, data, quantità e prezzo unitario derivato, contachilometri, distributore e pieno opzionali. Storico modificabile e cancellabile per voce; formato storico retrocompatibile e backup esistente. Livello del solo carburante rifornito aggiornato esplicitamente per ricevute di oggi; correzioni storiche non modificano il livello. Home: autonomia combinata con livelli separati; stima locale A/R usando carburante alternativo se necessario, prezzi di zona per l'altro carburante, distanze indicative (non percorsi verificati), condivisa con widget. Pubblicazione cataloghi non bloccante. Test dispositivo e validazione backup necessari; prossima milestone 1.72 consumi reali.

### 1.71.1 — Home dashboard e confronto separato
Home con riepilogo auto/autonomia, livelli individuali, azioni rapide registrazione e viaggio, una raccomandazione, accesso al confronto completo, spesa mensile e stato dati. Confronto in sottoschermata con filtri, ordinamenti e dettagli esistenti. Footer invariato e senza azione sovrapposta. Nessuna modifica al motore. Test Android di entrambe le schermate, ritorno e stati vuoti necessari. 1.72 rimane prossima milestone.

### 1.71.2 — Aspetto e bordo consigliato
Tre modalità tema per le otto attività, palette semantiche e dialog nativi adattivi; bordo verde discreto per la raccomandazione in Home e confronto. Tema scuro resta predefinito, preferenza locale. Widget launcher non modificati. Verifica visiva e compilazione necessarie; 1.72 resta prossima.

### 1.71.3 — compatibilità temi e aggiornamento completo
Correzione attributo/flag navigazione chiara non presenti nel compile SDK 23; barra di sistema scura su Android precedente a 26. Menu pull-to-refresh: aggiorna tutto include verifica versione app, voce dedicata, feedback e stato; nessun download/installazione automatica introdotti. Tema e bordo consigliato della 1.71.2 inclusi. Test Android necessari; 1.72 resta prossima.

### 1.71.4 — componenti azione coerenti
Correzione comune dei pulsanti con icone; gruppi adattivi Home e finestre distributori, stile base condiviso, ripple adattivo, spaziatura righe. Test geometria in CI. Nessuna modifica ai dati o al motore; verifica visiva completa ancora necessaria. Prossima milestone funzionale 1.72.

### 1.74 — consumi reali e prima esportazione professionale
Calcolo pieno-pieno ponderato per distanza su monocarburante, separazione intervalli incompleti, costo carburante/km, applicazione ai calcoli solo con conferma; registro CSV per veicolo tramite selettore file. Le versioni 1.72–1.73 hanno invece completato numerosi interventi UX, tablet, foto e dati tecnici; i consumi reali erano rimasti aperti. Bifuel: attribuzione km per alimentazione non implementata, consumo manuale. Prossimi: manutenzione e scadenze (1.75), consolidamento/cataloghi (1.76–1.79), registro trasferte e note spese ACI (1.80). I gate commerciali e la verifica dispositivo restano aperti.

### 1.74.1 — distinguere catalogo e pianificazione
Stima di viaggio separata dai dati grezzi, applicata anche a profili catalogo esistenti, rispetto valori manuali e misurati. Margini indicativi per benzina/diesel e due riferimenti mirati; archivio reale universale ancora aperto. Nessuna correzione automatica GPL/CNG.

### 1.74.2 — onboarding veicolo rapido
Un solo salvataggio dopo la scelta della variante, recupero dati non bloccante, espansione gratuita entro 20 posti. Profili incompleti consentiti senza dati inventati; copertura cataloghi ancora aperta.

### 1.74.3 — ricerca fotografica generale per generazione
Importazione indice CarImages opzionale e selezione da sezioni datate, test sintetici su 24 famiglie. Verifica live e copertura ancora aperte.

### 1.74.5 — prestazioni
Coda foto locale separata, deduplicazione ricerca e scansioni tecniche fuori dal rendering. Benchmark dispositivo aperto.

### 1.75 — manutenzione
Registro per veicolo, riepilogo spese annuali, scadenze configurabili per data/km e avvisi in app, backup. Promemoria di sistema opt-in e costo complessivo di possesso restano da completare; prossima tappa 1.76–1.79 consolidamento prima della 1.80.

### 1.76 — bifuel e qualità catalogo
Consumi reali per singola alimentazione con km espliciti tra pieni, registrazione facoltativa, CSV; raggruppamento duplicati discordanti. Copertura esterna invariata. Prossimo: 1.77 statistiche e costo di possesso.

### 1.76.1 — revisione visuale minimal
Tema comune neutro, accenti selezionabili e indicatori condivisi. La migrazione architetturale ufficiale Material 3 resta nel percorso 1.90. Prossima tappa funzionale 1.77.


### 1.79 — scontrini (beta)
OCR locale Tesseract4Android e modello italiano, importazione foto/testo, verifica dei campi e del totale, anteprima prima di compilare il modulo. Nessun salvataggio automatico, nessun invio al cloud. Integrazione e licenze native, dimensione APK, precisione su scontrini reali e test Android ancora da validare. Apprendimento cruscotti e OCR contachilometri separato restano aperti.

### 1.79.1 — contachilometri da fotografia (beta)
Riutilizzo OCR locale, ricerca testo sparso e secondo tentativo se necessario, riconoscimento di km interi o etichette ODO, esclusione dei campi esplicitamente parziali/autonomia, correzione e confronto con storico alla data del rifornimento. Nessun aggiornamento dello storico prima del salvataggio esplicito. Test parser aggiunti, lettura reale display a segmenti ancora da validare. Apprendimento cruscotto e combinazione automatica con la foto dei livelli restano aperti.

### 1.79.2 — fotografia unica e memoria geometrica (beta)
OCR del quadro nella schermata livelli (anche Qubo bifuel); chilometraggio confermato separatamente e riutilizzabile nel registro, autonomia con etichetta esplicita solo applicabile al monocarburante. Calibrazione per veicolo/variante/alimentazione dei rilevamenti orizzontali, confronto geometrico con nuova foto e rifiuto delle associazioni ambigue. Non è un modello addestrato, non ricicla percentuali, non crea rifornimenti. Verifiche Android, qualità OCR e memoria di lancette/CNG ancora aperte.

### 1.80 — Costi di possesso e trasferte (prima fase)
Garage: spese di cassa annuali per categoria, medie per giorno/30 giorni, costo per km sul periodo con letture coerenti, registro aggiuntivo per assicurazione/bollo/revisione/pedaggi/altro. Trasferte manuali o da percorso stimato con km effettivi e tariffa verificata, fonte e accessori congelati per ogni registrazione. Rimborsi separati dalle spese di possesso, modifica/eliminazione, CSV compatibile Excel e riepilogo PDF, backup per auto e test CI. Nessuna attestazione fiscale, nessun XLSX nativo, svalutazione e report più avanzati aperti. Prova dispositivo e completezza dati ancora necessarie.

### 1.81 — itinerari a più destinazioni (beta)
Flusso dedicato dal planner, fino a sette destinazioni ordinate e ritorno diretto opzionale. Geocoding con conferma, verifica delle tratte e delle soste senza perdere le tappe obbligatorie. Riutilizzo motori mono/bifuel sull'intera distanza, riserva e budget complessivi, riepilogo per tratta, indicazioni e passaggio a registro trasferte. Nessuna ottimizzazione automatica dell'ordine né ricalcolo GPS in tempo reale, nessun pernottamento o giorni separati. Test CI aggiunti; verifiche Android e benchmark aperti.
