# ACI 2026
Source: https://aci.gov.it/servizio/fringe-benefit/ (annual tables; ACI site CC BY 4.0, attribution ACI / GU 297 of 23 Dec 2025). Separate official weekly reimbursement service: https://aci.gov.it/servizio/costi-chilometrici-di-esercizio/ (authentication required). Import only name, fuel and conventional €/km from the listed official files. No authentication bypass. Build is fail-soft if spreadsheets unavailable or schema unknown. Match exact normalized names only for automatic use; other candidates require confirmation. Coverage limited to imported files and supported fuel types. The existing Panda reference is retained. No verified live download in development environment.

## 1.58
Partial verified imports are kept independently. Coverage report records source status and counts; unknown fuel labels are omitted rather than guessed. Annual conventional data is not the weekly reimbursement rate.

## 1.60
Vehicle setup uses conservative exact matching for automatic values, candidate confirmation and alternate-name search. Mixed fuel spreadsheets may use explicit fuel column; no fuel guessed. Commercial release requires reviewing dataset redistribution and upstream rights, ODbL share-alike/attribution, ACI annual-data terms and distinct authenticated reimbursement service. Coverage remains incomplete.

## 1.61
Ignore ID Modello in header detection; verified cross-catalog alias for Lancia Ypsilon 1.2 69CV GPL. Fallback official ACI row ID 23566 from G.U. 297, 23 Dec 2025, S.O. 40, printed page 66: https://www.gazzettaufficiale.it/do/gazzetta/downloadPdf?dataPubblicazioneGazzetta=20251223&edizione=0&estensione=pdf&numeroGazzetta=297&numeroSupplemento=40&progressivo=0&tipoSerie=SG&tipoSupplemento=SO . Conventional annual rate only. Import coverage still needs verification.

1.70.1: archivio beta scaricabile separatamente da GitHub; la pubblicazione verifica conteggi per alimentazione, non l'identità di ogni variante. Fonte ufficiale annuale invariata, possibilità di ripetere l'import via workflow_dispatch. Dati convenzionali 2026, non tariffe settimanali; copertura e diritti di riuso da verificare prima della commercializzazione.

1.70.2: alias marca e varianti modello con sigle separate/unite, ordinamento candidati per potenza e cilindrata nominale; nessuna nuova assegnazione automatica per semplice somiglianza. Build 1.70.1: 3.141 righe annuali, non conteggio auto uniche.

1.70.4: ACI riferita all'alimentazione costruttiva della motorizzazione, non al carburante attivo; per GPL/metano si usa la categoria corrispondente anche quando si viaggia a benzina. Vecchi valori riferiti alla categoria benzina-only di una bifuel non vengono riutilizzati automaticamente. Corrispondenze con potenza esplicitamente incompatibile escluse per benzina/diesel/GPL; CNG può avere potenze distinte. Copertura dell'archivio non ampliata da questo rilascio.

1.70.4.1: importazione mista riconosce BENZ+MET, MET, G-TEC, intestazioni di sezione benzina/metano e GPL; i nomi generici ereditano solo sezioni univoche. Alias esatto Qubo, tariffa esclusivamente da riga importata ufficiale. Nessuna tariffa Qubo hardcoded: fonti secondarie non concordi. Nuova build riattiva importazione per cambio hash script.

1.70.4.2: pacchetto dati schema v2 su release catalog-2026-v2, non usa il vecchio ZIP per evitare che una classificazione obsoleta prevalga sul catalogo incluso. Qubo ID 23513, 0,4032 €/km, fonte primaria verificata: GU n. 297 del 23 dicembre 2025, S.O. 40 p. 67. Riga di fallback da fonte primaria qualora assente dall'import. Nessuna garanzia di copertura generale.
