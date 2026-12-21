package medialab.island.simulation;

import medialab.island.model.*;
import java.util.LinkedHashMap;
import java.util.Map;

public final class RenewableCalculator {
    private RenewableCalculator() {}

    public record Output(Map<String, Double> demandByLoad, Map<String, Double> productionBySite,
                         double demand, double solar, double wind) {}

    /** Hourly power in kW for a validated scenario and structurally valid plan. */
    public static Output calculate(Island island, Catalog catalog, Plan plan, HourlyInput hour) {
        var loads = new LinkedHashMap<String, Double>();
        var production = new LinkedHashMap<String, Double>();
        double demand = 0;
        double solar = 0;
        double wind = 0;
        for (LoadUnit load : island.getLoads()) {
            double value = load.getScale() * hour.loadProfiles().get(load.getCategory()) * 1000;
            loads.put(load.getId(), value);
            demand += value;
        }
        for (Site site : island.getSites()) {
            String assignment = plan.assignments().get(site.getId());
            if (assignment == null) continue;
            CatalogItem item = catalog.findById(assignment).orElseThrow();
            if (item instanceof PV) {
                double value = item.getSize() * hour.solar();
                production.put(site.getId(), value);
                solar += value;
            } else if (item instanceof Wind turbine) {
                Position p = site.getPosition();
                boolean mountain = island.getTerrain(p.x(), p.y()) == Terrain.MOUNTAIN;
                double value = windPower(turbine, hour.windMs(), mountain);
                production.put(site.getId(), value);
                wind += value;
            }
        }
        return new Output(Map.copyOf(loads), Map.copyOf(production), demand, solar, wind);
    }

    public static double windPower(Wind turbine, double speed, boolean mountain) {
        double v = mountain ? speed * 1.15 : speed;
        if (v < turbine.getCutin() || v >= turbine.getCutout()) return 0;
        if (v >= turbine.getRated()) return turbine.getSize();
        double lower = Math.pow(turbine.getCutin(), 3);
        return turbine.getSize() * (Math.pow(v, 3) - lower) / (Math.pow(turbine.getRated(), 3) - lower);
    }
}
