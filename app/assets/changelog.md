# Rifornimento 1.74.1 — consumo dichiarato e pianificazione

- Catalogo: il valore grezzo rimane salvato, mentre Home, Garage, Viaggio e widget leggono una stima di pianificazione distinta per benzina/diesel. Anche i profili esistenti con fonte catalogo riconosciuta ricevono la stessa logica, senza migrazione distruttiva né aumento cumulativo. Manuale e pieno-pieno invariati.
- Stime mirate per MiTo 105 CV e 500X 95 CV, con corrispondenza esatta; per gli altri modelli margine indicativo per anno/carburante, non dato reale. Nessuna correzione statistica per GPL/metano in assenza di evidenza. Evita precompilazione da riga con carburante diverso.
- Conferma veicolo: dichiarato e consumo usato separati, valore personalizzato precedente conservato. Test JVM regressione. Fonti e limiti in CONSUMPTION-DATA.md. Non è un archivio universale di misurazioni reali.
