# Rifornimento 1.77.1 — Aggiornamenti senza blocco API

- Controllo tramite manifest pubblico della release, senza dipendenza primaria dalle API REST GitHub. Fallback API per compatibilità.
- Il manifest contiene versione, URL esatto, dimensione e SHA-256 dell'APK firmato; verifiche di firma e integrità invariate.
- Controlli automatici distanziati a un'ora; controllo manuale sempre disponibile. Se il controllo fallisce, collegamento diretto alla release.
- Redesign 1.77 invariato.