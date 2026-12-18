package medialab.island.model;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;

public class CatalogPlanCheck {
    public static void main(String[] args) {
        PV pv = new PV("test-panel", 3.5, 720, 18);
        Wind wind = new Wind("test-turbine", 8, 9700, 17, 2.5, 11, 21);
        Battery battery = new Battery("test-storage", 15, 3200, 9, 6, 0.88, 0.15, 0.93);
        Catalog catalog = new Catalog(List.of(pv, wind, battery));
        checkItem(pv, "test-panel", "PV", 3.5, 720, 18);
        checkItem(wind, "test-turbine", "WIND", 8, 9700, 17);
        checkItem(battery, "test-storage", "BATTERY", 15, 3200, 9);
        check(wind.getCutin() == 2.5 && wind.getRated() == 11 && wind.getCutout() == 21, "Wind speeds");
        check(battery.getPmax() == 6 && battery.getEff() == 0.88
                && battery.getSocMin() == 0.15 && battery.getSocMax() == 0.93, "Battery parameters");
        check(catalog.getItems().size() == 3 && catalog.findById("unknown").isEmpty(), "Catalog lookup");

        Site west = new Site("test-west", new Position(0, 0), List.of("BATTERY"));
        Site east = new Site("test-east", new Position(1, 0), List.of("BATTERY"));
        Site empty = new Site("test-spare", new Position(2, 0), List.of("PV"));
        Plan plan = new Plan(Map.of(west.getId(), battery.getId(), east.getId(), battery.getId()));
        for (Site site : List.of(west, east)) {
            String itemId = plan.assignments().get(site.getId());
            check(catalog.findById(itemId).orElseThrow() == battery, "Shared item at " + site.getId());
        }
        check(!plan.assignments().containsKey(empty.getId()), "Empty site");

        DieselUnit diesel = new DieselUnit("test-diesel", new Position(0, 1), 2, 12, 0.3, 0.6, 4);
        LoadUnit mill = new LoadUnit("test-mill", new Position(1, 1), "milling", 0.2);
        LoadUnit pier = new LoadUnit("test-pier", new Position(2, 1), "harbour", 0.4);
        Terrain[][] map = {{Terrain.LAND, Terrain.LAND, Terrain.LAND},
                {Terrain.LAND, Terrain.SETTLEMENT, Terrain.SETTLEMENT}};
        Island island = new Island("Synthetic island", 7000, map, diesel, List.of(mill, pier),
                List.of(west, east, empty));
        List<HourlyInput> hours = new ArrayList<>();
        for (int hour = 0; hour < 24; hour++) {
            hours.add(new HourlyInput(hour, hour / 24.0, 2 + hour,
                    Map.of("milling", hour / 48.0, "harbour", (24 - hour) / 24.0)));
        }
        DayProfile day = new DayProfile("synthetic.csv", 365, hours);
        Scenario scenario = new Scenario("synthetic", island, catalog, List.of(day));
        check(scenario.id().equals("synthetic") && scenario.island() == island
                && scenario.catalog() == catalog && scenario.days().equals(List.of(day)), "Scenario");
        check(day.filename().equals("synthetic.csv") && day.weight() == 365 && day.hours().size() == 24,
                "Representative day");
        for (int hour = 0; hour < 24; hour++) {
            HourlyInput input = day.hours().get(hour);
            check(input.hour() == hour && input.solar() == hour / 24.0 && input.windMs() == 2 + hour,
                    "Weather at hour " + hour);
            check(input.loadProfiles().get(mill.getCategory()) == hour / 48.0
                    && input.loadProfiles().get(pier.getCategory()) == (24 - hour) / 24.0,
                    "Load profiles at hour " + hour);
        }
        System.out.println("Catalog and plan model check passed");
    }

    private static void checkItem(CatalogItem item, String id, String type, double size, double capex, int life) {
        check(item.getId().equals(id) && item.getType().equals(type) && item.getSize() == size
                && item.getCapex() == capex && item.getLife() == life, "Catalog fields for " + id);
    }

    private static void check(boolean condition, String description) {
        if (!condition) {
            throw new AssertionError(description);
        }
    }
}
