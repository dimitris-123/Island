package medialab.island.simulation;

import java.util.List;
import java.util.function.ToDoubleFunction;

/**
 * Ημερήσια σύνολα χωρίς πολλαπλασιασμό με το βάρος της ημέρας.
 * @param fileName όνομα αρχείου ημέρας
 * @param weight πλήθος ημερών του έτους
 * @param hours 24 διαδοχικά αποτελέσματα
 */
public record DayResult(String fileName, int weight, List<HourResult> hours) {
    /** Αντιγράφει τις συλλογές ώστε να διατηρηθεί το στιγμιότυπο. */
    public DayResult {
        hours = List.copyOf(hours);
    }

    private double sum(ToDoubleFunction<HourResult> value) {
        return hours.stream().mapToDouble(value).sum();
    }

    /**
     * Ζήτηση σε kwh.
     * @return ζήτηση σε kWh
     */
    public double demand() { return sum(HourResult::demand); }
    /**
     * Ενέργεια φωτοβολταϊκών σε kwh.
     * @return ενέργεια φωτοβολταϊκών σε kWh
     */
    public double solar() { return sum(HourResult::solar); }
    /**
     * Αιολική ενέργεια σε kwh.
     * @return αιολική ενέργεια σε kWh
     */
    public double wind() { return sum(HourResult::wind); }
    /**
     * Παραγωγή ντιζελοστασίου σε kwh.
     * @return παραγωγή ντιζελοστασίου σε kWh
     */
    public double diesel() { return sum(HourResult::diesel); }
    /**
     * Ενέργεια φόρτισης από το δίκτυο σε kwh.
     * @return ενέργεια φόρτισης από το δίκτυο σε kWh
     */
    public double charge() { return sum(HourResult::charge); }
    /**
     * Ενέργεια εκφόρτισης προς το δίκτυο σε kwh.
     * @return ενέργεια εκφόρτισης προς το δίκτυο σε kWh
     */
    public double discharge() { return sum(HourResult::discharge); }
    /**
     * Ακάλυπτη ενέργεια σε kwh.
     * @return ακάλυπτη ενέργεια σε kWh
     */
    public double unmet() { return sum(HourResult::unmet); }
    /**
     * Περικοπή ενέργειας σε kwh.
     * @return περικοπή ενέργειας σε kWh
     */
    public double curtailed() { return sum(HourResult::curtailed); }
    /**
     * Εκπομπές σε kg co₂.
     * @return εκπομπές σε kg CO₂
     */
    public double emissionsKg() { return sum(HourResult::emissionsKg); }
    /**
     * Κόστος καυσίμου σε ευρώ.
     * @return κόστος καυσίμου σε ευρώ
     */
    public double fuelCost() { return sum(HourResult::fuelCost); }
    /**
     * Κόστος εκκινήσεων σε ευρώ.
     * @return κόστος εκκινήσεων σε ευρώ
     */
    public double startCost() { return sum(HourResult::startCost); }
    /**
     * Κόστος εκπομπών σε ευρώ.
     * @return κόστος εκπομπών σε ευρώ
     */
    public double carbonCost() { return sum(HourResult::carbonCost); }
    /**
     * Λειτουργικό κόστος σε ευρώ.
     * @return λειτουργικό κόστος σε ευρώ
     */
    public double operatingCost() { return sum(HourResult::operatingCost); }
    /**
     * Πλήθος εκκινήσεων.
     * @return πλήθος εκκινήσεων
     */
    public int starts() { return (int) hours.stream().filter(HourResult::started).count(); }
    /**
     * Ώρες με έλλειμμα.
     * @return ώρες με έλλειμμα
     */
    public int blackoutHours() { return (int) hours.stream().filter(h -> h.unmet() > 0).count(); }
}
