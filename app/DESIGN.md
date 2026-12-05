# Design Android — Material 3

Requisito di progetto: ogni nuova schermata e modifica grafica deve seguire Material 3, con Material You quando disponibile, superfici tonali, tipografia coerente, controlli con target accessibili, bottom sheet per scelte brevi, transizioni funzionali e nessuna duplicazione dei comandi. Home minimal: informazioni secondarie a scomparsa; CTA principali visibili. Riutilizzare Ui.java, non creare stili isolati. Evitare nuovi AlertDialog nativi per semplici selezioni; migrare quelli rimanenti progressivamente. Preferire feedback durante operazioni reali, rispettare le impostazioni di animazione di Android. Il progetto usa widget nativi e componenti personalizzati compatibili con la toolchain esistente, non ancora la libreria ufficiale Material Components/Compose.

## Riferimento UI 1.48
Palette neutra scura #1B1B1B, testo #F2F2F2, accento #D0BCFF (fissi per aderire al riferimento). Viaggio: righe indirizzi con icone 24dp e separatore, controlli rettangolari arrotondati 14dp, un solo pulsante budget, CTA 52dp. Nav con icone lineari e selezione circolare. Dettagli tecnici espandibili. Verificare su dispositivo e screenshot, non confondere mockup con output reale.

## Standard trasversale 1.70.13
Ruoli condivisi Ui.heading, Ui.value, Ui.hero, Ui.rule, Ui.plainRow e label/section. Titoli pagina 28 sp; sezioni 20–22 sp, titolo riga 16 sp, valori principali 36–40 sp, secondari 20–24 sp, descrizioni 13–14 sp. Sfondo #1B1B1B, card neutre, hero #29262F, accento #D0BCFF per azioni/valori principali, verde solo per risparmio o stato positivo, rosso per pericolo. Evitare card annidate, superfici colorate decorative e azioni equivalenti con stili diversi. Impostazioni: categorie grandi su fondo pagina, figli rientrati in una superficie neutra con righe piatte. Home: risparmio in primo piano e azioni coerenti; Storico: mese dominante, elenco diviso da linee; Garage: auto attiva e autonomia, sezioni separate. Footer NAVIGATION-DESIGN.md invariato. Schermate secondarie e selettori condividono la stessa tipografia. Non alterare algoritmi o dati per modifiche grafiche. Test visivi Android su tutte le pagine e dimensioni font prima di dichiarare chiusa la revisione.

## Iconografia condivisa 1.70.14
Un solo vettore per concetto, in res/drawable/i_*. Footer, impostazioni, pulsanti e selettori usano gli stessi identificatori. Tutti i 17 simboli di interfaccia: viewport 24×24, 24 dp, stroke 2, linecap e linejoin round, fill trasparente. Il contesto cambia solo tint e contenitore, non la geometria. Le vecchie risorse nav_* sono alias senza disegno proprio. Il controllo tests/test_icons.py impedisce nuove varianti e stili incoerenti. Icona di lancio, widget e notifiche di sistema non sono parte di questa famiglia.

## Home dashboard 1.71.1
La Home è un punto di partenza, non il motore di ricerca completo: auto e autonomia dominanti, azioni rapide, un solo distributore consigliato con nome/prezzo e risparmio secondario, spesa mensile e stato dati. Il confronto completo ha un titolo proprio, back e controlli dedicati. Footer canonico invariato; nessun pulsante fisso aggiuntivo. Dati mancanti espliciti. Non nascondere avvisi di disponibilità e aggiornamento. Verifica su schermi piccoli e font grandi prima di stabilizzare.

## Aspetto 1.71.2
Palette semantiche chiare e scure centralizzate in Ui; modalità Scuro (predefinita per compatibilità), Chiaro, Automatico (segue uiMode). ThemedActivity applica il tema nativo di widget/dialog e ricrea schermate al cambio. Preferenza locale al dispositivo, esclusa dal backup veicoli. Card raccomandata: sfondo neutro, bordo verde 1 dp e risparmio verde; nessuna variazione al layout o al motore. Footer identico per geometria e icone, colori adattivi. Widget launcher esclusi dalla revisione. Validare su Android tutti i dialog, contrasto, cambio tema e ritorno alle attività.

## Azioni condivise 1.71.4
Ui.button: testo centrato 14 sp, altezza minima 48 dp, padding orizzontale 12 dp e verticale 10 dp, niente larghezza minima imposta dal widget. Ui.icon: vettore 20 dp e distanza 8 dp dal blocco di testo reale, centrati come gruppo, tint derivato dal testo anche in stato disabilitato. Offset aggiornato durante il disegno, nessun cambio dei testi accessibili. Ui.actionPair: larghezze uguali quando entrambi i testi entrano, disposizione verticale se necessario; niente riduzione automatica del font. Ripple adattivo ai temi; spaziature delle righe impostazioni uniformate. Le azioni principali, secondarie e testuali mantengono ruoli distinti; footer e colori semantici conservati. Test geometrici in CI non sostituiscono screenshot Android. Validare tutti gli stati, font ingranditi, tema chiaro e scuro prima di approvare il look definitivo.

## Revisione trasversale 1.71.5
Margini pagina 16 dp, testo pulsanti 15 sp, stato disabilitato con superficie/contorno neutri. Mappe offline e backup adottano hero riepilogativa, CTA principale e informazioni tecniche separate; azioni secondarie in coppia adattiva quando opportuno. Garage e aggiornamenti raggruppano le informazioni correlate in superfici neutre. Il footer e le palette semantiche restano invariati. Nuovi vettori download/import, conformi allo standard 24 dp/2 dp. Verifica visiva su Android ancora richiesta.

## Tablet adattivo 1.72
Usare dp della finestra, non risoluzione fisica. Modalità espansa se smallestScreenWidthDp >=600, larghezza >=840 e superiore all'altezza; con font oltre 1.3 serve almeno 1000 dp. Ui.Page sposta la navigazione a sinistra e limita il contenuto a 1200 dp; Ui.split dispone i pannelli in verticale nelle finestre compatte (max 720 dp), in orizzontale quando il contenuto misura almeno 620 dp. I controlli restano nelle stesse viste durante il ridimensionamento. Il viaggio mantiene il form accanto ai risultati in modalità espansa. Non forzare l'orientamento del dispositivo; rispetto di multi-window e preferenza utente. Test host dei breakpoint, verifica UI su tablet, telefoni e font grandi ancora necessaria.

## Automobile 1.72.1
Identità dell'auto attiva una sola volta nella categoria, CTA Garage separata, righe con icone semantiche e indicatore di apertura, parametri relativi al carburante in uso. Non applicare lo stile delle righe orizzontali ai riepiloghi verticali. Riutilizzare gli editor protetti VehicleParameters.

## Raccomandazione 1.72.2
Distinguere costo minimo assoluto e consigliato per risparmio, soglia e peso virtuale della distanza. Mostrare il costo carburante A/R nel totale e il peso virtuale solo come criterio di classifica. Evidenziare l'alternativa quando il costo totale è inferiore di almeno mezzo centesimo; non duplicarla nella lista. Distanze espresse in A/R per il confronto e a tratta singola per la posizione. Peso configurabile 0–0,50 €/km, default invariato 0,20.

## Garage 1.72.3
Selettore in cima, selezione immediata con bordo accent e check. Oltre tre auto: preview con attiva e accesso alla lista completa. Titoli brevi e dati carburante senza ripetere l'identità. Hero limitata ad autonomia e livelli; dati tecnici in superficie separata. Utilizzo e scadenze in righe piatte, pannelli adattivi su tablet. Ripristinare la posizione di scroll durante aggiornamenti locali; tornare in cima al cambio auto.

## Gestione garage 1.72.4
Il comando Gestisci apre una pagina dedicata. Non mostrare Impostazioni come sfondo di un dialog, non duplicare la selezione auto né riaprire automaticamente il menu dopo azioni. Annulla resta nella gestione; Indietro torna al Garage.

## Serbatoi 1.72.5
Autonomia totale separata da livelli per singolo carburante. Riga interamente toccabile con icona semantica, livello, barra e dati secondari. Vuoto e livello sconosciuto distinguibili. Un solo selettore per il carburante da cercare; non suggerire che l'app comandi la commutazione reale. Consentire la ricerca di un carburante esaurito.

## Profilo automobile 1.73
CarPhoto.bind lega il caricamento al profilo e alla vista, non all'auto attiva. Foto personale locale prevale; immagini Commons indicative con attribuzione e fallback. Il recupero dei parametri combina archivi remoti esistenti e catalogo locale esatto; nessuna sovrascrittura dei valori manuali. Fonti ufficiali VCA/EEA consultabili, importazione automatica esterna non ancora realizzata. Prima della vendita verificare licenze dei dataset, copertura e attribuzione fotografica.

## Garage 1.73.1
Un solo elenco, fino a cinque auto visibili, espandibile in linea per garage più grandi. Fonte foto: pagina modello Wikipedia con corrispondenza titolo e file libero Commons verificato, fallback ricerca Commons, foto indicative. Cache esistente preservata, parallelismo limitato.

## Aggiornamento garage 1.73.2
Migrazione foto v6 per i profili esistenti; fallback v5. Aggiornamento cumulativo per ID, solo parametri assenti, non cambiare auto attiva. Etichetta del consumo dichiarato distinta da inserimento utente; stima omologata non equivale al dato misurato.

## Servizi online 1.73.3
Autorizzare il dominio ufficiale thumb.wikimedia.org e verificare ogni redirect. Pubblicazione cataloghi: gestire una release vuota come inizializzazione, validare e verificare i byte pubblicati; non nascondere gli errori.

## Colore foto 1.73.4
Colore richiesto sempre nella query e nei metadati; v7 separa cache specifica da vecchie foto indicative. Nessun fallback silenzioso. Stato foto visibile in Home, Garage, Impostazioni. Foto personale prevale; verifica testuale non equivale a verifica visiva.

## Foto 1.73.5
Categoria Commons del modello e categorie del file incluse nella ricerca; priorità esatta, poi solo grigio/argento con etichetta tonalità vicina. Cache v8. Nessuna garanzia di verifica visiva.

## Serie foto 1.73.6
PhotoEra separa regole per carrozzeria e restyling dal colore. Per le serie riconosciute non usare cache non verificata; data scatto può escludere una serie successiva, non provare un restyling. Regole iniziali Ypsilon, da ampliare; fonte Commons MY21 con crediti. Nessuna garanzia di copertura universale.

## Anteprima colore 1.73.7
Solo per fonte verificata MY21, dopo ricerca di foto reali nere: trasformazione del blu entro maschera specifica; attribuzione Andrea Ciolli CC BY-SA 4.0 e indicazione modifica. Non applicare una trasformazione generica a immagini arbitrarie. Cache v10 per MY21 nero; se fallisce non ripristinare foto della serie errata.

## Consumo reale 1.74
Storico monocarburante: card pieno-pieno con media ponderata e costo carburante/km; evidenza campione e conferma esplicita prima di applicare. Nessuna attribuzione arbitraria dei km bifuel. Esportazione CSV per profilo tramite SAF, con valori mancanti vuoti e protezione formule.

## Consumo di pianificazione 1.74.1
Conservare il valore grezzo per fonte catalogo, derivare il valore operativo centralmente; mostrare entrambi e non correggere manuale o misurato. Nessuna equivalenza di carburanti. Fonte e limiti in CONSUMPTION-DATA.md.

## Inserimento auto 1.74.2
Ricerca e conferma breve, niente revisione obbligatoria dopo salvataggio. Auto espansione atomica entro 20 posti. Recupero dati per ID su worker, refresh cataloghi silenzioso con limite temporale. Dati mancanti non bloccano la creazione, ma non autorizzano calcoli privi di parametri; ACI solo riferimento esatto.

## Foto 1.74.3
Per modelli non curati, generazione da sezioni datate Wikipedia IT/EN; intervalli concorrenti rifiutati. Candidati della sezione e indice CC0 CarImages unito solo su modello e ordinale espliciti. Verifica licenze Commons, ordinamento metadati colore/vista, cache v11. Foto personali preservate. Fonti e limiti in PHOTO-DATA.md.

## Prestazioni 1.74.5
Cache v12 invariata; caricamento locale separato dalla rete, bitmap LRU 8 MB, coalescing per chiave, indice in memoria e metadati riusati. UI usa dati salvati o regole ufficiali leggere; recupero completo per ID su worker. Misurazione Android ancora necessaria.

## Gestisci garage 1.74.7
Elenco profili in cima alla gestione con miniature e rimozione per riga; conferma esplicita singola, ultima auto protetta. Motore foto e storage invariati.

## Gerarchia 1.74.8
Una funzione primaria evidente per contesto, valori principali distinti, secondarie outlined/tonal/text, righe neutre compatte, distruttive esplicite nella conferma. Azioni tecniche in disclosure. Tutte le otto Activity di prodotto coinvolte e componenti Ui comuni; nessun cambio dei motori. Verifica visiva ancora necessaria.

## Manutenzione 1.75
Schermata dedicata dal Garage; hero spese, azione primaria registrazione, scadenze ordinate per urgenza, storico separato e adattivo. Registro e scadenze per ID, backup validato; nessuna notifica di sistema o intervallo automatico.

## Bifuel 1.76
Distanza specifica facoltativa solo per pieno bifuel; nessuna stima automatica della ripartizione. Storico presenta consumi separati, applicabili senza switch. Catalogo raggruppa varianti identiche e segnala conflitto come valore mancante. Motore foto invariato.

## Material 3 minimal 1.76.1
Palette neutra globale, accento selezionabile indipendente dal tema chiaro/scuro, indicatori arrotondati condivisi Home/Garage/Viaggio, pillola navigazione e focus campi coerenti. Motori invariati. I widget restano nativi personalizzati, non Material Components ufficiali. Verifica dispositivo aperta.
