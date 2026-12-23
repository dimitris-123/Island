package medialab.island.simulation;

import java.util.ArrayList;
import java.util.List;
import medialab.island.model.DieselUnit;

/** Ελεγκτής της έκδοσης 2. Κάθε κλήση προχωρά τις μπαταρίες μία ώρα. */
final class EnergyController {
    private EnergyController() {}

    record Dispatch(double available, double diesel, double charge, double discharge,
                    double unmet, double curtailed, List<BatteryFlow> flows) {}

    static Dispatch dispatch(int hour, double net, DieselUnit generator, List<BatteryState> batteries) {
        double available = 0;
        for (BatteryState battery : batteries) {
            available += battery.available();
        }
        // Αποφυγή ψευδούς εκκίνησης λόγω αριθμητικού θορύβου στο όριο Dmax.
        double tolerance = 8 * Math.ulp(Math.max(Math.abs(net), available));
        double diesel = 0;
        if (net - available > tolerance) {
            diesel = Math.min(generator.getPmax(), Math.max(net - available, generator.getPmin()));
        }

        // Πρώτα αποφασίζουμε την ισχύ diesel, μετά εφαρμόζουμε μία μόνο ροή ανά μπαταρία.
        double remaining = net - diesel;
        List<BatteryFlow> flows = new ArrayList<>();
        double charge = 0;
        double discharge = 0;
        for (BatteryState battery : batteries) {
            BatteryFlow flow = battery.apply(hour, remaining);
            flows.add(flow);
            charge += flow.charge();
            discharge += flow.discharge();
            remaining += flow.charge() - flow.discharge();
        }
        if (Math.abs(remaining) <= 8 * Math.ulp(Math.max(Math.abs(net), diesel))) remaining = 0;
        return new Dispatch(available, diesel, charge, discharge, Math.max(0, remaining),
                Math.max(0, -remaining), List.copyOf(flows));
    }
}
