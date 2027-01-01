package medialab.island.io;

import java.io.IOException;
import java.nio.file.*;
import java.util.*;
import medialab.island.optimization.SearchJob;
import jakarta.json.*;
import medialab.island.simulation.*;
import medialab.island.model.*;
import jakarta.json.stream.JsonParser;
import static medialab.island.io.StorageFiles.*;

/** Σχέδια και αυτοτελείς κατατάξεις στο medialab/results. */
public final class ResultStore {
    /** Είδος αναζήτησης. */
    public enum Method {
        /** Πλήρης αναζήτηση με κλάδεμα. */
        EXHAUSTIVE,
        /** Τοπική αναζήτηση. */
        HEURISTIC
    }
    /**
     * Αποθηκεύσιμη κατάταξη αναζήτησης.
     * @param method μέθοδος αναζήτησης
     * @param rows αποδεκτές λύσεις σε αύξουσα σειρά κόστους
     */
    public enum Status { COMPLETED, CANCELLED }

    public record Ranking(Method method, int threads, Status status, long evaluatedCount,
                          List<SearchJob.Point> bestCostHistory, List<AnnualResult> rows) {
        /** Αντιγράφει τις συλλογές ώστε να διατηρηθεί το στιγμιότυπο. */
        public Ranking {
            Objects.requireNonNull(method);
            Objects.requireNonNull(status);
            rows = List.copyOf(rows);
            bestCostHistory = List.copyOf(bestCostHistory);
        }
    }

    private final Path root;

    /**
     * Ανοίγει ή δημιουργεί τον φάκελο αποτελεσμάτων.
     * @param medialab φάκελος δεδομένων medialab
     * @throws IOException αν αποτύχει η πρόσβαση ή ο έλεγχος του αρχείου
     */
    public ResultStore(Path medialab) throws IOException {
        root = Files.createDirectories(medialab.resolve("results"));
    }

    private List<String> list(String suffix) throws IOException {
        try (var files = Files.list(root)) {
            return files.filter(p -> Files.isRegularFile(p,LinkOption.NOFOLLOW_LINKS))
                    .map(p -> p.getFileName().toString()).filter(n -> n.endsWith(suffix))
                    .map(n -> n.substring(0,n.length()-suffix.length())).sorted().toList();
        }
    }

    /**
     * Ονόματα σχεδίων χωρίς επέκταση.
     * @return ονόματα σχεδίων χωρίς επέκταση
     * @throws IOException αν αποτύχει η πρόσβαση ή ο έλεγχος του αρχείου
     */
    public List<String> plans() throws IOException { return list(".plan.json"); }
    /**
     * Ονόματα κατατάξεων χωρίς επέκταση.
     * @return ονόματα κατατάξεων χωρίς επέκταση
     * @throws IOException αν αποτύχει η πρόσβαση ή ο έλεγχος του αρχείου
     */
    public List<String> rankings() throws IOException { return list(".results.json"); }

    private Path file(String key, String suffix) throws IOException {
        Path p = root.resolve(name(key)+suffix);
        if (Files.isSymbolicLink(p)) throw new IOException("Μη επιτρεπτός σύνδεσμος " + p);
        return p;
    }

    private static JsonObjectBuilder header(Scenario s, String kind) {
        return Json.createObjectBuilder().add("schemaVersion",1).add("kind",kind).add("scenarioId",s.id());
    }

    private static ScenarioLoader.Element read(Path p, Scenario s, String kind) throws IOException {
        String content = Files.readString(p);
        var keys = new ArrayDeque<Set<String>>();
        try (var parser = Json.createParser(new java.io.StringReader(content))) {
            while (parser.hasNext()) {
                switch (parser.next()) {
                    case START_OBJECT -> keys.push(new HashSet<>());
                    case END_OBJECT -> keys.pop();
                    case KEY_NAME -> {
                        if (!keys.element().add(parser.getString()))
                            throw new IOException(p + " — duplicate key " + parser.getString());
                    }
                    default -> { }
                }
            }
        } catch (JsonException ex) { throw new IOException(p + " — invalid JSON", ex); }
        ScenarioLoader.Element obj;
        try (var reader = Json.createReader(new java.io.StringReader(content))) {
            obj = new ScenarioLoader.Element(p, "$", reader.readObject());
        } catch (JsonException ex) { throw new IOException(p + " — expected JSON object", ex); }
        if (obj.field("schemaVersion").integer()!=1) throw obj.error("version: άγνωστη έκδοση");
        if (!obj.field("kind").string().equals(kind)) throw obj.error("kind: αναμένεται "+kind);
        if (!obj.field("scenarioId").string().equals(s.id())) throw obj.error("scenario: το αρχείο αφορά άλλο σενάριο");
        return obj;
    }

    private static void validate(Scenario s, Plan d, String where) throws IOException {
        try {
            new Simulator(s,d);
        } catch (IllegalArgumentException ex) {
            throw new IOException(where+" — "+ex.getMessage(),ex);
        }
    }

    private static JsonObject assignments(Plan d) {
        return Json.createObjectBuilder(new TreeMap<>(d.assignments())).build();
    }

    private static Plan design(Scenario s, ScenarioLoader.Element row) throws IOException {
        var a = row.field("assignments");
        Map<String,String> map = new HashMap<>();
        a.require(JsonValue.ValueType.OBJECT);
        for (String id : a.value().asJsonObject().keySet()) map.put(id,a.field(id).string());
        var d = new Plan(map);
        try {
            new Simulator(s,d);
        } catch (IllegalArgumentException ex) {
            throw row.error("assignments: "+ex.getMessage());
        }
        return d;
    }

    /**
     * Επιτρέπονται και μη αποδεκτά προσχέδια με έγκυρες αναθέσεις.
     * @param key βασικό όνομα αρχείου χωρίς επέκταση
     * @param s σενάριο αναφοράς
     * @param d σχέδιο προς αποθήκευση
     * @throws IOException αν αποτύχει η πρόσβαση ή ο έλεγχος του αρχείου
     */
    public void savePlan(String key, Scenario s, Plan d) throws IOException {
        Path p = file(key,".plan.json");
        validate(s,d,p.toString());
        write(p,json(header(s,"plan").add("name",key).add("assignments",assignments(d)).build()));
    }

    /**
     * Ελέγχει τη συμβατότητα του σχεδίου και το φορτώνει.
     * @param key βασικό όνομα αρχείου χωρίς επέκταση
     * @param s σενάριο αναφοράς
     * @return συμβατό σχέδιο
     * @throws IOException αν αποτύχει η πρόσβαση ή ο έλεγχος του αρχείου
     */
    public Plan loadPlan(String key, Scenario s) throws IOException {
        return design(s,read(file(key,".plan.json"),s,"plan"));
    }

    private static long count(ScenarioLoader.Element row) throws IOException {
        try { return row.field("evaluatedCount").decimal().longValueExact(); }
        catch (ArithmeticException ex) { throw row.error("invalid evaluation count"); }
    }

    private static JsonObject row(int rank, AnnualResult r) {
        var obj = Json.createObjectBuilder().add("rank",rank).add("assignments",assignments(r.plan()))
                .add("investmentEUR",r.investment()).add("budgetEUR",r.budget())
                .add("capitalEUR",r.annualCapitalCost()).add("operatingEUR",r.operatingCost())
                .add("annualCostEUR",r.annualCost()).add("emissionsKg",r.emissionsKg())
                .add("demandKWh",r.demand()).add("dieselKWh",r.diesel()).add("starts",r.starts())
                .add("curtailedKWh",r.curtailed()).add("unmetKWh",r.unmet()).add("blackoutHours",r.blackoutHours()).add("acceptable",r.acceptable());
        if (r.renewableShare().isPresent()) obj.add("renewableShare",r.renewableShare().getAsDouble());
        else obj.addNull("renewableShare");
        return obj.build();
    }

    private static void check(Scenario s, Ranking ranking, Path p) throws IOException {
        if (ranking.threads() < 1 || ranking.threads() > 32 || ranking.evaluatedCount() < ranking.rows().size())
            throw new IOException(p + " — invalid search counters");
        long previousCount = 0;
        double best = Double.POSITIVE_INFINITY;
        for (var point : ranking.bestCostHistory()) {
            if (point.evaluated() <= previousCount || point.evaluated() > ranking.evaluatedCount() || !Double.isFinite(point.cost()) || point.cost() < 0 || point.cost() >= best)
                throw new IOException(p + " — invalid cost history");
            previousCount = point.evaluated();
            best = point.cost();
        }
        if (ranking.rows().isEmpty() != ranking.bestCostHistory().isEmpty() || (!ranking.rows().isEmpty() && best != ranking.rows().getFirst().annualCost()))
            throw new IOException(p + " — inconsistent best cost");
        if (ranking.rows().size()>10) throw new IOException(p+" — έως δέκα σχέδια");
        Set<Map<String,String>> seen = new HashSet<>();
        double previous = Double.NEGATIVE_INFINITY;
        for (var r : ranking.rows()) {
            validate(s,r.plan(),p.toString());
            if (!r.acceptable() || r.annualCost()<previous || !seen.add(r.plan().assignments()))
                throw new IOException(p+" — μη αποδεκτό, διπλό ή εκτός σειράς σχέδιο");
            previous = r.annualCost();
        }
    }

    /**
     * Ελέγχει την κατάταξη και την αποθηκεύει σε JSON.
     * @param key βασικό όνομα αρχείου χωρίς επέκταση
     * @param s σενάριο αναφοράς
     * @param ranking κατάταξη προς αποθήκευση
     * @throws IOException αν αποτύχει η πρόσβαση ή ο έλεγχος του αρχείου
     */
    public void saveRanking(String key, Scenario s, Ranking ranking) throws IOException {
        Path p = file(key,".results.json");
        check(s,ranking,p);
        var rows = Json.createArrayBuilder();
        int rank = 0;
        for (var r : ranking.rows()) {
            if (!r.equals(AnnualEvaluator.evaluate(s,r.plan()))) throw new IOException(p+" — παρωχημένη αξιολόγηση");
            rows.add(row(++rank,r));
        }
        var history = Json.createArrayBuilder();
        for (var point : ranking.bestCostHistory()) history.add(Json.createObjectBuilder()
                .add("evaluatedCount", point.evaluated()).add("annualCost", point.cost()));
        write(p,json(header(s,"results").add("threads", ranking.threads()).add("status", ranking.status().name())
                .add("evaluatedCount", ranking.evaluatedCount()).add("bestCostHistory", history).add("method",ranking.method().name()).add("plans",rows).build()));
    }

    /**
     * Επαναξιολογεί μόνο τις αποθηκευμένες γραμμές, χωρίς νέα αναζήτηση.
     * @param key βασικό όνομα αρχείου χωρίς επέκταση
     * @param s σενάριο αναφοράς
     * @return επαληθευμένη κατάταξη
     * @throws IOException αν αποτύχει η πρόσβαση ή ο έλεγχος του αρχείου
     */
    public Ranking loadRanking(String key, Scenario s) throws IOException {
        Path p = file(key,".results.json");
        var doc = read(p,s,"results");
        Method method;
        try {
            method = Method.valueOf(doc.field("method").string());
        } catch (IllegalArgumentException ex) {
            throw doc.error("method: άγνωστη μέθοδος αναζήτησης");
        }
        var entries = doc.field("plans").elements();
        if (entries.size()>10) throw doc.error("rows: έως δέκα σχέδια");
        List<AnnualResult> restored = new ArrayList<>();
        for (var entry : entries) {
            var r = AnnualEvaluator.evaluate(s,design(s,entry));
            var expected = row(restored.size()+1,r);
            for (String field : expected.keySet()) {
                JsonValue a = expected.get(field), b = entry.value().asJsonObject().get(field);
                if (a instanceof JsonNumber x && b instanceof JsonNumber y
                        && x.bigDecimalValue().compareTo(y.bigDecimalValue())==0) continue;
                if (!a.equals(b)) throw entry.error(field+": η τιμή διαφέρει από το τρέχον σενάριο ή τη σειρά κατάταξης");
            }
            restored.add(r);
        }
        Status status;
        try { status = Status.valueOf(doc.field("status").string()); }
        catch (IllegalArgumentException ex) { throw doc.error("unknown status"); }
        var history = new ArrayList<SearchJob.Point>();
        for (var point : doc.field("bestCostHistory").elements())
            history.add(new SearchJob.Point(count(point), point.field("annualCost").number()));
        var result = new Ranking(method, doc.field("threads").integer(), status, count(doc), history, restored);
        check(s,result,p);
        return result;
    }

    /**
     * CSV με δεκαδική τελεία, κλάσμα ΑΠΕ και μία στήλη για κάθε θέση.
     * @param key βασικό όνομα αρχείου χωρίς επέκταση
     * @param s σενάριο αναφοράς
     * @param ranking κατάταξη προς αποθήκευση
     * @return διαδρομή αρχείου CSV
     * @throws IOException αν αποτύχει η πρόσβαση ή ο έλεγχος του αρχείου
     */
    public Path exportCsv(String key, Scenario s, Ranking ranking) throws IOException {
        Path p = file(key,".csv");
        check(s,ranking,p);
        StringBuilder out = new StringBuilder("scenario,method,rank,investmentEUR,budgetEUR,capitalEUR,operatingEUR,annualCostEUR,emissionsKg,renewableShare,demandKWh,dieselKWh,starts,unmetKWh,blackoutHours,acceptable");
        for (var site : s.island().getSites()) out.append(',').append(quote("site_"+site.getId()));
        out.append("\r\n");
        int rank = 0;
        for (var r : ranking.rows()) {
            if (!r.equals(AnnualEvaluator.evaluate(s,r.plan()))) throw new IOException(p+" — παρωχημένη αξιολόγηση");
            out.append(quote(s.id())).append(',').append(ranking.method()).append(',').append(++rank)
                    .append(',').append(r.investment()).append(',').append(r.budget())
                    .append(',').append(r.annualCapitalCost()).append(',').append(r.operatingCost())
                    .append(',').append(r.annualCost()).append(',').append(r.emissionsKg()).append(',');
            if (r.renewableShare().isPresent()) out.append(r.renewableShare().getAsDouble());
            out.append(',').append(r.demand()).append(',').append(r.diesel()).append(',').append(r.starts())
                    .append(',').append(r.unmet()).append(',').append(r.blackoutHours()).append(',').append(r.acceptable());
            for (var site : s.island().getSites())
                out.append(',').append(quote(r.plan().assignments().getOrDefault(site.getId(),"")));
            out.append("\r\n");
        }
        write(p,out.toString());
        return p;
    }
}
