package medialab.island.simulation;

import java.util.List;
import java.util.Map;

/**
 * Αμετάβλητο στιγμιότυπο μίας ώρας. Ενέργειες σε kWh, εκπομπές σε kg, κόστη σε €.
 * @param hour ώρα 0 έως 23
 * @param demand ζήτηση σε kWh
 * @param solar ενέργεια φωτοβολταϊκών σε kWh
 * @param wind αιολική ενέργεια σε kWh
 * @param available διαθέσιμη εκφόρτιση σε kWh
 * @param diesel παραγωγή ντιζελοστασίου σε kWh
 * @param started αν ξεκίνησε η γεννήτρια
 * @param charge ενέργεια φόρτισης από το δίκτυο σε kWh
 * @param discharge ενέργεια εκφόρτισης προς το δίκτυο σε kWh
 * @param unmet ακάλυπτη ενέργεια σε kWh
 * @param curtailed περικοπή ενέργειας σε kWh
 * @param emissionsKg εκπομπές σε kg CO₂
 * @param fuelCost κόστος καυσίμου σε ευρώ
 * @param startCost κόστος εκκινήσεων σε ευρώ
 * @param carbonCost κόστος εκπομπών σε ευρώ
 * @param batteries ροές ανά μπαταρία στη σειρά των θέσεων
 * @param loadById ζήτηση ανά φορτίο σε kWh
 * @param productionBySite παραγωγή ΑΠΕ ανά θέση σε kWh
 */
public record HourResult(int hour, double demand, double solar, double wind, double available,
                         double diesel, boolean started, double charge, double discharge,
                         double unmet, double curtailed, double emissionsKg, double fuelCost,
                         double startCost, double carbonCost, List<BatteryFlow> batteries,
                         Map<String, Double> loadById, Map<String, Double> productionBySite) {
    /** Αντιγράφει τις συλλογές ώστε να διατηρηθεί το στιγμιότυπο. */
    public HourResult {
        batteries = List.copyOf(batteries);
        loadById = Map.copyOf(loadById);
        productionBySite = Map.copyOf(productionBySite);
    }

    /**
     * Ζήτηση μείον παραγωγή απε σε kwh.
     * @return ζήτηση μείον παραγωγή ΑΠΕ σε kWh
     */
    public double net() {
        return demand - (solar + wind);
    }

    /**
     * Λειτουργικό κόστος σε ευρώ.
     * @return λειτουργικό κόστος σε ευρώ
     */
    public double operatingCost() {
        return fuelCost + startCost + carbonCost;
    }

    /**
     * Υπόλοιπο ενεργειακού ισοζυγίου σε kwh.
     * @return υπόλοιπο ενεργειακού ισοζυγίου σε kWh
     */
    public double balanceError() {
        return (solar + wind + diesel + discharge + unmet) - (demand + charge + curtailed);
    }
}
