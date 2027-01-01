package medialab.island.optimization;

import java.math.BigDecimal;
import java.math.BigInteger;
import java.util.*;
import medialab.island.simulation.*;
import medialab.island.model.*;

/** Άπληστη βελτίωση μίας θέσης και έλεγχος ζευγών όταν η πρώτη σταματά. */
public final class HeuristicSearch {
    /** Προεπιλεγμένο όριο προσομοιώσεων της ευρετικής. */
    public static final int DEFAULT_LIMIT = 5000;

    private SearchJob job;
    static boolean runParallel(Scenario scenario, SearchJob job) {
        var search=new HeuristicSearch(scenario,DEFAULT_LIMIT);
        search.job=job;
        return search.run().limitReached();
    }

    private void flush() {
        if (job!=null) job.flush(this::accept);
    }

    private final Scenario scenario;
    private final List<Site> sites;
    private final List<List<String>> options = new ArrayList<>();
    private final Map<String,BigDecimal> prices = new HashMap<>();
    private final BigDecimal budget;
    private final Set<Map<String,String>> seen = new HashSet<>();
    private final TopTen top;
    private final int limit;
    private BigInteger total = BigInteger.ONE;
    private boolean stopped;
    private AnnualResult candidate;

    private HeuristicSearch(Scenario scenario, int limit) {
        if (limit < 1) throw new IllegalArgumentException("Απαιτείται τουλάχιστον μία αξιολόγηση.");
        this.limit = limit;
        this.scenario = scenario;
        sites = scenario.island().getSites();
        budget = BigDecimal.valueOf(scenario.island().getBudget());
        top = new TopTen(sites);
        for (var item : scenario.catalog().getItems())
            prices.put(item.getId(), BigDecimal.valueOf(item.getCapex()));
        for (Site site : sites) {
            List<String> ids = new ArrayList<>();
            ids.add(null); // Κενή θέση
            for (var item : scenario.catalog().getItems())
                if (site.getAllowed().contains(item.getType())) ids.add(item.getId());
            options.add(ids);
            total = total.multiply(BigInteger.valueOf(ids.size()));
        }
    }

    /**
     * Αποτελέσματα με το προεπιλεγμένο όριο αναζήτησης.
     * @param scenario σενάριο εργασίας
     * @return αποτελέσματα με το προεπιλεγμένο όριο αναζήτησης
     */
    public static SearchResult solve(Scenario scenario) { return solve(scenario, DEFAULT_LIMIT); }

    /**
     * Εκτελεί άπληστη αναζήτηση και τοπική βελτίωση.
     * @param scenario επικυρωμένο σενάριο
     * @param limit μέγιστο πλήθος διαφορετικών σχεδίων που θα προσομοιωθούν
     * @return κατάταξη, πορεία και πλήθος αξιολογήσεων
     */
    public static SearchResult solve(Scenario scenario, int limit) {
        return new HeuristicSearch(scenario, limit).run();
    }

    private SearchResult run() {
        consider(Map.of());
        flush();
        while (!stopped) {
            AnnualResult current = candidate;
            explore(current, false);
            flush();
            if (!stopped && candidate == current) {
                explore(current, true);
                flush();
            }
            if (candidate == current) break;
        }
        return top.result(total, BigInteger.ZERO, stopped);
    }

    private static void set(Map<String,String> map, String site, String item) {
        if (item == null) map.remove(site);
        else map.put(site, item);
    }

    private void explore(AnnualResult current, boolean pairs) {
        Plan base = current.plan();
        Map<String,String> trial = new HashMap<>(base.assignments());
        for (int i = 0; i < sites.size() && !stopped; i++) {
            String first = sites.get(i).getId();
            for (String x : options.get(i)) {
                if (stopped) return;
                if (Objects.equals(x, base.assignments().get(first))) continue;
                set(trial, first, x);
                if (!pairs) {
                    consider(trial);
                    continue;
                }
                // Η δεύτερη αλλαγή μπορεί να ελευθερώνει χρήματα για την πρώτη.
                for (int j = i+1; j < sites.size(); j++) {
                    String second = sites.get(j).getId();
                    for (String y : options.get(j)) {
                        if (stopped) return;
                        if (Objects.equals(y, base.assignments().get(second))) continue;
                        set(trial, second, y);
                        consider(trial);
                    }
                    set(trial, second, base.assignments().get(second));
                }
            }
            set(trial, first, base.assignments().get(first));
        }
    }

    private void consider(Map<String,String> trial) {
        if (job != null) job.check();
        if (seen.contains(trial)) return;
        BigDecimal sum = BigDecimal.ZERO;
        for (String id : trial.values()) sum = sum.add(prices.get(id));
        if (sum.compareTo(budget) > 0) return;
        if (seen.size() >= limit) {
            stopped = true;
            return;
        }
        Plan plan = new Plan(trial);
        seen.add(plan.assignments());
        if (job == null) accept(AnnualEvaluator.evaluate(scenario, plan));
        else job.submit(plan, this::accept);
    }

    private void accept(AnnualResult r) {
        if (job == null) top.record(r);
        if (candidate == null || better(r, candidate)) candidate = r;
    }

    private static boolean better(AnnualResult a, AnnualResult b) {
        if (a.acceptable() != b.acceptable()) return a.acceptable();
        if (a.unmet() != b.unmet()) return a.unmet() < b.unmet();
        if (a.annualCost() != b.annualCost()) return a.annualCost() < b.annualCost();
        return a.investment().compareTo(b.investment()) < 0;
    }
}
