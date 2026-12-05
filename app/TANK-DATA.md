# Tank capacity index
Separate ODbL 1.0 database generated from https://github.com/gor3a/vehicle-makes-models/tree/ad1d97654d7ac50b393bfeafad3b8b21f5f15657 (upstream autoevolution.com). Reproducible using `python3 app/tools/build_tanks.py app/assets`. Generated index and license included in APK assets. No change to existing vehicle database.

Release builds reuse the tested index from the immutable, SHA-256-verified v1.39 APK in this repository's releases, with Actions caching. The upstream generation script is only needed when deliberately refreshing the dataset. The included ODbL attribution/license remains unchanged.

## 1.61
Separate manufacturer reference for factory Lancia Ypsilon 1.2 69 CV LPG, 30.5 L usable: https://www.media.stellantis.com/it-it/lancia/press/un-nuovo-spot-per-la-gamma-ecochic-di-lancia-ypsilon-e-lancia-musa ; Lancia technical sheet 2020 and 2017 owner's manual. Exact variant only; preserve existing saved capacity and do not infer capacity for other LPG/CNG vehicles.

1.70.1: aggiornamento online del pacchetto derivato ODbL con licenza inclusa. La fonte e la versione del dataset serbatoi restano quelle precedenti; non viene dichiarato alcun ampliamento GPL/CNG. Ricerca manuale dei candidati anche quando anno/cilindrata non sono disponibili, senza riempimento automatico ambiguo.

1.70.2: normalizzazione alias marca e tolleranza di 1 CV per denominazione tecnica identica, anno/cilindrata/alimentazione coerenti e capacità non conflittuali. Ranking candidati; nessuna inferenza da sola famiglia. Build 1.70.1: 19.771 righe benzina/diesel, ancora nessuna riga GPL/metano nell'indice generale.
