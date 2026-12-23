package medialab.island.simulation;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.List;
import medialab.island.model.*;
import medialab.island.io.PlanValidator;

/** Αξιολόγηση ενός πλήρους σχεδίου με ανεξάρτητη προσομοίωση κάθε ημέρας. */
public final class AnnualEvaluator {
    private AnnualEvaluator() {}

    /**
     * Υπολογίζει το Κ και την αποδοχή ακόμη και για σχέδια που υπερβαίνουν το budget.
     * @param scenario επικυρωμένο σενάριο με συνολικό βάρος 365
     * @param plan αντιστοιχίσεις των κατειλημμένων θέσεων σε στοιχεία καταλόγου
     * @return ετήσια σύνολα και αστάθμιστες περιλήψεις των ημερών
     * @throws IllegalArgumentException αν υπάρχουν ασύμβατες αναθέσεις ή εσφαλμένα βάρη
     * @throws ArithmeticException αν τα μεγέθη υπερβούν τα αριθμητικά όρια
     */
    public static AnnualResult evaluate(Scenario scenario, Plan plan) {
        Simulator simulator = new Simulator(scenario, plan);
        Island island = scenario.island();
        BigDecimal budget = BigDecimal.valueOf(island.getBudget());
        var costs = PlanValidator.check(island, scenario.catalog(), plan);

        double demand = 0, solar = 0, wind = 0, diesel = 0;
        double unmet = 0, curtailed = 0, emissions = 0;
        double fuelCost = 0, startCost = 0, carbonCost = 0;
        int starts = 0, blackoutHours = 0, totalWeight = 0;
        List<AnnualResult.DaySummary> summaries = new ArrayList<>();
        for (DayProfile day : scenario.days()) {
            if (Thread.currentThread().isInterrupted()) throw new java.util.concurrent.CancellationException();
            int w = day.weight();
            if (w <= 0 || w > 365 - totalWeight) {
                throw new IllegalArgumentException("Μη έγκυρο βάρος για " + day.filename());
            }
            totalWeight += w;
            DayResult d = simulator.simulateDay(day);
            int dayStarts = d.starts();
            int dayBlackouts = d.blackoutHours();
            var summary = new AnnualResult.DaySummary(d.fileName(), w, d.demand(), d.diesel(),
                    dayStarts, d.unmet(), dayBlackouts, d.emissionsKg(), d.operatingCost());
            summaries.add(summary);

            // Τα ημερήσια μεγέθη περιέχουν ήδη το άθροισμα των 24 ωρών.
            demand += w * summary.demand();
            solar += w * d.solar();
            wind += w * d.wind();
            diesel += w * summary.diesel();
            starts += w * dayStarts;
            unmet += w * summary.unmet();
            blackoutHours += w * dayBlackouts;
            curtailed += w * d.curtailed();
            emissions += w * summary.emissionsKg();
            fuelCost += w * d.fuelCost();
            startCost += w * d.startCost();
            carbonCost += w * d.carbonCost();
        }
        if (totalWeight != 365) throw new IllegalArgumentException("Τα βάρη πρέπει να αθροίζονται σε 365");
        AnnualResult result = new AnnualResult(plan, budget, costs.capex(), costs.annualCapital(), demand,
                solar, wind, diesel, starts, unmet, blackoutHours, curtailed, emissions,
                fuelCost, startCost, carbonCost, summaries);
        for (double value : new double[]{result.annualCost(), demand, diesel, solar, wind,
                unmet, curtailed, emissions, result.renewableShare().orElse(0)}) {
            if (!Double.isFinite(value)) throw new ArithmeticException("Υπερχείλιση ετήσιου μεγέθους");
        }
        return result;
    }
}
