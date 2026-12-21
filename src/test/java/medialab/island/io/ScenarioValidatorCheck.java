package medialab.island.io;

import medialab.island.model.*;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;

/** Checks the shared validator directly, without JSON-P or JavaFX. */
public class ScenarioValidatorCheck {
    private static int cases;
    private static final Terrain[][] MAP = {{Terrain.LAND, Terrain.SETTLEMENT, Terrain.MOUNTAIN, Terrain.SEA}};
    private static final DieselUnit DIESEL = new DieselUnit("d", new Position(0, 0), 0, 10, 0, 0, 0);
    private static final LoadUnit LOAD = new LoadUnit("l", new Position(1, 0), "village", 1);
    private static final Site SITE = new Site("s", new Position(2, 0), List.of("PV", "WIND", "BATTERY"));
    private static final Catalog CATALOG = new Catalog(List.of(new PV("pv", 1, 0, 1),
            new Wind("wind", 1, 0, 1, 0, 2, 3), new Battery("battery", 1, 0, 1, 1, 1, 0, 1)));

    public static void main(String[] args) {
        Island valid = island(0, DIESEL, LOAD, SITE);
        List<DayProfile> days = List.of(day(365, Map.of("village", 1.0), 1, 0));
        check(ScenarioValidator.check(new Scenario("test", valid, CATALOG, days)).isEmpty(), "valid scenario");
        fail(ScenarioValidator.checkIsland(island(-1, DIESEL, LOAD, SITE)), "budget");
        fail(ScenarioValidator.checkIsland(island(0, null, LOAD, SITE)), "DIESEL");
        fail(ScenarioValidator.checkIsland(island(0, DIESEL, LOAD, new Site("s", new Position(-1, 0), List.of("PV")))), "outside map");
        fail(ScenarioValidator.checkIsland(island(0, DIESEL, LOAD, new Site("s", new Position(4, 0), List.of("PV")))), "outside map");
        fail(ScenarioValidator.checkIsland(island(0, DIESEL, LOAD, new Site("s", new Position(3, 0), List.of("PV")))), "invalid terrain");
        fail(ScenarioValidator.checkIsland(island(0, DIESEL, LOAD, new Site("s", new Position(1, 0), List.of("PV")))), "occupied cell");
        fail(ScenarioValidator.checkIsland(island(0, DIESEL, LOAD, new Site("l", SITE.getPosition(), List.of("PV")))), "duplicate unit/site ID");
        fail(ScenarioValidator.checkIsland(island(0, DIESEL, LOAD, new Site("s", SITE.getPosition(), List.of()))), "allowed");
        fail(ScenarioValidator.checkIsland(island(0, DIESEL, LOAD, new Site("s", SITE.getPosition(), List.of("INVALID")))), "allowed");
        fail(ScenarioValidator.checkIsland(island(0, DIESEL, new LoadUnit("l", SITE.getPosition(), "village", 1), SITE)), "LOAD requires H");
        fail(ScenarioValidator.checkIsland(island(0, new DieselUnit("d", new Position(1, 0), 0, 10, 0, 0, 0), LOAD, SITE)), "DIESEL/site requires");
        fail(ScenarioValidator.checkIsland(island(0, new DieselUnit("d", DIESEL.getPosition(), 11, 10, 0, 0, 0), LOAD, SITE)), "pmin");
        fail(ScenarioValidator.checkIsland(island(0, new DieselUnit("d", DIESEL.getPosition(), 0, 0, -1, -1, -1), LOAD, SITE)), "pmax", "fuel", "co2", "start");
        fail(ScenarioValidator.checkIsland(island(0, DIESEL, new LoadUnit("l", LOAD.getPosition(), "village", 0), SITE)), "scale");
        fail(ScenarioValidator.checkCatalog(new Catalog(List.of(new PV("pv", 0, -1, 0)))), "size", "capex", "life");
        fail(ScenarioValidator.checkCatalog(new Catalog(List.of(new Wind("wind", 1, 0, 1, 2, 2, 3)))), "cutin/rated/cutout");
        fail(ScenarioValidator.checkCatalog(new Catalog(List.of(new Battery("b", 1, 0, 1, 0, 1.1, 0.6, 0.6)))), "pmax", "eff", "soc_min/soc_max");
        fail(ScenarioValidator.checkDays(List.of(day(365, Map.of(), 0, 0)), valid), "missing load profile");
        fail(ScenarioValidator.checkDays(List.of(day(365, Map.of("village", -1.0), 1.1, -1)), valid), "village", "solar", "wind_ms");
        fail(ScenarioValidator.checkDays(List.of(day(364, Map.of("village", 0.0), 0, 0)), valid), "365");
        fail(ScenarioValidator.checkDays(List.of(day(0, Map.of("village", 0.0), 0, 0)), valid), "positive weight");
        System.out.println("Shared scenario validator: " + cases + " cases passed");
    }

    private static Island island(double budget, DieselUnit diesel, LoadUnit load, Site site) {
        return new Island("test", budget, MAP, diesel, List.of(load), List.of(site));
    }

    private static DayProfile day(int weight, Map<String, Double> profiles, double solar, double wind) {
        List<HourlyInput> hours = new ArrayList<>();
        for (int h = 0; h < 24; h++) hours.add(new HourlyInput(h, solar, wind, profiles));
        return new DayProfile("day.csv", weight, hours);
    }

    private static void fail(List<String> errors, String... fragments) {
        for (String fragment : fragments) {
            if (errors.stream().noneMatch(error -> error.contains(fragment))) {
                throw new AssertionError("Expected " + fragment + "; found " + errors);
            }
        }
        cases++;
    }

    private static void check(boolean valid, String label) {
        if (!valid) throw new AssertionError(label);
        cases++;
    }
}
