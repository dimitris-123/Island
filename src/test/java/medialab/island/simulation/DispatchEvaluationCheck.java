package medialab.island.simulation;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import medialab.island.model.*;

public class DispatchEvaluationCheck {
    public static void main(String[] args) {
        var position = new Position(0, 0);
        var catalog = new Catalog(List.of(new PV("pv", 20, 200, 10),
                new Battery("bat", 10, 100, 5, 10, 1, 0, 1)));
        var island = new Island("Test", 300, new Terrain[][]{{Terrain.LAND}},
                new DieselUnit("gen", position, 10, 20, 2, 0.5, 3),
                List.of(new LoadUnit("load", position, "home", 0.001)),
                List.of(new Site("roof", position, List.of("PV")),
                        new Site("store", position, List.of("BATTERY"))));
        var plan = new Plan(Map.of("roof", "pv", "store", "bat"));
        var normal = day("normal", 364, 30);
        var peak = day("peak", 1, 40);
        var scenario = new Scenario("test", island, catalog, List.of(normal, peak));
        var simulator = new Simulator(scenario, plan);
        var result = simulator.simulateDay(normal);
        same(result.hours().get(0).discharge(), 3);
        var min = result.hours().get(1);
        same(min.diesel(), 10);
        same(min.charge(), 4);
        same(min.discharge(), 0);
        same(result.hours().get(2).curtailed(), 16);
        same(result.hours().get(3).diesel(), 20);
        same(result.hours().get(3).discharge(), 10);
        same(result.starts(), 2);
        for (var hour : result.hours()) same(hour.balanceError(), 0);
        var peakResult = simulator.simulateDay(peak);
        same(peakResult.unmet(), 10);
        same(peakResult.hours().get(0).batteries().getFirst().before(), 5);
        if (!result.equals(simulator.simulateDay(normal))) throw new AssertionError("Day reset");

        var annual = AnnualEvaluator.evaluate(scenario, plan);
        same(annual.annualCost(), 40 + 365 * (60 + 6 + 0.08 * 15));
        same(annual.blackoutHours(), 1);
        same(annual.unmet(), 10);
        same(annual.renewableShare().orElseThrow(), 1 - 365.0 * 30 / (364 * 39 + 49));
        if (annual.acceptable() || !annual.withinBudget()) throw new AssertionError("Peak blackout");
        var safe = new Scenario("safe", island, catalog, List.of(day("safe", 365, 30)));
        if (!AnnualEvaluator.evaluate(safe, plan).acceptable()) throw new AssertionError("Exact budget");
        System.out.println("Hourly dispatch, independent days and weighted annual evaluation passed");
    }

    private static DayProfile day(String name, int weight, double peak) {
        var hours = new ArrayList<HourlyInput>();
        for (int h = 0; h < 24; h++) {
            double load = switch (h) {
                case 0 -> 3;
                case 1 -> 6;
                case 3 -> peak;
                default -> 0;
            };
            hours.add(new HourlyInput(h, h == 2 ? 1 : 0, 0, Map.of("home", load)));
        }
        return new DayProfile(name, weight, hours);
    }

    private static void same(double actual, double expected) {
        if (!(Math.abs(actual - expected) < 1e-8)) throw new AssertionError(actual + " != " + expected);
    }
}
