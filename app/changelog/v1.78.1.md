# Rifornimento 1.78.1 — Lettura CNG più robusta

- Rilevamento dei display rossi saturi con soglie aggiuntive, verifica dei quattro contorni delle tacche e geometria più flessibile. Lettura precedente esplicitamente distinta da un risultato fotografico.
- Prove Java locali: fotografia originale Qubo, immagine ritoccata e ritaglio del nuovo screenshot, tutte con 1/4 tacche. Le immagini ritoccate non costituiscono una misura attendibile del carburante reale. Le foto private non sono nel repository.
- Test sintetici per tutte le combinazioni da 0 a 4 tacche e rifiuto di immagini uniformi. La stima rimane indicativa, in particolare in riserva; conferma dell'utente necessaria. Build e verifica Android da completare.
- Nessun modello neurale o API cloud aggiunti in questo aggiornamento.
