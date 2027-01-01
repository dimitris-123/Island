package medialab.island.optimization;

import java.math.BigDecimal;
import java.math.BigInteger;
import java.util.*;
import medialab.island.simulation.*;
import medialab.island.model.*;

/** Αναζήτηση βάθους με κλάδεμα βάσει του αρχικού κόστους. */
public final class ExhaustiveSearch {
    private SearchJob job;
    private BigInteger[] suffix;

    static void runParallel(Scenario scenario,SearchJob job) {
        var search=new ExhaustiveSearch(scenario);
        search.job=job;
        job.total(search.total);
        int n=search.sites.size();
        search.suffix=new BigInteger[n+1];
        search.suffix[n]=BigInteger.ONE;
        for (int i=n-1;i>=0;i--)
            search.suffix[i]=search.suffix[i+1].multiply(BigInteger.valueOf(search.options.get(i).size()+1L));
        search.visit(0,BigDecimal.ZERO);
        job.flush(r -> {});
    }

    private final Scenario scenario;
    private final List<Site> sites;
    private final List<List<CatalogItem>> options = new ArrayList<>();
    private final BigDecimal budget;
    private final Map<String,String> selected = new HashMap<>();
    private final TopTen top;
    private BigInteger total = BigInteger.ONE;
    private BigInteger branches = BigInteger.ZERO;
    private ExhaustiveSearch(Scenario scenario) {
        this.scenario = scenario;
        sites = scenario.island().getSites();
        budget = BigDecimal.valueOf(scenario.island().getBudget());
        for (CatalogItem item : scenario.catalog().getItems()) {
            if (item.getCapex() < 0) throw new IllegalArgumentException("Αρνητική επένδυση");
        }
        for (Site site : sites) {
            var allowed = scenario.catalog().getItems().stream().filter(item -> site.getAllowed().contains(item.getType())).toList();
            options.add(allowed);
            total = total.multiply(BigInteger.valueOf(1L + allowed.size()));
        }
        top = new TopTen(sites);
    }

    /**
     * Εξετάζει όλες τις συμβατές αναθέσεις με κλάδεμα βάσει προϋπολογισμού.
     * @param scenario επικυρωμένο σενάριο
     * @return έως δέκα αποδεκτά σχέδια σε αύξουσα σειρά κόστους και στατιστικά
     */
    public static SearchResult solve(Scenario scenario) {
        var search = new ExhaustiveSearch(scenario);
        search.visit(0, BigDecimal.ZERO);
        return search.top.result(search.total, search.branches, false);
    }

    private void visit(int depth, BigDecimal investment) {
        if (job != null) job.check();
        if (depth == sites.size()) {
            var plan = new Plan(selected);
            if (job == null) top.record(AnnualEvaluator.evaluate(scenario, plan));
            else job.submit(plan, r -> {});
            return;
        }
        String id = sites.get(depth).getId();
        visit(depth + 1, investment); // Αφήνουμε τη θέση κενή.
        for (CatalogItem item : options.get(depth)) {
            var next = investment.add(BigDecimal.valueOf(item.getCapex()));
            if (next.compareTo(budget) > 0) {
                if (job != null) job.skip(suffix[depth + 1]);
                branches = branches.add(BigInteger.ONE);
                continue; // Καμία συνέχεια δεν μπορεί να μειώσει το κόστος αγοράς.
            }
            selected.put(id, item.getId());
            visit(depth + 1, next);
            selected.remove(id); // Αναίρεση πριν εξεταστεί η επόμενη επιλογή.
        }
    }
}
