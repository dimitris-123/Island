package medialab.island.simulation;

import medialab.island.io.PlanValidator;
import medialab.island.model.*;
import java.util.List;
import java.util.Map;

public class PlanAndEnergyCheck {
    public static void main(String[] args) {
        PV pv = new PV("panel", 30, 0.1, 10);
        Wind wind = new Wind("turbine", 100, 0.2, 20, 2, 10, 20);
        Catalog catalog = new Catalog(List.of(pv, wind));
        Site field = new Site("field", new Position(0, 0), List.of("PV"));
        Site ridge = new Site("ridge", new Position(1, 0), List.of("WIND", "PV"));
        Site spare = new Site("spare", new Position(2, 0), List.of("PV"));
        LoadUnit mill = new LoadUnit("mill", new Position(0, 1), "industry", 0.4);
        LoadUnit port = new LoadUnit("port", new Position(1, 1), "transport", 0.2);
        Island island = new Island("Test", 0.3, new Terrain[][]{
                {Terrain.LAND, Terrain.MOUNTAIN, Terrain.LAND},
                {Terrain.SETTLEMENT, Terrain.SETTLEMENT, Terrain.LAND}},
                new DieselUnit("gen", new Position(2, 1), 0, 100, 0.1, 0.5, 1),
                List.of(mill, port), List.of(field, ridge, spare));
        Plan plan = new Plan(Map.of("field", "panel", "ridge", "turbine"));
        var empty = PlanValidator.check(island, catalog, new Plan(Map.of()));
        check(empty.valid() && empty.withinBudget() && empty.capex().signum() == 0, "Empty plan");
        var equal = PlanValidator.check(island, catalog, plan);
        check(equal.valid() && equal.withinBudget(), "Exact decimal budget");
        near(equal.capex().doubleValue(), 0.3);
        near(equal.annualCapital(), 0.02);
        var over = PlanValidator.check(island, catalog,
                new Plan(Map.of("field", "panel", "ridge", "turbine", "spare", "panel")));
        check(over.valid() && !over.withinBudget(), "Over budget with repeated item");
        near(over.capex().doubleValue(), 0.4);
        for (var assignment : List.of(Map.of("unknown", "panel"), Map.of("field", "unknown"),
                Map.of("field", "turbine"))) {
            check(!PlanValidator.check(island, catalog, new Plan(assignment)).valid(), "Invalid " + assignment);
        }
        System.out.println("Plan validation and CAPEX passed");

        Map<String, Double> profiles = Map.of("industry", 0.5, "transport", 0.3);
        var output = RenewableCalculator.calculate(island, catalog, plan, new HourlyInput(1, 0.5, 5, profiles));
        near(output.demandByLoad().get("mill"), 200);
        near(output.demandByLoad().get("port"), 60);
        near(output.demand(), 260);
        near(output.productionBySite().get("field"), 15);
        near(output.solar(), 15);
        double mountainPower = 100 * (Math.pow(5.75, 3) - 8) / 992;
        near(output.productionBySite().get("ridge"), mountainPower);
        near(output.wind(), mountainPower);
        near(RenewableCalculator.calculate(island, catalog, plan, new HourlyInput(0, 0, 1, profiles)).solar(), 0);
        near(RenewableCalculator.windPower(wind, 1, false), 0);
        near(RenewableCalculator.windPower(wind, 2, false), 0);
        near(RenewableCalculator.windPower(wind, 5, false), 100.0 * 117 / 992);
        near(RenewableCalculator.windPower(wind, 10, false), 100);
        near(RenewableCalculator.windPower(wind, 19.9, false), 100);
        near(RenewableCalculator.windPower(wind, 20, false), 0);
        System.out.println("Renewables and demand passed");

        Battery spec = new Battery("store", 100, 1000, 10, 20, 0.8, 0.2, 0.8);
        BatteryState battery = new BatteryState(spec);
        BatteryState separate = new BatteryState(spec);
        near(battery.stored(), 50);
        near(battery.charge(0, 12), 12);
        near(battery.charge(0, 20), 8);
        near(battery.discharge(0, 10), 0);
        near(battery.stored(), 66);
        near(battery.charge(1, 30), 17.5);
        near(battery.charge(2, 5), 0);
        near(battery.discharge(2, 50), 20);
        near(battery.charge(2, 20), 0);
        near(battery.discharge(3, 30), 20);
        near(battery.discharge(4, 30), 20);
        near(battery.discharge(5, 10), 0);
        near(battery.stored(), 20);
        near(separate.stored(), 50);
        near(new BatteryState(new Battery("high", 100, 1, 1, 1, 1, 0.6, 1)).stored(), 60);
        near(new BatteryState(new Battery("low", 100, 1, 1, 1, 1, 0, 0.4)).stored(), 40);
        System.out.println("Battery operation passed");
    }

    private static void near(double actual, double expected) {
        check(Math.abs(actual - expected) <= 1e-9, "Expected " + expected + ", got " + actual);
    }

    private static void check(boolean ok, String message) {
        if (!ok) throw new AssertionError(message);
    }
}
