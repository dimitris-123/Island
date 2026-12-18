package medialab.island.io;

import medialab.island.model.*;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;

public class ScenarioLoaderCheck {
    public static void main(String[] args) throws IOException {
        Path scenarios = Path.of("medialab", "scenarios");
        Island alpha = ScenarioLoader.loadIsland(scenarios.resolve("a/island.json"));
        check(alpha.getName().equals("Νήσος Άλφα") && alpha.getBudget() == 900000
                && alpha.getWidth() == 20 && alpha.getHeight() == 15, "Alpha island fields");
        check(alpha.getTerrain(6, 8) == Terrain.SETTLEMENT && alpha.getTerrain(8, 6) == Terrain.LAND,
                "Map coordinates");
        DieselUnit diesel = alpha.getDiesel();
        check(diesel.getId().equals("d1") && diesel.getPosition().equals(new Position(11, 10))
                && diesel.getPmin() == 100 && diesel.getPmax() == 700 && diesel.getFuel() == 0.3
                && diesel.getCo2() == 0.75 && diesel.getStart() == 30, "Diesel fields");
        check(alpha.getSites().stream().map(Site::getId).toList().equals(
                List.of("s1", "s2", "s3", "s4", "s5", "s6")), "Site order");
        Site site = alpha.getSites().get(2);
        check(site.getPosition().equals(new Position(5, 6))
                && site.getAllowed().equals(List.of("PV", "BATTERY")), "Site fields");

        Island beta = ScenarioLoader.loadIsland(scenarios.resolve("b/island.json"));
        check(beta.getName().equals("Νήσος Βήτα") && beta.getLoads().size() == 3 && beta.getSites().size() == 8,
                "Beta island");
        LoadUnit hotel = beta.getLoads().get(1);
        check(hotel.getId().equals("h1") && hotel.getPosition().equals(new Position(12, 4))
                && hotel.getCategory().equals("hotel") && hotel.getScale() == 0.6, "Load fields");

        Catalog first = ScenarioLoader.loadCatalog(scenarios.resolve("a/catalog.json"));
        check(first.getItems().size() == 4 && first.findById("pv100").orElseThrow() instanceof PV pv
                && pv.getLife() == 25 && pv.getSize() == 100 && pv.getCapex() == 90000, "Alpha PV");
        Wind wind = (Wind) first.findById("w150").orElseThrow();
        check(wind.getCutin() == 3 && wind.getRated() == 12 && wind.getCutout() == 25, "Wind fields");
        Catalog second = ScenarioLoader.loadCatalog(scenarios.resolve("b/catalog.json"));
        Battery battery = (Battery) second.findById("b800").orElseThrow();
        check(second.getItems().size() == 5 && battery.getPmax() == 350 && battery.getEff() == 0.92
                && battery.getSocMin() == 0.1 && battery.getSocMax() == 0.95, "Beta battery");

        Path directory = Files.createTempDirectory(Path.of("target"), "loader-check-");
        Path file = directory.resolve("synthetic.json");
        try {
            expectError(file, true, "$:", "cannot read file");
            String prefix = """
                    {"items":[{"id":"test","type":"PV","size":1,"capex":2,
                    """;
            Files.writeString(file, prefix + "\"life\":2.5}]}");
            expectError(file, true, "$.items[0].life:", "integer");
            Files.writeString(file, prefix + "\"life\":2147483648}]}");
            expectError(file, true, "$.items[0].life:", "integer");
            Files.writeString(file, "{\"items\":[{\"id\":null}]}");
            expectError(file, true, "$.items[0].id:", "expected STRING");
            Files.writeString(file, "{\"items\":[{}]}");
            expectError(file, true, "$.items[0].id:", "missing required field");
            Files.writeString(file, "{\"items\":[}");
            expectError(file, true, "$:", "invalid JSON");
            Files.writeString(file, "{\"items\":[]} {}");
            expectError(file, true, "$:", "invalid JSON");
            Files.writeString(file, """
                    {"name":"synthetic","budget":12,"width":3,"height":1,"map":[".."]}
                    """);
            expectError(file, false, "$.map[0]:", "3 terrain symbols");
        } finally {
            Files.deleteIfExists(file);
            Files.delete(directory);
        }
        System.out.println("Scenario JSON loader check passed");
    }

    private static void expectError(Path file, boolean catalog, String element, String problem) {
        try {
            if (catalog) {
                ScenarioLoader.loadCatalog(file);
            } else {
                ScenarioLoader.loadIsland(file);
            }
        } catch (IOException ex) {
            String message = ex.getMessage();
            check(message.contains(file.toString()) && message.contains(element) && message.contains(problem),
                    "Unexpected diagnostic: " + message);
            return;
        }
        throw new AssertionError("Expected failure for " + element + " in " + file);
    }

    private static void check(boolean condition, String message) {
        if (!condition) {
            throw new AssertionError(message);
        }
    }
}
