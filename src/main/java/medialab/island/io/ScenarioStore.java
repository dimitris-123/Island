package medialab.island.io;

import java.io.IOException;
import java.nio.file.*;
import java.util.*;
import jakarta.json.*;
import medialab.island.model.*;
import static medialab.island.io.StorageFiles.*;

/** Εγγραφή του υποχρεωτικού σχήματος και επαλήθευση με τον κανονικό αναγνώστη. */
public final class ScenarioStore {
    private final Path root;


    /**
     * Ανοίγει ή δημιουργεί τον φάκελο σεναρίων.
     * @param medialab φάκελος δεδομένων medialab
     * @throws IOException αν αποτύχει η πρόσβαση ή ο έλεγχος του αρχείου
     */
    public ScenarioStore(Path medialab) throws IOException {
        root = Files.createDirectories(medialab.resolve("scenarios"));
    }

    /**
     * Ταξινομημένοι κωδικοί σεναρίων.
     * @return ταξινομημένοι κωδικοί σεναρίων
     * @throws IOException αν αποτύχει η πρόσβαση ή ο έλεγχος του αρχείου
     */
    public List<String> list() throws IOException {
        try (var entries = Files.list(root)) {
            var valid = new ArrayList<String>();
            for (Path dir : entries.filter(p -> Files.isDirectory(p, LinkOption.NOFOLLOW_LINKS)).sorted().toList()) {
                try { valid.add(load(dir.getFileName().toString()).id()); }
                catch (IOException invalid) { /* Incomplete or invalid scenario directory. */ }
            }
            return List.copyOf(valid);
        }
    }

    private Path folder(String id) throws IOException {
        Path p = root.resolve(name(id));
        if (Files.isSymbolicLink(p)) throw new IOException("Μη επιτρεπτός σύνδεσμος " + p);
        return p;
    }

    /**
     * Επικυρωμένο σενάριο.
     * @param id κωδικός φακέλου σεναρίου
     * @return επικυρωμένο σενάριο
     * @throws IOException αν αποτύχει η πρόσβαση ή ο έλεγχος του αρχείου
     */
    public Scenario load(String id) throws IOException { return ScenarioLoader.load(folder(id)); }

    /** Creates a complete scenario from a validated, saved template. */
    public Scenario createFromTemplate(String id, String templateId) throws IOException {
        var template = load(templateId);
        Path target = folder(id);
        if (Files.exists(target)) throw new FileAlreadyExistsException(target.toString());
        Path source = folder(templateId);
        Path draft = Files.createTempDirectory(root.getParent(), ".new-island-");
        try {
            Files.copy(source.resolve("island.json"), draft.resolve("island.json"));
            Files.copy(source.resolve("catalog.json"), draft.resolve("catalog.json"));
            Path days = Files.createDirectory(draft.resolve("days"));
            Files.copy(source.resolve("days/weights.json"), days.resolve("weights.json"));
            for (var day : template.days())
                Files.copy(source.resolve("days").resolve(day.filename()), days.resolve(day.filename()));
            Scenario checked = ScenarioLoader.load(draft);
            Files.move(draft, target);
            return new Scenario(id, checked.island(), checked.catalog(), checked.days());
        } finally {
            if (Files.exists(draft)) try (var paths = Files.walk(draft)) {
                for (Path path : paths.sorted(Comparator.reverseOrder()).toList()) Files.delete(path);
            }
        }
    }

    /**
     * Ελέγχει τις αλλαγές του editor με τον υπάρχοντα κατάλογο και τις ημέρες.
     * @param id κωδικός φακέλου σεναρίου
     * @param edited νησί μετά τις αλλαγές
     * @return σενάριο με τις αποθηκευμένες αλλαγές
     * @throws IOException αν αποτύχει η πρόσβαση ή ο έλεγχος του αρχείου
     */
    public Scenario saveIsland(String id, Island edited) throws IOException {
        var errors = ScenarioValidator.checkIsland(edited);
        if (!errors.isEmpty()) throw new IOException(String.join("\n",errors));
        Path dir = folder(id);
        Path tmp = Files.createTempFile(dir,".island-",".tmp");
        try {
            Files.writeString(tmp,json(island(edited)));
            Island island = ScenarioLoader.loadIsland(tmp);
            Scenario checked = new Scenario(id, island, ScenarioLoader.loadCatalog(dir.resolve("catalog.json")),
                    ScenarioLoader.loadDays(dir.resolve("days"), island));
            replace(tmp,dir.resolve("island.json"));
            return checked;
        } finally {
            Files.deleteIfExists(tmp);
        }
    }

    private static JsonObject island(Island i) {
        var units = Json.createArrayBuilder();
        var d = i.getDiesel();
        units.add(unit(d.getId(), d.getType(), d.getPosition()).add("pmin", d.getPmin()).add("pmax", d.getPmax())
                .add("fuel", d.getFuel()).add("co2", d.getCo2()).add("start", d.getStart()));
        for (var load : i.getLoads()) units.add(unit(load.getId(), load.getType(), load.getPosition())
                .add("category", load.getCategory()).add("scale", load.getScale()));
        var sites = Json.createArrayBuilder();
        for (Site site : i.getSites()) {
            var allowed = Json.createArrayBuilder();
            site.getAllowed().forEach(allowed::add);
            sites.add(Json.createObjectBuilder().add("id",site.getId()).add("x",site.getPosition().x())
                    .add("y",site.getPosition().y()).add("allowed",allowed));
        }
        var map = Json.createArrayBuilder();
        for (int y = 0; y < i.getHeight(); y++) {
            var row = new StringBuilder();
            for (int x = 0; x < i.getWidth(); x++) row.append(i.getTerrain(x, y).getSymbol());
            map.add(row.toString());
        }
        return Json.createObjectBuilder().add("name",i.getName()).add("width",i.getWidth())
                .add("height",i.getHeight()).add("budget",i.getBudget())
                .add("map",map).add("units",units).add("sites",sites).build();
    }

    private static JsonObjectBuilder unit(String id, String type, Position p) {
        return Json.createObjectBuilder().add("id", id).add("type", type).add("x", p.x()).add("y", p.y());
    }
}
