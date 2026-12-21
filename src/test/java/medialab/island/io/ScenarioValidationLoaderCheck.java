package medialab.island.io;

import medialab.island.model.Scenario;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Comparator;
import java.util.List;

/** Exercises all eleven guide §7 checks at the full scenario-loading boundary. */
public class ScenarioValidationLoaderCheck {
    private static int rejected;
    private static final String ISLAND = """
            {"name":"Fixture","width":4,"height":1,"budget":0,"map":[".H^~"],
             "units":[{"id":"d","type":"DIESEL","x":0,"y":0,"pmin":0,"pmax":10,"fuel":0,"co2":0,"start":0},
                      {"id":"l","type":"LOAD","x":1,"y":0,"category":"village","scale":1}],
             "sites":[{"id":"s","x":2,"y":0,"allowed":["PV","BATTERY","WIND"]}]}
            """;
    private static final String CATALOG = """
            {"items":[{"id":"pv","type":"PV","size":1,"capex":0,"life":1},
             {"id":"w","type":"WIND","size":1,"capex":0,"life":1,"cutin":0,"rated":2,"cutout":3},
             {"id":"b","type":"BATTERY","size":1,"capex":0,"life":1,"pmax":1,"eff":1,"soc_min":0,"soc_max":1}]}
            """;
    private static final String WEIGHTS = "{\"weights\":{\"day.csv\":365}}";
    private static final String CSV = csv();

    public static void main(String[] args) throws IOException {
        for (String id : List.of("a", "b")) {
            Scenario scenario = ScenarioLoader.load(Path.of("medialab", "scenarios", id));
            if (!ScenarioValidator.check(scenario).isEmpty()
                    || scenario.days().size() != (id.equals("a") ? 4 : 6)
                    || scenario.days().stream().mapToInt(day -> day.weight()).sum() != 365) {
                throw new AssertionError("Invalid supplied scenario " + id);
            }
        }
        Path root = Files.createTempDirectory("scenario-validation-");
        try {
            Files.createDirectories(root.resolve("days"));
            reset(root);
            Scenario active = ScenarioLoader.load(root);
            // 1. Missing/malformed mandatory files.
            for (String name : List.of("island.json", "catalog.json", "days/weights.json")) {
                change(root, name, null, "$");
                change(root, name, "{broken", "$");
            }
            // 2. Required fields / types.
            change(root, "island.json", ISLAND.replace("\"budget\":0,", ""), "budget");
            change(root, "catalog.json", CATALOG.replace("\"size\":1", "\"size\":\"1\""), "size");
            // 3. Map dimensions and characters.
            change(root, "island.json", ISLAND.replace("\"height\":1", "\"height\":2"), "map");
            change(root, "island.json", ISLAND.replace(".H^~", ".H^"), "map");
            change(root, "island.json", ISLAND.replace(".H^~", ".H?~"), "map");
            // 4–5. Coordinates, terrain, occupied cells and shared identifiers.
            change(root, "island.json", ISLAND.replace("\"x\":2", "\"x\":4"), "sites[s]");
            change(root, "island.json", ISLAND.replace("\"x\":2", "\"x\":-1"), "sites[s]");
            change(root, "island.json", ISLAND.replace("\"x\":2", "\"x\":3"), "invalid terrain");
            change(root, "island.json", ISLAND.replace("\"x\":2", "\"x\":0"), "occupied cell");
            change(root, "island.json", ISLAND.replace("\"id\":\"s\"", "\"id\":\"l\""), "duplicate unit/site ID");
            change(root, "island.json", ISLAND.replace(".H^~", "..^~"), "LOAD requires H");
            change(root, "island.json", ISLAND.replace(".H^~", "HH^~"), "DIESEL/site requires");
            // 6. Exactly one DIESEL.
            change(root, "island.json", ISLAND.replace("\"type\":\"DIESEL\"", "\"type\":\"LOAD\"")
                    .replace("\"pmin\":0", "\"category\":\"village\"").replace("\"pmax\":10", "\"scale\":1"), "DIESEL");
            change(root, "island.json", ISLAND.replace("\"type\":\"LOAD\"", "\"type\":\"DIESEL\""), "DIESEL");
            // 7. Allowed technology.
            change(root, "island.json", ISLAND.replace("[\"PV\",\"BATTERY\",\"WIND\"]", "[]"), "allowed");
            change(root, "island.json", ISLAND.replace("\"PV\"", "\"HYDRO\""), "allowed");
            // 8. Numeric bounds.
            change(root, "island.json", ISLAND.replace("\"budget\":0", "\"budget\":-1e-999"), "budget");
            change(root, "island.json", ISLAND.replace("\"pmin\":0", "\"pmin\":11"), "pmin");
            change(root, "island.json", ISLAND.replace("\"pmax\":10", "\"pmax\":0"), "pmax");
            change(root, "island.json", ISLAND.replace("\"scale\":1", "\"scale\":0"), "scale");
            change(root, "catalog.json", CATALOG.replace("\"size\":1", "\"size\":0"), "size");
            change(root, "catalog.json", CATALOG.replace("\"life\":1", "\"life\":0"), "life");
            change(root, "catalog.json", CATALOG.replace("\"rated\":2", "\"rated\":0"), "rated");
            change(root, "catalog.json", CATALOG.replace("\"eff\":1", "\"eff\":1.00000000000000001"), "eff");
            change(root, "catalog.json", CATALOG.replace("\"soc_min\":0", "\"soc_min\":1"), "soc_min");
            // 9. Duplicate catalog IDs and unknown types.
            change(root, "catalog.json", CATALOG.replace("\"id\":\"w\"", "\"id\":\"pv\""), "duplicate catalog ID");
            change(root, "catalog.json", CATALOG.replace("\"type\":\"PV\"", "\"type\":\"HYDRO\""), "type");
            // 10. CSV hours, header, values.
            change(root, "days/day.csv", CSV.substring(0, CSV.lastIndexOf("23,")), "rows");
            change(root, "days/day.csv", CSV.replace("0,0.5,4,0.3", "1,0.5,4,0.3"), "hour");
            change(root, "days/day.csv", CSV.replace("village", "other"), "header.village");
            change(root, "days/day.csv", CSV.replace(",0.3", ",NaN"), "village");
            change(root, "days/day.csv", CSV.replace(",0.5,", ",1.1,"), "solar");
            // 11. Weights and missing CSV.
            for (String bad : List.of("0", "-1", "364", "1.5", "\"365\"")) {
                change(root, "days/weights.json", WEIGHTS.replace("365", bad), "weights");
            }
            change(root, "days/day.csv", null, "$");
            change(root, "days/weights.json", WEIGHTS.replace("day.csv", "../day.csv"), "weights");
            // Failed loads never replace the previously returned valid immutable scenario.
            if (!ScenarioValidator.check(active).isEmpty()) throw new AssertionError("Previous scenario was modified");
            reset(root);
            if (!ScenarioValidator.check(ScenarioLoader.load(root)).isEmpty()) throw new AssertionError("Reload failed");
        } finally {
            try (var files = Files.walk(root)) {
                for (Path path : files.sorted(Comparator.reverseOrder()).toList()) Files.delete(path);
            }
        }
        System.out.println("Full scenario validation: " + rejected + " invalid scenarios rejected, a/b and valid fixture accepted");
    }

    private static void reset(Path root) throws IOException {
        Files.writeString(root.resolve("island.json"), ISLAND);
        Files.writeString(root.resolve("catalog.json"), CATALOG);
        Files.writeString(root.resolve("days/weights.json"), WEIGHTS);
        Files.writeString(root.resolve("days/day.csv"), CSV);
    }

    private static void change(Path root, String file, String contents, String fragment) throws IOException {
        reset(root);
        Path path = root.resolve(file);
        if (contents == null) Files.delete(path); else Files.writeString(path, contents);
        try {
            ScenarioLoader.load(root);
        } catch (IOException ex) {
            if (!ex.getMessage().contains(path.toString()) || !ex.getMessage().contains(fragment)) {
                throw new AssertionError("Unexpected message: " + ex.getMessage(), ex);
            }
            rejected++;
            return;
        }
        throw new AssertionError("Invalid scenario accepted: " + file + " (" + fragment + ")");
    }

    private static String csv() {
        StringBuilder text = new StringBuilder("hour,solar,wind_ms,village\n");
        for (int h = 0; h < 24; h++) text.append(h).append(",0.5,4,0.3\n");
        return text.toString();
    }
}
