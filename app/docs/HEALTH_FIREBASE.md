# Gemini online nella scheda Salute
La build standard include Firebase AI Logic. Senza configurazione non invia dati a Gemini. Monitoraggio OBD e MDO AI sono indipendenti.
1. Crea un progetto Firebase Spark senza fatturazione; registra l'app Android com.mdovideo.rifornimento.
2. Abilita Firebase AI Logic con Gemini Developer API. Verifica la disponibilità gratuita di gemini-3.5-flash-lite.
3. Configura App Check Play Integrity con SHA-256 del certificato della release e requisiti per distribuzione fuori Play Store; verifica sul dispositivo e abilita enforcement per AI Logic.
4. Scarica google-services.json. Nella scheda Salute scegli Configura Gemini > Importa file. Non usare una chiave Gemini o una chiave di service account. L'app importa solo i parametri client del package corretto; non è necessario ricompilare.
5. Analizza con Gemini e conferma l'invio del report tecnico. Massimo tre tentativi al giorno; nessun tentativo automatico.
