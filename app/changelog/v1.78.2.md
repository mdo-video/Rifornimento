# Rifornimento 1.78.2 — Due carburanti dalla stessa foto

- Fiat Qubo Natural Power: riconoscimento separato di lancetta benzina e tacche CNG nella stessa fotografia, con proposte e conferme indipendenti. I livelli non riconosciuti non sono selezionati per il salvataggio; correzione manuale della lancetta e delle tacche sempre disponibile. Budget e alimentazione selezionata invariati.
- Lettore della lancetta ancorato al display LCD, con ricerca dell'arco, contrasto radiale e rifiuto delle direzioni ambigue. Stima indicativa arrotondata al 5%, non misura esatta di litri.
- Test Java locale del lettore lancetta: foto originale ridimensionata con geometria LCD rilevata a parte, circa 20%; foto ritoccata con ancore a basso contrasto 20–25%; test sintetico lancetta e immagine uniforme passati. Foto private non incluse. Test CI aggiunti; verifica completa Android ancora necessaria.
- Nessun modello neurale o API cloud aggiunto. Il riconoscimento analogico automatico resta specifico al quadro Qubo con display compatibile; fallback guidato negli altri casi.
