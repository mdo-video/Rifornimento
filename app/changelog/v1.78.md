# Rifornimento 1.78 — Motore visivo modulare (prima fase)

- La Qubo con metano usa un lettore dedicato alle quattro tacche CNG; ricerca il display, verifica la geometria crescente delle tacche e misura il contrasto interno. Stima indicativa, avviso possibile riserva e selezione esplicita se incerta.
- Qubo benzina: lettura guidata della lancetta mediante quattro punti (perno, E, F, punta); non usa più la logica della barra orizzontale. Panda benzina e lettura generica conservate.
- Test Java locale: foto originale Qubo e varianti più scura, ridotta e inclinata, una tacca su quattro; immagine uniforme rifiutata. Foto private non incluse nel repository. Test sintetici integrati in CI.
- Questa è la base offline di visione artificiale, non ancora un modello neurale LiteRT. Nessuna API cloud, nessuna nuova dipendenza nativa. Modello generalista da selezionare/addestrare e validare prima dell'integrazione.
