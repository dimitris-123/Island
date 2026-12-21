package medialab.island.io;

import medialab.island.model.*;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

/** Semantic validation shared by the loader and the future island editor (guide §7). */
public final class ScenarioValidator {
    private static final Set<String> TECHNOLOGIES = Set.of("PV", "WIND", "BATTERY");

    private ScenarioValidator() {}

    /** Returns all semantic errors with a filename, element and description. */
    public static List<String> check(Scenario scenario) {
        List<String> errors = new ArrayList<>(checkIsland(scenario.island()));
        errors.addAll(checkCatalog(scenario.catalog()));
        errors.addAll(checkDays(scenario.days(), scenario.island()));
        return List.copyOf(errors);
    }

    /** Checks an in-memory island, including the shared ID and cell namespaces. */
    public static List<String> checkIsland(Island island) {
        List<String> errors = new ArrayList<>();
        if (island.getName() == null) errors.add("island.json $.name: missing name");
        if (!nonNegative(island.getBudget())) errors.add("island.json $.budget: expected finite value >= 0");
        // The Island constructor already enforces a positive rectangular map.
        for (int y = 0; y < island.getHeight(); y++) {
            for (int x = 0; x < island.getWidth(); x++) {
                if (island.getTerrain(x, y) == null) errors.add("island.json $.map[" + y + "][" + x + "]: missing terrain");
            }
        }
        Set<String> ids = new HashSet<>();
        Map<Position, String> cells = new HashMap<>();
        DieselUnit diesel = island.getDiesel();
        if (diesel == null) {
            errors.add("island.json $.units: expected exactly one DIESEL unit");
        } else {
            String at = "island.json $.units[" + diesel.getId() + "]";
            checkPlacement(island, diesel.getId(), diesel.getPosition(), false, at, ids, cells, errors);
            bound(errors, at + ".pmax", positive(diesel.getPmax()), "pmax > 0");
            bound(errors, at + ".pmin", nonNegative(diesel.getPmin()) && diesel.getPmin() <= diesel.getPmax(), "0 <= pmin <= pmax");
            bound(errors, at + ".fuel", nonNegative(diesel.getFuel()), "fuel >= 0");
            bound(errors, at + ".co2", nonNegative(diesel.getCo2()), "co2 >= 0");
            bound(errors, at + ".start", nonNegative(diesel.getStart()), "start >= 0");
        }
        for (LoadUnit load : island.getLoads()) {
            String at = "island.json $.units[" + load.getId() + "]";
            checkPlacement(island, load.getId(), load.getPosition(), true, at, ids, cells, errors);
            if (load.getCategory() == null || Set.of("hour", "solar", "wind_ms").contains(load.getCategory()))
                errors.add(at + ".category: expected a separate load profile column");
            bound(errors, at + ".scale", positive(load.getScale()), "scale > 0");
        }
        for (Site site : island.getSites()) {
            String at = "island.json $.sites[" + site.getId() + "]";
            checkPlacement(island, site.getId(), site.getPosition(), false, at, ids, cells, errors);
            if (site.getAllowed().isEmpty()) errors.add(at + ".allowed: must not be empty");
            for (String type : site.getAllowed()) {
                if (!TECHNOLOGIES.contains(type)) errors.add(at + ".allowed: unknown technology " + type);
            }
        }
        return List.copyOf(errors);
    }

    private static void checkPlacement(Island island, String id, Position position, boolean load,
                                       String at, Set<String> ids, Map<Position, String> cells, List<String> errors) {
        if (id == null) errors.add(at + ".id: missing ID");
        else if (!ids.add(id)) errors.add(at + ".id: duplicate unit/site ID " + id);
        if (position == null || position.x() < 0 || position.y() < 0
                || position.x() >= island.getWidth() || position.y() >= island.getHeight()) {
            errors.add(at + ".position: outside map " + position);
            return;
        }
        String previous = cells.putIfAbsent(position, at);
        if (previous != null) errors.add(at + ".position: occupied cell " + position + " by " + previous);
        Terrain terrain = island.getTerrain(position.x(), position.y());
        if (load ? terrain != Terrain.SETTLEMENT : terrain != Terrain.LAND && terrain != Terrain.MOUNTAIN) {
            errors.add(at + ".position: invalid terrain " + terrain + " at " + position
                    + (load ? "; LOAD requires H" : "; DIESEL/site requires . or ^"));
        }
    }

    /** Checks the typed catalog; the loader also rejects duplicate raw IDs and unknown types. */
    public static List<String> checkCatalog(Catalog catalog) {
        List<String> errors = new ArrayList<>();
        for (CatalogItem item : catalog.getItems()) {
            String at = "catalog.json $.items[" + item.getId() + "]";
            if (item.getId() == null) errors.add(at + ".id: missing ID");
            bound(errors, at + ".size", positive(item.getSize()), "size > 0");
            bound(errors, at + ".capex", nonNegative(item.getCapex()), "capex >= 0");
            bound(errors, at + ".life", item.getLife() > 0, "life > 0");
            if (item instanceof Wind wind) {
                bound(errors, at + ".cutin/rated/cutout", nonNegative(wind.getCutin())
                        && wind.getCutin() < wind.getRated() && wind.getRated() < wind.getCutout()
                        && Double.isFinite(wind.getCutout()), "0 <= cutin < rated < cutout");
            } else if (item instanceof Battery battery) {
                bound(errors, at + ".pmax", positive(battery.getPmax()), "pmax > 0");
                bound(errors, at + ".eff", positive(battery.getEff()) && battery.getEff() <= 1, "0 < eff <= 1");
                bound(errors, at + ".soc_min/soc_max", nonNegative(battery.getSocMin())
                        && battery.getSocMin() < battery.getSocMax() && battery.getSocMax() <= 1,
                        "0 <= soc_min < soc_max <= 1");
            } else if (!(item instanceof PV)) {
                errors.add(at + ".type: unknown technology " + item.getType());
            }
        }
        return List.copyOf(errors);
    }

    /** Checks all loaded days, including categories after an editor changes the island. */
    public static List<String> checkDays(List<DayProfile> days, Island island) {
        List<String> errors = new ArrayList<>();
        long total = 0;
        Set<String> names = new HashSet<>();
        List<String> categories = island.getLoads().stream().map(LoadUnit::getCategory)
                .filter(java.util.Objects::nonNull).distinct().toList();
        for (DayProfile day : days) {
            String at = "days/weights.json $.weights[" + day.filename() + "]";
            if (!validFilename(day.filename())) errors.add(at + ": expected a CSV filename inside days");
            if (!names.add(day.filename())) errors.add(at + ": duplicate day");
            if (day.weight() <= 0) errors.add(at + ": expected positive weight");
            total += day.weight();
            // DayProfile enforces exactly 24 ordered hours at construction.
            for (HourlyInput input : day.hours()) {
                String hour = "days/" + day.filename() + " line " + (input.hour() + 2);
                bound(errors, hour + ".solar", nonNegative(input.solar()) && input.solar() <= 1, "0 <= solar <= 1");
                bound(errors, hour + ".wind_ms", nonNegative(input.windMs()), "wind_ms >= 0");
                for (String category : categories) {
                    Double value = input.loadProfiles().get(category);
                    if (value == null) errors.add(hour + "." + category + ": missing load profile");
                    else bound(errors, hour + "." + category, nonNegative(value), "load profile >= 0");
                }
            }
        }
        if (total != 365) errors.add("days/weights.json $.weights: expected total weight 365, found " + total);
        return List.copyOf(errors);
    }

    static boolean validFilename(String name) {
        return name != null && name.endsWith(".csv") && name.length() > 4
                && !name.contains("/") && !name.contains("\\") && !name.contains(":") && name.indexOf(0) < 0;
    }

    private static boolean positive(double value) { return Double.isFinite(value) && value > 0; }
    private static boolean nonNegative(double value) { return Double.isFinite(value) && value >= 0; }
    private static void bound(List<String> errors, String at, boolean valid, String rule) {
        if (!valid) errors.add(at + ": expected finite value satisfying " + rule);
    }
}
