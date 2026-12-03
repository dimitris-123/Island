# 01 — Project setup

**Προαπαιτούμενα:** —.

## Τι φτιάχνεις
Δημιούργησε Java project στο VS Code με JDK 21, JavaFX 21, JSON-P, package medialab.island, ελάχιστο Maven, .gitignore και οδηγίες εκτέλεσης.

## Βήματα
1. Έλεγξε `java -version`, `javac -version`, `mvn -version`, `git --version`. Το Maven να χρησιμοποιεί JDK 21. Εγκατάστησε μόνο αν λείπει κάτι. Στο VS Code χρειάζεται υποστήριξη Java (Extension Pack for Java).
2. Κάνε clone το Island ή, αν υπάρχει τοπικά, άνοιξε τον φάκελο και έλεγξε `git status` πριν το pull.
3. Δημιούργησε απλό `pom.xml` με Java release 21, UTF-8, JavaFX controls 21, JSON-P API και συμβατό provider (μία τεχνολογία JSON), JavaFX Maven plugin για εκτέλεση. Καθόρισε συγκεκριμένες συμβατές εκδόσεις. Όχι module-info, FXML, JUnit ή άλλα frameworks.
4. Δημιούργησε `src/main/java/medialab/island/ui/MainApp.java`, με `extends Application`, `start(Stage)` και `main` που καλεί `launch(args)`. Βάλε Scene, απλό Pane, τίτλο MediaLab Energy Island και `show()`.
5. Από τη ρίζα: `mvn clean compile`, `mvn javafx:run`. Δοκίμασε και ένα μικρό JSON read σε απλό test harness ώστε να επιβεβαιώσεις τον provider. Για standard Java tests: `mvn test-compile` και εκτέλεση της main του test από το VS Code (το `mvn test` μόνο του δεν εκτελεί τέτοιους ελέγχους).
6. Αγνόησε `target/`, τοπικά IDE settings και αρχεία build στο Git. Τεκμηρίωσε JDK, εκδόσεις και εντολές στο README. Commit/push αφού τρέξει.

**Εκφώνηση:** JavaFX, μία JSON βιβλιοθήκη, standard Java. **Επιλογές ομάδας:** VS Code, εκδόσεις 21 και Maven για αναπαραγώγιμο build. **Μελέτη:** Unit 02 (compile/bytecode), Unit 05 (packages), Unit 07 σελ. 32 (JSON-P), Unit 10 σελ. 9–11 (Stage/Scene/Application).

## Ολοκληρώνεται όταν
- [ ] Το build περνά και ανοίγει κενό παράθυρο MediaLab Energy Island. Τα tests τρέχουν με τεκμηριωμένη εντολή.
- [ ] Έχουν προστεθεί τα σχετικά tests/έλεγχοι και το project συνεχίζει να χτίζεται.

[Roadmap](README.md) · [Επόμενο task](02-island-model.md)
