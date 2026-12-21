package medialab.island.io;

import jakarta.json.Json;
import jakarta.json.JsonException;
import jakarta.json.JsonNumber;
import jakarta.json.JsonString;
import jakarta.json.JsonValue;
import jakarta.json.stream.JsonParser;
import medialab.island.model.*;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

public final class ScenarioLoader {
    private ScenarioLoader() {
    }

    /** Loads a complete scenario. No Scenario is returned if any of its input is invalid. */
    public static Scenario load(Path directory) throws IOException {
        Path folder = directory.toAbsolutePath().normalize();
        Island island = loadIsland(folder.resolve("island.json"));
        Catalog catalog = loadCatalog(folder.resolve("catalog.json"));
        List<DayProfile> days = loadDays(folder.resolve("days"), island);
        return new Scenario(folder.getFileName().toString(), island, catalog, days);
    }

    private static void rejectErrors(Path file, String source, List<String> errors) throws IOException {
        if (!errors.isEmpty()) {
            throw new IOException(String.join(System.lineSeparator(), errors.stream()
                    .map(error -> file + error.substring(source.length())).toList()));
        }
    }

    public static Island loadIsland(Path file) throws IOException {
        Element root = read(file);
        String name = root.field("name").string();
        double budget = root.field("budget").number();
        Terrain[][] map = readMap(root);
        DieselUnit diesel = null;
        List<LoadUnit> loads = new ArrayList<>();
        Element units = root.field("units");
        for (Element unit : units.elements()) {
            String id = unit.field("id").string();
            Position position = position(unit);
            Element type = unit.field("type");
            switch (type.string()) {
                case "DIESEL" -> {
                    if (diesel != null) {
                        throw type.error("expected only one DIESEL unit");
                    }
                    Element pmin = unit.field("pmin");
                    Element pmax = unit.field("pmax");
                    double min = pmin.number(), max = pmax.number();
                    if (pmin.decimal().compareTo(pmax.decimal()) > 0) {
                        throw pmin.error("pmin must be <= pmax for " + id);
                    }
                    diesel = new DieselUnit(id, position, min, max,
                            unit.field("fuel").number(), unit.field("co2").number(), unit.field("start").number());
                }
                case "LOAD" -> loads.add(new LoadUnit(id, position, unit.field("category").string(),
                        unit.field("scale").number()));
                default -> throw type.error("expected DIESEL or LOAD");
            }
        }
        if (diesel == null) {
            throw units.error("missing DIESEL unit");
        }

        List<Site> sites = new ArrayList<>();
        for (Element site : root.field("sites").elements()) {
            List<String> allowed = new ArrayList<>();
            for (Element entry : site.field("allowed").elements()) {
                allowed.add(entry.string());
            }
            sites.add(new Site(site.field("id").string(), position(site), allowed));
        }
        Island island = new Island(name, budget, map, diesel, loads, sites);
        rejectErrors(file, "island.json", ScenarioValidator.checkIsland(island));
        return island;
    }

    private static Position position(Element object) throws IOException {
        return new Position(object.field("x").integer(), object.field("y").integer());
    }

    private static Terrain[][] readMap(Element root) throws IOException {
        int width = root.field("width").integer();
        int height = root.field("height").integer();
        Element map = root.field("map");
        List<Element> rows = map.elements();
        if (height <= 0 || width <= 0 || rows.size() != height) {
            throw map.error("expected positive dimensions and exactly " + height + " rows");
        }
        Terrain[][] terrain = new Terrain[height][];
        for (int y = 0; y < height; y++) {
            Element row = rows.get(y);
            String symbols = row.string();
            if (symbols.length() != width) {
                throw row.error("expected " + width + " terrain symbols");
            }
            terrain[y] = new Terrain[width];
            for (int x = 0; x < width; x++) {
                try {
                    terrain[y][x] = Terrain.fromSymbol(symbols.charAt(x));
                } catch (IllegalArgumentException ex) {
                    throw row.error("column " + x + ": " + ex.getMessage());
                }
            }
        }
        return terrain;
    }

    public static Catalog loadCatalog(Path file) throws IOException {
        List<CatalogItem> items = new ArrayList<>();
        Set<String> ids = new HashSet<>();
        for (Element item : read(file).field("items").elements()) {
            Element idField = item.field("id");
            String id = idField.string();
            if (!ids.add(id)) {
                throw idField.error("duplicate catalog ID " + id);
            }
            double size = item.field("size").number();
            double capex = item.field("capex").number();
            int life = item.field("life").integer();
            Element type = item.field("type");
            items.add(switch (type.string()) {
                case "PV" -> new PV(id, size, capex, life);
                case "WIND" -> new Wind(id, size, capex, life, item.field("cutin").number(),
                        item.field("rated").number(), item.field("cutout").number());
                case "BATTERY" -> new Battery(id, size, capex, life, item.field("pmax").number(),
                        item.field("eff").fraction(), item.field("soc_min").fraction(), item.field("soc_max").fraction());
                default -> throw type.error("expected PV, WIND or BATTERY");
            });
        }
        Catalog catalog = new Catalog(items);
        rejectErrors(file, "catalog.json", ScenarioValidator.checkCatalog(catalog));
        return catalog;
    }

    /** Loads the representative days listed in the supplied days directory. */
    public static List<DayProfile> loadDays(Path daysDirectory, Island island) throws IOException {
        Element weights = read(daysDirectory.resolve("weights.json")).field("weights");
        weights.require(JsonValue.ValueType.OBJECT);
        var days = new java.util.LinkedHashMap<String, Integer>();
        long total = 0;
        for (String filename : weights.value.asJsonObject().keySet()) {
            Element entry = weights.field(filename);
            try {
                Path path = Path.of(filename);
                if (path.getRoot() != null || path.getNameCount() != 1 || !ScenarioValidator.validFilename(filename)) {
                    throw entry.error("expected a CSV filename inside days");
                }
            } catch (java.nio.file.InvalidPathException ex) {
                throw entry.error("invalid CSV filename");
            }
            int weight = entry.integer();
            if (weight <= 0) {
                throw entry.error("expected a positive weight");
            }
            days.put(filename, weight);
            total += weight;
        }
        if (total != 365) {
            throw weights.error("expected total weight 365, found " + total);
        }
        List<String> categories = island.getLoads().stream().map(LoadUnit::getCategory).distinct().toList();
        List<DayProfile> profiles = new ArrayList<>();
        for (var entry : days.entrySet()) {
            Path file = daysDirectory.resolve(entry.getKey());
            if (Files.exists(file) && !file.toRealPath().getParent().equals(daysDirectory.toRealPath())) {
                throw new IOException(file + " $: CSV must be inside days directory");
            }
            profiles.add(new DayProfile(entry.getKey(), entry.getValue(), DayCsvReader.read(file, categories)));
        }
        List<String> errors = ScenarioValidator.checkDays(profiles, island);
        rejectErrors(daysDirectory, "days", errors);
        return List.copyOf(profiles);
    }

    private static Element read(Path file) throws IOException {
        try (var reader = Files.newBufferedReader(file, StandardCharsets.UTF_8);
             var parser = Json.createParser(reader)) {
            if (!parser.hasNext() || parser.next() != JsonParser.Event.START_OBJECT) {
                throw new JsonException("expected a JSON object");
            }
            var object = parser.getObject();
            if (parser.hasNext()) {
                throw new JsonException("unexpected content after root object");
            }
            return new Element(file, "$", object);
        } catch (JsonException ex) {
            throw new IOException(file + " $: invalid JSON document: " + ex.getMessage(), ex);
        } catch (IOException ex) {
            throw new IOException(file + " $: cannot read file: " + ex.getMessage(), ex);
        }
    }

    /** Keeps the source location with each value as the schema is traversed. */
    private record Element(Path file, String path, JsonValue value) {
        IOException error(String problem) {
            return new IOException(file + " " + path + ": " + problem);
        }

        Element field(String key) throws IOException {
            require(JsonValue.ValueType.OBJECT);
            Element child = new Element(file, path + "." + key, value.asJsonObject().get(key));
            if (child.value == null) {
                throw child.error("missing required field");
            }
            return child;
        }

        List<Element> elements() throws IOException {
            require(JsonValue.ValueType.ARRAY);
            var array = value.asJsonArray();
            List<Element> result = new ArrayList<>(array.size());
            for (int i = 0; i < array.size(); i++) {
                result.add(new Element(file, path + "[" + i + "]", array.get(i)));
            }
            return result;
        }

        void require(JsonValue.ValueType expected) throws IOException {
            if (value.getValueType() != expected) {
                throw error("expected " + expected + ", found " + value.getValueType());
            }
        }

        String string() throws IOException {
            require(JsonValue.ValueType.STRING);
            return ((JsonString) value).getString();
        }

        int integer() throws IOException {
            require(JsonValue.ValueType.NUMBER);
            try {
                return ((JsonNumber) value).bigDecimalValue().intValueExact();
            } catch (ArithmeticException ex) {
                throw error("expected a 32-bit integer");
            }
        }

        java.math.BigDecimal decimal() throws IOException {
            require(JsonValue.ValueType.NUMBER);
            return ((JsonNumber) value).bigDecimalValue();
        }

        double number() throws IOException {
            var decimal = decimal();
            double result = decimal.doubleValue();
            // Every numeric power, cost, size, scale and fraction in the schema is non-negative.
            if (decimal.signum() < 0 || !Double.isFinite(result) || (result == 0 && decimal.signum() != 0)) {
                throw error("expected non-negative number within finite double range");
            }
            return result;
        }

        double fraction() throws IOException {
            if (decimal().compareTo(java.math.BigDecimal.ONE) > 0) {
                throw error("expected fraction <= 1");
            }
            return number();
        }
    }
}
