# ACI 2026
Source: https://aci.gov.it/servizio/fringe-benefit/ (annual tables; ACI site CC BY 4.0, attribution ACI / GU 297 of 23 Dec 2025). Separate official weekly reimbursement service: https://aci.gov.it/servizio/costi-chilometrici-di-esercizio/ (authentication required). Import only name, fuel and conventional €/km from the listed official files. No authentication bypass. Build is fail-soft if spreadsheets unavailable or schema unknown. Match exact normalized names only for automatic use; other candidates require confirmation. Coverage limited to imported files and supported fuel types. The existing Panda reference is retained. No verified live download in development environment.

## 1.58
Partial verified imports are kept independently. Coverage report records source status and counts; unknown fuel labels are omitted rather than guessed. Annual conventional data is not the weekly reimbursement rate.
