# Rifornimento 1.79.1 — Contachilometri da fotografia (beta)

- Registra rifornimento > Leggi km dal cruscotto: fotocamera o galleria, OCR locale con modalità testo sparso e secondo tentativo quando necessario.
- Riconoscimento di valori interi in km o etichette ODO; gestione separatori delle migliaia, esclusione di autonomia, parziali, velocità e intervalli di manutenzione esplicitamente identificati. Più candidati richiedono scelta; valore sempre modificabile.
- Avviso in caso di incongruenza con lo storico alla data del rifornimento. Nessun salvataggio automatico; foto elaborate localmente e file temporanei eliminati dal flusso esistente.
- Test Java del parser inclusi nella CI. Non è un lettore dedicato a tutti i display a sette segmenti: riconoscimento su foto reali e Android ancora da verificare. Nessuna nuova libreria o modifica ai calcoli e alle letture serbatoi.
