# Rifornimento 1.59 — backup e ripristino

- Impostazioni: esportazione e ripristino del garage, storico, capacità, livelli, autonomia, consumi, tariffe ACI, preferenze e ultimo viaggio per auto.
- Ripristino disponibile anche al primo avvio. File portabile .rifornimento con verifica SHA-256 e limite dimensione; anteprima prima di sostituire i dati.
- Copia locale precedente, staging dei profili e recupero dopo interruzione. Non include GPS, foto, cache prezzi o APK; include indirizzi dei viaggi salvati e non è cifrato.
- Test JVM del formato, corruzione, ripristino tra profili identici, recupero e annullamento ripristino.
- Preparazione alla migrazione della firma. Firma legacy invariata: la migrazione effettiva richiede verifica del backup su dispositivo e nuova chiave privata sotto controllo del proprietario.
