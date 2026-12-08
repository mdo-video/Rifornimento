# Rifornimento 1.79 — Scansione scontrini (beta)

- Registra rifornimento > Scansiona scontrino: fotocamera, galleria o testo incollato. OCR locale Tesseract4Android 4.9.0 con modello italiano; testo modificabile e anteprima prima di compilare il modulo.
- Riconoscimento di importo, quantità, prezzo unitario, carburante, data, contachilometri e distributore se esplicitamente presenti. Rifiuto di importi multipli o incoerenti, unità errate e discrepanze quantità × prezzo. Campi mancanti non inventati. Nessun salvataggio automatico o invio della foto a server.
- Test del parser aggiunti alla CI. Build richiede il pacchetto OCR e il modello verificato; compatibilità nativa, licenze, peso APK e lettura delle foto reali da verificare. Nessuna modifica alle formule carburante o ai registri esistenti.
