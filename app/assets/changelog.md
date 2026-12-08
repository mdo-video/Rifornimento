# Rifornimento 1.79.2 — Una foto per il cruscotto

- Foto dei livelli: lettura OCR locale aggiuntiva dei km totali e dell'autonomia quando etichettata esplicitamente; dati separati e modificabili. Su bifuel l'autonomia non viene attribuita automaticamente a un serbatoio. Conferma esplicita del chilometraggio, controllo rispetto allo storico, riuso su richiesta nel registro rifornimenti senza creare spese fittizie.
- Memoria geometrica per veicolo, variante e carburante per indicatori orizzontali rilevati: dopo la conferma, associazione soltanto a un nuovo candidato compatibile e non ambiguo. Possibilità di cancellare la calibrazione. Non salva immagini o vecchie percentuali; non è addestramento neurale. Lancette e CNG conservano i lettori dedicati.
- Test Java per calibrazione, cambio inquadratura e ambiguità inseriti in CI. Compilazione e prova su Android da verificare; OCR su display reali non garantito. Nessuna nuova dipendenza.
