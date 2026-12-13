# MDO Fluid Design 1.0 — Rifornimento
Shared family: Acqua / Rifornimento / DriveBridge / Silent.
- Product accent: green; semantic success and warning remain distinct.
- Surface levels, 1dp borders, 20dp cards, 26dp navigation, rounded line icons; preserve light/system themes and alternative accents.
- No runtime blur; prioritize readable contrast and predictable performance.
- Touch targets >=48dp where feasible; preserve existing responsive behavior and workflows.
- Android adapter: Ui.java; web adapter: web/style.css.

## Source module 1.2
Canonical Acqua commit `616e179685d9d47cb42f95225c1f683db69587b7`; vendored exact source checked byte-for-byte before compilation. Consumer supplies colors and callbacks. No parallel app or separate data store.


## 1.88 — adattamento della Home
- Home: azioni rapide in due colonne su schermi stretti o con caratteri di sistema grandi.
- Navigazione: indicatori e testi centrati entro la larghezza disponibile.
- Livello carburante: etichette accessibili per i comandi di modifica.
- Motore Fluid verificato localmente senza dipendenza dal repository Acqua durante la build.
- Dati veicolo, riconoscimento foto, calcoli, firma e aggiornamenti invariati. Verifica visiva fisica da effettuare.
