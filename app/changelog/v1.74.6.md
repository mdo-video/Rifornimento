# Rifornimento 1.74.6 — conservazione delle miniature

- Foto automatiche riuscite migrate dalla cache v12 all'archivio privato permanente; immagine e crediti pubblicati insieme. Una ricerca senza risultato non sostituisce una foto già disponibile con la stessa chiave. Il cambio colore continua a usare una chiave separata; foto personali prioritarie.
- Riferimenti fotografici controllati per modello/intervallo/colore tramite manifest estendibile, prima della ricerca generale. Qubo argento, MiTo bianca restyling 2016, 500X bianca restyling 2018; allestimenti indicativi. Ypsilon MY21 nera: simulazione dichiarata già esistente. Licenze verificate online prima di salvare. Test contro modello/colore/anno errato.
- Reset soltanto dei tentativi falliti, non delle miniature v12. Mantiene ottimizzazioni 1.74.5. Le foto cancellate dal sistema prima della migrazione richiedono un nuovo download; disponibilità reale su Android da verificare. L'archivio di riferimenti non copre tutti i modelli.

- Test JVM per persistenza dopo cancellazione della cache, mancata sostituzione di foto riuscite, chiavi colore separate e pubblicazione atomica dei crediti. Accetta anche la denominazione CC0 1.0. Ypsilon mantiene priorità della ricerca foto reale nera prima della simulazione.
