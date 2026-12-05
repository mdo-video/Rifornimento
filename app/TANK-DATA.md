# Tank capacity index
Separate ODbL 1.0 database generated from https://github.com/gor3a/vehicle-makes-models/tree/ad1d97654d7ac50b393bfeafad3b8b21f5f15657 (upstream autoevolution.com). Reproducible using `python3 app/tools/build_tanks.py app/assets`. Generated index and license included in APK assets. No change to existing vehicle database.

Release builds reuse the tested index from the immutable, SHA-256-verified v1.39 APK in this repository's releases, with Actions caching. The upstream generation script is only needed when deliberately refreshing the dataset. The included ODbL attribution/license remains unchanged.

## 1.61
Separate manufacturer reference for factory Lancia Ypsilon 1.2 69 CV LPG, 30.5 L usable: https://www.media.stellantis.com/it-it/lancia/press/un-nuovo-spot-per-la-gamma-ecochic-di-lancia-ypsilon-e-lancia-musa ; Lancia technical sheet 2020 and 2017 owner's manual. Exact variant only; preserve existing saved capacity and do not infer capacity for other LPG/CNG vehicles.

1.70.1: aggiornamento online del pacchetto derivato ODbL con licenza inclusa. La fonte e la versione del dataset serbatoi restano quelle precedenti; non viene dichiarato alcun ampliamento GPL/CNG. Ricerca manuale dei candidati anche quando anno/cilindrata non sono disponibili, senza riempimento automatico ambiguo.

1.70.2: normalizzazione alias marca e tolleranza di 1 CV per denominazione tecnica identica, anno/cilindrata/alimentazione coerenti e capacità non conflittuali. Ranking candidati; nessuna inferenza da sola famiglia. Build 1.70.1: 19.771 righe benzina/diesel, ancora nessuna riga GPL/metano nell'indice generale.

## 1.70.3 — capacità utili e verifica del dato
- Lancia Ypsilon 1.2 69 CV Ecochic GPL: 40 L benzina, 30,5 L GPL. Scheda ufficiale del 2012: https://www.media.stellantis.com/it-it/lancia/press/un-nuovo-spot-per-la-gamma-ecochic-di-lancia-ypsilon-e-lancia-musa ; libretto MY23 p.31: https://aftersales.fiat.com/eLumData/IT/70/402_YPSILON/70_402_YPSILON_603.85.890_IT_01_07.23_L_GL/70_402_YPSILON_603.85.890_IT_01_07.23_L_GL.pdf . Profilo generico 1.2 solo suggerimento da confermare, non assegnazione automatica.
- Fiat Panda 1.2 EasyPower 69 CV, scheda lancio 2012: 37 L benzina, 30,5 L GPL utile (non 38 L lordi): https://www.media.stellantis.com/it-it/fiat/press/la-nuova-fiat-panda-anche-in-versione-easypower-a-doppia-alimentazione-gpl-benzina
- Fiat Panda 0.9 Natural Power 80 CV, scheda lancio 2012: 35 L benzina, circa 12 kg CNG (non 72 L volume bombole): https://www.media.stellantis.com/it-it/fiat/press/fiat-panda-natural-power-al-via-gli-ordini-del-primo-due-cilindri-a-metano
- Dacia Sandero/Stepway e Jogger Eco-G 120 gamma 2026: 49,6 e 48,8 L GPL rispettivamente: https://media.dacia.it/la-gamma-dacia-2026-rinnova-design-motori-e-equipaggiamenti/?lang=ita
- Le fonti documentano specifiche di serie; non dedurre capacità da sola famiglia o per impianti aftermarket. Il formato tanks.tsv ammette ora carburanti 2/3: capacità GPL in litri utili e metano in kg. L'archivio generale storico resta benzina/diesel finché non vengono importati dati aggiuntivi verificati. Il codice non effettua scraping dei manuali.

1.70.4: riferimento consumi WLTP Lancia Ypsilon 2021 dal listino dicembre 2021, p. 3: https://www.media.stellantis.com/uploads/it/model-pricelist/listinolanciaypsilonserie410dicembre2021-61fbd8e8dc815.pdf . Per 1.2 GPL 69 CV: benzina 6,1–6,2 L/100 km, GPL 7,6–7,7 L/100 km; per 0.9 metano: benzina 6,5–6,6 L/100 km, metano 4,1–4,2 kg/100 km. Suggerimento conservativo all'estremo superiore, non consumo reale; conferma dei valori precedenti divergenti. Altri veicoli richiedono dati specifici, non inferenza dal modello Lancia.

Per la specifica Ypsilon 1.2 LPG 69 HP, l'intervallo aperto 2021– del catalogo viene trattato come generazione documentata (listino 2021 e libretto 2023), non come data di immatricolazione; dati comunque correggibili. Gli altri intervalli aperti non ricevono automaticamente capacità da fonti riferite a un solo anno.
