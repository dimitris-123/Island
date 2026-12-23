package medialab.island.simulation;

import java.util.*;
import medialab.island.io.PlanValidator;
import medialab.island.model.*;

/** Προσομοιώνει ένα σχέδιο για ένα ήδη επικυρωμένο σενάριο. */
public final class Simulator {
    /** Τιμή άνθρακα σε ευρώ ανά kg CO₂. */
    public static final double CARBON_PRICE = 0.08;
    private final Scenario scenario;
    private final Plan plan;
    private final DieselUnit generator;

    public Simulator(Scenario scenario, Plan plan) {
        this.scenario = scenario;
        this.plan = plan;
        generator = scenario.island().getDiesel();
        var validation = PlanValidator.check(scenario.island(), scenario.catalog(), plan);
        if (!validation.valid()) throw new IllegalArgumentException(validation.errors().toString());
    }

    public DayResult simulateDay(DayProfile day) {
        List<BatteryState> batteries = new ArrayList<>();
        for (Site site : scenario.island().getSites()) {
            String id = plan.assignments().get(site.getId());
            if (id != null && scenario.catalog().findById(id).orElseThrow() instanceof Battery battery) {
                batteries.add(new BatteryState(site.getId(), battery));
            }
        }
        boolean wasRunning = false;
        List<HourResult> results = new ArrayList<>(24);
        for (HourlyInput hour : day.hours()) {
            HourResult result = simulateHour(hour, batteries, wasRunning);
            results.add(result);
            wasRunning = result.diesel() > 0;
        }
        return new DayResult(day.filename(), day.weight(), results);
    }

    private HourResult simulateHour(HourlyInput h, List<BatteryState> batteries, boolean wasRunning) {
        var output = RenewableCalculator.calculate(scenario.island(), scenario.catalog(), plan, h);
        double demand = output.demand();
        double solar = output.solar();
        double wind = output.wind();
        double net = demand - (solar + wind);
        double scale = Math.max(demand, solar + wind);
        if (!Double.isFinite(scale)) throw new ArithmeticException("Υπερχείλιση στην ώρα " + h.hour());
        if (Math.abs(net) <= 8 * Math.ulp(scale)) net = 0;
        var d = EnergyController.dispatch(h.hour(), net, generator, batteries);
        boolean started = d.diesel() > 0 && !wasRunning;
        double kg = generator.getCo2() * d.diesel();
        HourResult result = new HourResult(h.hour(), demand, solar, wind, d.available(),
                d.diesel(), started, d.charge(), d.discharge(), d.unmet(), d.curtailed(),
                kg, generator.getFuel() * d.diesel(), started ? generator.getStart() : 0,
                CARBON_PRICE * kg, d.flows(), output.demandByLoad(), output.productionBySite());
        double magnitude = Math.max(scale, d.diesel() + d.discharge());
        if (!Double.isFinite(result.balanceError()) || !Double.isFinite(result.operatingCost())
                || Math.abs(result.balanceError()) > 1e-10 * magnitude) {
            throw new ArithmeticException("Σφάλμα αριθμητικών υπολογισμών στην ώρα " + h.hour());
        }
        return result;
    }
}
