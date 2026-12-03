# Αρχιτεκτονική (πρόταση)

Οι παρακάτω κλάσεις είναι ενδεικτικά ονόματα, όχι δεσμευτικά. Κρατάμε απλό OOP και αποφεύγουμε frameworks εκτός εκφώνησης.

| Package | Ευθύνη / βασικοί τύποι |
|---|---|
| model | Terrain, Position, Island, DieselUnit, LoadUnit, Site, CatalogItem (PV/Wind/Battery), Catalog, Plan, DayProfile, Scenario |
| io | ScenarioLoader, ScenarioRepository, PlanRepository, ResultRepository, CsvExporter, ScenarioValidator, PlanValidator, ValidationIssue (file, element, message) |
| simulation | RenewableCalculator, BatteryState, DieselState, DispatchController, HourResult, DaySimulator, DayResult, AnnualEvaluator, EvaluationResult |
| optimization | Optimizer, ExactOptimizer, HeuristicOptimizer, SearchResult, SearchProgress, TopPlans |
| ui | MainApp, AppState, MapView, EditorController, SimulationController, OptimizationController, ResultsController |

## Απλοποίηση
Πέντε packages, όχι υποχρεωτικά όλες οι ενδεικτικές κλάσεις. Απλές κλάσεις με private πεδία και constructors, κληρονομικότητα μόνο όπου έχει νόημα (π.χ. CatalogItem). JavaFX απευθείας σε Java, με διαχωρισμό μοντέλου και GUI, χωρίς FXML. Ένας κοινός validator στο io και ένας evaluator στο simulation. Μην προσθέτεις επίπεδα abstraction χωρίς πραγματική ανάγκη. Βάση: Units 03–05, 06–07, 08, 10.

## Ροή
Loader → validation → Scenario/Plan → DaySimulator → AnnualEvaluator → Optimizer. Το UI χρησιμοποιεί τις ίδιες υπηρεσίες. Ο evaluator δεν γνωρίζει JavaFX και ο optimizer δεν επαναϋλοποιεί τον προσομοιωτή. Το UI κρατά draft, ενεργό έγκυρο scenario και plan· η αναζήτηση παίρνει snapshot, όχι live mutable αντικείμενα. Οι runtime καταστάσεις diesel και μπαταριών δημιουργούνται ανά προσομοίωση ημέρας, όχι μέσα σε κοινόχρηστα catalog items.

## Συμβάσεις
- Συντεταγμένες x=στήλη, y=γραμμή. Διατήρηση σειράς sites, IDs ως strings, μη σταθερός αριθμός κελιών/ημερών/κατηγοριών.
- Μεγέθη σε kW/kWh/€, ωριαίο βήμα 1 h. Υπολογισμοί double, ανοχή μόνο για σφάλμα κινητής υποδιαστολής· όχι στρογγυλοποίηση ανά ώρα.
- Λάθη εισόδου με αρχείο/στοιχείο/μήνυμα, χωρίς τερματισμό GUI. Καμία προσομοίωση άκυρου scenario/plan.
- Το JavaFX thread χειρίζεται μόνο GUI. ExecutorService για optimization, ασφαλείς ενημερώσεις FX thread, ακύρωση και τερματισμός workers.
- Αποτελέσματα ώρας ανά μονάδα και συνολικά, ώστε GUI και αξιολόγηση να χρησιμοποιούν την ίδια αλήθεια.

Βλ. [παραδοχές](decisions.md) και [roadmap](../tasks/README.md).
