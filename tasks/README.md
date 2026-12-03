# Roadmap — 24 tasks

Κάνε ένα task κάθε φορά, με μικρό commit και έλεγχο πριν προχωρήσεις. Η σειρά είναι το προτεινόμενο μονοπάτι από το μηδέν. Τα προαπαιτούμενα επιτρέπουν και παράλληλη δουλειά. Κάθε task έχει ένα κύριο παραδοτέο και συγκεκριμένο κριτήριο ολοκλήρωσης. Ο φόρτος είναι προσεγγιστικός, όχι υπόσχεση ίσων ωρών: αν κάποιο task μεγαλώσει, σπάστε το πριν ξεκινήσει. Δεν έχουν ανατεθεί άτομα.

| Task | Προαπαιτούμενα | Παραδοτέο |
|---|---|---|
| [01 — Project setup](01-project-setup.md) | — | Build και κενό παράθυρο |
| [02 — Island model](02-island-model.md) | 01 | Νησί στη μνήμη |
| [03 — Catalog & plan model](03-catalog-plan-model.md) | 02 | Κατάλογος και σχέδιο |
| [04 — JSON loader](04-json-loader.md) | 02–03 | JSON στη μνήμη |
| [05 — Day profiles & weights](05-day-loader.md) | 03–04 | CSV και βάρη |
| [06 — Scenario validation](06-scenario-validation.md) | 04–05 | Έγκυρο Scenario |
| [07 — Plan validation & CAPEX](07-plan-validation.md) | 03,06 | Συμβατό σχέδιο / CAPEX |
| [08 — Renewables & demand](08-renewables-load.md) | 03,06 | Παραγωγή και ζήτηση |
| [09 — Battery operation](09-battery-model.md) | 03,07 | Κατάσταση μπαταρίας |
| [10 — Hourly dispatch & diesel](10-hour-dispatch.md) | 08–09 | Μία ώρα λειτουργίας |
| [11 — 24-hour simulation](11-day-simulation.md) | 05,10 | Μία ημέρα λειτουργίας |
| [12 — Annual evaluation](12-annual-evaluation.md) | 07,11 | Ετήσιο κόστος |
| [13 — Exact search & pruning](13-exact-search.md) | 12 | Εγγυημένο optimum |
| [14 — Top-10 & search contract](14-ranking-results.md) | 13 | Κατάταξη και κοινό API |
| [15 — Heuristic search](15-heuristic-search.md) | 12,14 | Ευρετική |
| [16 — Parallel search & cancellation](16-parallel-search.md) | 14–15 | Threads / cancel |
| [17 — Persistence & scenario discovery](17-persistence.md) | 06–07,12,14 | Αποθήκευση και ανάκτηση |
| [18 — JavaFX shell & map](18-ui-shell.md) | 01–03,06 | Παράθυρο και χάρτης |
| [19 — Editor: terrain & placement](19-editor-terrain.md) | 06,18 | Επεξεργασία χάρτη |
| [20 — Editor: properties & plans](20-editor-properties.md) | 07,17,19 | Φόρμες και σχέδια |
| [21 — Simulation UI](21-simulation-ui.md) | 11–12,18,20 | Ωριαίο playback |
| [22 — Optimization UI](22-optimization-ui.md) | 14–16,18,20 | Οθόνη αναζήτησης |
| [23 — Results & export UI](23-results-ui.md) | 17,20–22 | Πίνακας και export |
| [24 — Integration & delivery](24-integration-delivery.md) | 01–23 | Τελικός έλεγχος |

## Κοινές οδηγίες υλοποίησης
- Πρώτα η απλούστερη λειτουργική λύση που καλύπτει την εκφώνηση. Οι ενδεικτικές κλάσεις δεν είναι υποχρεωτικές.
- VS Code, JDK 21, JavaFX 21, JSON-P, ελάχιστο Maven. Πέντε packages: model, io, simulation, optimization, ui.
- Validators στο io, ετήσια αξιολόγηση στο simulation. GUI με Java κώδικα χωρίς FXML. Έλεγχοι με απλή Java και ρητή αποτυχία όταν το αποτέλεσμα είναι λάθος (χωρίς JUnit).
- Οι αναφορές στα Units είναι βοήθημα μελέτης· η εκφώνηση και ο οδηγός σεναρίων παραμένουν δεσμευτικοί.

## Ορόσημα
- 01–07: δεδομένα και έλεγχοι.
- 08–12: λειτουργική προσομοίωση και ετήσια αξιολόγηση.
- 13–16: exact/heuristic, κατάταξη, threads.
- 17–20: αποθήκευση και editor.
- 21–24: simulation/optimization/results GUI και παράδοση.

Για δύο άτομα: μοιράστε σε κάθε ορόσημο ανεξάρτητα tasks, με εναλλαγή backend/GUI και αμοιβαίο review. Μην εξισώνετε πλήθος tasks με ώρες. Όλα τα tasks αρχικά είναι προς υλοποίηση. Τα αρχεία a/b είναι προσωρινά ελλιπή (βλ. [κατάσταση](../medialab/scenarios/README.md)).
