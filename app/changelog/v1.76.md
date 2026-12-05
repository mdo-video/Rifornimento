# Rifornimento 1.76 — consumi bifuel e qualità catalogo

- Storico: consumo misurato separato per alimentazione su veicoli bifuel. Due pieni della stessa alimentazione, quantità di tutti i rifornimenti intermedi, contachilometri a entrambi i pieni e distanza specifica dichiarata sul secondo pieno. Nessuna attribuzione automatica del chilometraggio totale. Intervalli incompleti o incoerenti esclusi. Le unità restano L o kg. Applicazione con conferma al carburante scelto senza cambiare quello attivo.
- Registrazione: campo facoltativo visibile solo per pieni bifuel; nessuna nuova conferma obbligatoria. Registro e CSV mantengono distanza specifica. Formato storico legge le versioni precedenti; evitare downgrade dopo l'uso del nuovo campo.
- Catalogo: risultati identici raggruppati; consumi discordanti per identica variante/anno/alimentazione non vengono arbitrariamente scelti. Copertura dei dati esterni invariata; nessun nuovo dato di fabbrica inventato.
- Test JVM per intervalli, isolamento alimentazioni, esportazione e duplicati. Nessuna modifica alle foto, mappe, routing o manutenzione. Verifica Android ancora necessaria.
