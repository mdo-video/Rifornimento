# Tank capacity index
Separate ODbL 1.0 database generated from https://github.com/gor3a/vehicle-makes-models/tree/ad1d97654d7ac50b393bfeafad3b8b21f5f15657 (upstream autoevolution.com). Reproducible using `python3 app/tools/build_tanks.py app/assets`. Generated index and license included in APK assets. No change to existing vehicle database.

Release builds reuse the tested index from the immutable, SHA-256-verified v1.39 APK in this repository's releases, with Actions caching. The upstream generation script is only needed when deliberately refreshing the dataset. The included ODbL attribution/license remains unchanged.
