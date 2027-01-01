# Μορφές δεδομένων

## Δεσμευτικά σενάρια (οδηγός §1–7)

```text
medialab/scenarios/<scenarioId>/
  island.json
  catalog.json
  days/weights.json
  days/<filename>.csv
```
Όλα UTF-8, δεκαδική τελεία. Το όνομα φακέλου είναι ID. Τα πραγματικά a/b είναι μερικώς διαθέσιμα· βλ. [κατάσταση](../medialab/scenarios/README.md).

- island.json: name, width, height, budget, map, units, sites. Χάρτης ακριβώς height×width, σύμβολα ~ . ^ H. DIESEL: id,type,x,y,pmin,pmax,fuel,co2,start. LOAD: id,type,x,y,category,scale. Site: id,x,y,allowed. Μοναδικά IDs και κελιά μεταξύ units/sites, ακριβώς ένα DIESEL· φορτία σε H, diesel και sites σε . ή ^.
- catalog.json: items με id,type,size,capex,life. WIND επιπλέον cutin,rated,cutout. BATTERY επιπλέον pmax,eff,soc_min,soc_max. Ελέγχονται όλοι οι τύποι/περιορισμοί του οδηγού (§4), χωρίς αλλαγή των ονομάτων.
- days/weights.json: {"weights":{"example.csv":365}} ως παράδειγμα μορφής, όχι επίσημα βάρη. Θετικοί ακέραιοι, άθροισμα 365. CSV με header hour,solar,wind_ms και όλες τις χρησιμοποιούμενες κατηγορίες· ακριβώς 24 διαδοχικές ώρες 0–23. Επιπλέον στήλες/μη αναφερόμενα CSV αγνοούνται. solar 0–1, wind/προφίλ μη αρνητικά.

## Αποθήκευση σχεδίων και αποτελεσμάτων

Τα αρχεία βρίσκονται στο `medialab/results/`. Κάθε αρχείο έχει `schemaVersion` 1 και `scenarioId` ίσο με το όνομα του φακέλου σεναρίου.

Ένα αρχείο `<name>.plan.json` αποθηκεύει την ανάθεση ανά θέση. Οι θέσεις που απουσιάζουν είναι κενές.

```json
{"schemaVersion":1,"kind":"plan","scenarioId":"a","name":"example","assignments":{"s3":"pv100"}}
```

Ένα αρχείο `<name>.results.json` έχει `kind` ίσο με `results`. Περιλαμβάνει τη μέθοδο (`EXHAUSTIVE` ή `HEURISTIC`), τα `threads`, το `status` (`COMPLETED` ή `CANCELLED`), το `evaluatedCount` και το `bestCostHistory` με ζεύγη `evaluatedCount` και `annualCost`. Η λίστα `plans` περιέχει έως δέκα διαφορετικά αποδεκτά σχέδια κατά αύξον ετήσιο κόστος. Κάθε γραμμή περιλαμβάνει κατάταξη, αναθέσεις, οικονομικούς και ενεργειακούς δείκτες. Το `renewableShare` είναι κλάσμα ή `null` για μηδενική ζήτηση.

Η φόρτωση ελέγχει τα IDs και τη συμβατότητα με το τρέχον σενάριο. Για αποθηκευμένες κατατάξεις επαναξιολογεί τις αναθέσεις και απορρίπτει παρωχημένους δείκτες. Το CSV έχει μία γραμμή ανά σχέδιο, στήλες δεικτών με μονάδες και μία στήλη ανά θέση. Η εγγραφή του `island.json` γίνεται με ρητή κλήση αποθήκευσης και επικύρωση του νέου νησιού με τα υπάρχοντα δεδομένα πριν αντικατασταθεί το αρχείο.
