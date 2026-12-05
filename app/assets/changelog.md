# Rifornimento 1.49

- Viaggio: eliminato il blocco dopo 10 tentativi. Limite prudenziale sulle sole richieste effettive OSRM (60 al giorno), cache locale privata dei percorsi per 6 ore e riuso degli indirizzi durante la sessione.
- Modalità Solo il necessario: nessuna sosta se l'autonomia stimata basta; altrimenti calcolo del minimo per una sosta con riserva.
- Bilancio carburante e autonomia stimata all'arrivo, confronto sintetico delle categorie e form comprimibile dopo il calcolo.
- Indicazione Sul percorso per deviazioni trascurabili, avvisi quando non tutti i percorsi sono verificabili.
- Rimangono i limiti del servizio pubblico, una sola sosta e fino a 6 candidati. Nessun calcolo stradale inventato.
