# Rifornimento 1.58 — consolidamento

- Importazione ACI: le fonti leggibili non vengono più scartate per un singolo foglio incompatibile; report di copertura, cache separata per fonte, corrispondenze esatte non ambigue e conferma per le altre. Archivio convenzionale 2026, non tariffe settimanali.
- Aggiornamenti: verifica SHA-256 e dimensione dichiarate da GitHub, nome esatto dell'asset, host HTTPS autorizzati, firma e versione, verifica anche prima dell'installazione. Una vecchia cache non verificata richiede nuovo download.
- Garage: isolamento del registro durante le operazioni, validazione profili, aggiornamento widget dopo modifica autonomia, protezione contro la registrazione su un veicolo cambiato.
- Test JVM per garage, corrispondenze ACI e integrità APK, test importatore su foglio sintetico.
- Piano di migrazione della firma in SECURITY.md. La chiave legacy resta per compatibilità ed è da considerare compromessa: non distribuire ampiamente la beta prima della migrazione. Nessun reset dei dati o della firma in questa versione.
