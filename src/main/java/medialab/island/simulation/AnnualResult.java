package medialab.island.simulation;

import java.math.BigDecimal;
import java.util.List;
import java.util.OptionalDouble;
import medialab.island.model.Plan;

/**
 * Ετήσια αποτελέσματα σε €, kWh και kg CO₂. Το σχέδιο διατηρείται για μελλοντική ταξινόμηση.
 * @param plan ανάθεση θέσεων σε στοιχεία καταλόγου
 * @param budget διαθέσιμο ποσό σε ευρώ
 * @param investment αρχική επένδυση σε ευρώ
 * @param annualCapitalCost ετήσιο κόστος εγκαταστάσεων σε ευρώ
 * @param demand ζήτηση σε kWh
 * @param solar ενέργεια φωτοβολταϊκών σε kWh
 * @param wind αιολική ενέργεια σε kWh
 * @param diesel παραγωγή ντιζελοστασίου σε kWh
 * @param starts πλήθος εκκινήσεων
 * @param unmet ακάλυπτη ενέργεια σε kWh
 * @param blackoutHours ώρες με έλλειμμα
 * @param curtailed περικοπή ενέργειας σε kWh
 * @param emissionsKg εκπομπές σε kg CO₂
 * @param fuelCost κόστος καυσίμου σε ευρώ
 * @param startCost κόστος εκκινήσεων σε ευρώ
 * @param carbonCost κόστος εκπομπών σε ευρώ
 * @param days ημερήσιες περιλήψεις πριν από τη στάθμιση
 */
public record AnnualResult(Plan plan, BigDecimal budget, BigDecimal investment,
                           double annualCapitalCost, double demand, double solar, double wind,
                           double diesel, int starts, double unmet, int blackoutHours,
                           double curtailed, double emissionsKg, double fuelCost,
                           double startCost, double carbonCost, List<DaySummary> days) {

    /**
     * Ημερήσια μεγέθη πριν από τη στάθμιση.
     * @param fileName όνομα αρχείου ημέρας
     * @param weight πλήθος ημερών του έτους
     * @param demand ζήτηση σε kWh
     * @param diesel παραγωγή ντιζελοστασίου σε kWh
     * @param starts πλήθος εκκινήσεων
     * @param unmet ακάλυπτη ενέργεια σε kWh
     * @param blackoutHours ώρες με έλλειμμα
     * @param emissionsKg εκπομπές σε kg CO₂
     * @param operatingCost λειτουργικό κόστος σε ευρώ
     */
    public record DaySummary(String fileName, int weight, double demand, double diesel,
                             int starts, double unmet, int blackoutHours,
                             double emissionsKg, double operatingCost) {}

    /** Αντιγράφει τις συλλογές ώστε να διατηρηθεί το στιγμιότυπο. */
    public AnnualResult {
        days = List.copyOf(days);
    }

    /** Το ετήσιο άθροισμα καυσίμου, εκκινήσεων και κόστους CO₂ σε ευρώ.
     * @return το ετήσιο άθροισμα καυσίμου, εκκινήσεων και κόστους CO₂ σε ευρώ
     */
    public double operatingCost() {
        return fuelCost + startCost + carbonCost;
    }

    /** Το ετήσιο κόστος Κ της εκφώνησης σε ευρώ.
     * @return το ετήσιο κόστος Κ της εκφώνησης σε ευρώ
     */
    public double annualCost() {
        return annualCapitalCost + operatingCost();
    }

    /** Το κλάσμα της εκφώνησης χωρίς περικοπή στο [0,1], ή κενό για μηδενική ζήτηση.
     * @return το κλάσμα της εκφώνησης χωρίς περικοπή στο [0,1], ή κενό για μηδενική ζήτηση
     */
    public OptionalDouble renewableShare() {
        return demand == 0 ? OptionalDouble.empty() : OptionalDouble.of(1 - diesel / demand);
    }

    /** True ακόμη και για επένδυση ακριβώς ίση με τον προϋπολογισμό.
     * @return true ακόμη και για επένδυση ακριβώς ίση με τον προϋπολογισμό
     */
    public boolean withinBudget() {
        return investment.compareTo(budget) <= 0;
    }

    /** True όταν υπάρχει έστω μία ώρα με ακάλυπτη ζήτηση.
     * @return true όταν υπάρχει έστω μία ώρα με ακάλυπτη ζήτηση
     */
    public boolean hasBlackout() {
        return blackoutHours > 0;
    }

    /** True αν ικανοποιούνται και οι δύο απαιτήσεις αποδοχής.
     * @return true αν ικανοποιούνται και οι δύο απαιτήσεις αποδοχής
     */
    public boolean acceptable() {
        return withinBudget() && !hasBlackout();
    }
}
