# Rifornimento 1.74.5 — prestazioni

- Foto già disponibili: coda locale indipendente dalla rete e cache bitmap 8 MB; richieste automatiche mancanti accorpate per chiave. Mantiene cache v12 e foto personali. Tentativi senza risultato limitati anche dopo riavvio (15 minuti; ricerca manuale esclusa).
- Indice foto letto una volta per processo; riuso dei metadati fra le due lingue. Nessuna modifica ai criteri di selezione generazione/colore.
- Home, Garage e Impostazioni: niente scansione completa serbatoi o ACI durante rendering; recupero per profilo asincrono, tentativi ravvicinati evitati, refresh UI solo se i parametri cambiano. Le operazioni esplicite di verifica/viaggio conservano la ricerca completa.
- Migrazione foto precedente non ricostruisce più tutta la pagina al termine. Prestazioni reali su Android ancora da misurare; nessun benchmark millisecondi dichiarato.
