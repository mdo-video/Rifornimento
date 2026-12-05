# Audit 1.69 — verifiche e limiti

| Area | Risultato |
| --- | --- |
| Viaggio e soste | Correzioni per direzione esplicita, geometria locale, riserva, annullamento, prezzi non finiti e cache. Test sintetici per andata/ritorno. |
| Dati carburanti | Lettura interrompibile, limite download 64 MiB, eliminazione temporanei in errore, date cache future non valide. |
| Garage e storico | Protezione dei valori numerici del veicolo, espansione sincronizzata, budget calcolato da uno snapshot del registro. Test di isolamento già presenti ed estesi. |
| Backup | Ispezionati formato, staging e rollback; non modificati formato e migrazione. Eseguire ripristino reale prima di migrare firma. |
| Interfaccia | Dicitura confronto quando il riferimento coincide con il piano scelto; nessuna promessa di risparmio. |

## Ancora aperto
- Test Android per accessi e carreggiate, viaggi lunghi e nuovi percorsi senza cache; misurare CPU/RAM, tempi e batteria prima di affermare miglioramenti quantitativi.
- Audit completo MainActivity, updater, widget, foto, job in background, accessibilità e regressioni UI; nessuna rimozione di codice non dimostrato obsoleto.
- Verificare cataloghi ACI/serbatoi e veicoli bifuel, dati cartografici, prezzi e licenze; distribuzione mappe autorizzata; migrazione della firma. Vedere COMMERCIAL-READINESS.md.

Questa è una revisione mirata delle aree a rischio, non una certificazione dell'intera applicazione.
