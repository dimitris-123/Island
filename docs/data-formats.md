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

## Δικά μας schemas (πρόταση, προς οριστικοποίηση στο Task 17)

Σχέδιο στο medialab/results/<planId>.json. Παράδειγμα:
```json
{"schemaVersion":1,"scenarioId":"a","name":"example","assignments":{"s1":"w150","s3":"pv100"}}
```
Η απουσία site από assignments σημαίνει κενή θέση. IDs αντί αντιγραφής καταλόγου. Έλεγχος ύπαρξης, συμβατότητας, διπλών κλειδιών και budget κατά τη φόρτωση/αξιολόγηση. Υπερβάσεις budget επισημαίνονται ως μη αποδεκτές· δεν εμφανίζονται στο top-10. Αν το σενάριο έχει αλλάξει, επαναξιολόγηση και σαφές μήνυμα για ασύμβατα IDs.

Αποτέλεσμα στο medialab/results/<runId>.json: schemaVersion, scenarioId, method, threads, status (COMPLETED/CANCELLED), evaluatedCount, bestCostHistory (evaluatedCount, annualCost), plans (έως 10 με assignments, capex, annualCost, emissionsKg, renewableShare, unservedKWh, curtailedKWh). Οι αποθηκευμένοι δείκτες δεν υποκαθιστούν νέο υπολογισμό σε αλλαγμένο σενάριο. CSV export: μία γραμμή ανά σχέδιο και σαφείς επικεφαλίδες/μονάδες.

Η εκφώνηση δεν ορίζει το schema των σχεδίων/αποτελεσμάτων· οι παραπάνω επιλογές είναι προτάσεις, όχι κανόνες αξιολόγησης. Να τεκμηριωθούν στην αναφορά.
