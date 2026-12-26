# Gemini in Salute veicolo (opzionale)

La build standard non contiene Firebase AI Logic e non trasmette osservazioni. La bacheca, il monitoraggio locale e l'esportazione funzionano indipendentemente da Gemini.

Per attivare l'analisi nell'app:
1. Crea un progetto Firebase **Spark** (senza fatturazione) e registra l'app Android `com.mdovideo.rifornimento`.
2. Abilita Firebase AI Logic con **Gemini Developer API**, non l'API Enterprise/Vertex AI. Verifica che il modello `gemini-3.5-flash-lite` abbia quota gratuita sul progetto. Se non è disponibile gratuitamente, lascia l'integrazione disattivata.
3. Configura Firebase App Check con Play Integrity e SHA-256 del certificato dell'APK firmato. Imposta i requisiti per distribuzione esclusivamente fuori Google Play, verifica sul dispositivo e abilita l'enforcement per AI Logic. Non usare il debug provider in una release distribuita.
4. Scarica il file Android `google-services.json`. Non usare una chiave Gemini, una chiave di service account o un segreto privato. Aggiungi il JSON come secret GitHub Actions `RIFORNIMENTO_FIREBASE_CONFIG`. Il workflow estrae solo i parametri client Firebase del package corretto; la build non necessita di un server proprio. I parametri client Firebase sono per definizione presenti nell'app; la sicurezza del backend dipende dalle API autorizzate e da App Check.
5. Ricompila e pubblica con versionCode incrementato. Il controllo di dimensione e firma esistente rimane obbligatorio. Il modello non si scarica sul telefono.
6. Apri Salute veicolo, raccogli un'osservazione locale, conferma l'invio del report, verifica risposta e quota. Le richieste sono manuali, limitate localmente a 3 tentativi giornalieri; non si passa automaticamente a fatturazione per errori o quote esaurite.

Documentazione ufficiale:
- https://firebase.google.com/docs/ai-logic/get-started
- https://firebase.google.com/docs/ai-logic/pricing
- https://firebase.google.com/docs/app-check/android/play-integrity-provider
