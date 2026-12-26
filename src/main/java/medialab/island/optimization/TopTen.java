package medialab.island.optimization;

import java.util.*;
import java.math.BigInteger;
import medialab.island.simulation.AnnualResult;
import medialab.island.model.Site;

/** Κοινή κατάταξη. Κάθε αναζήτηση υποβάλλει κάθε αποδεκτό σχέδιο μία φορά. */
final class TopTen {
    static final int LIMIT = 10;
    private final List<Site> sites;
    private final Comparator<AnnualResult> order;
    private final PriorityQueue<AnnualResult> heap;

    private final List<SearchResult.Improvement> history = new ArrayList<>();
    private BigInteger evaluated = BigInteger.ZERO;
    private BigInteger accepted = BigInteger.ZERO;
    private double bestCost = Double.POSITIVE_INFINITY;

    SearchResult result(BigInteger total, BigInteger pruned, boolean limitReached) {
        return new SearchResult(total, evaluated, accepted, pruned, limitReached, sorted(), history);
    }

    TopTen(List<Site> sites) {
        this.sites = sites;
        order = Comparator.comparingDouble(AnnualResult::annualCost)
                .thenComparing(AnnualResult::investment)
                .thenComparing(this::compareAssignments);
        heap = new PriorityQueue<>(LIMIT, order.reversed());
    }

    private int compareAssignments(AnnualResult a, AnnualResult b) {
        for (Site site : sites) {
            String x = a.plan().assignments().get(site.getId());
            String y = b.plan().assignments().get(site.getId());
            int cmp = Objects.compare(x, y, Comparator.nullsFirst(String::compareTo));
            if (cmp != 0) return cmp;
        }
        return 0;
    }

    List<AnnualResult> sorted() {
        var sorted = new ArrayList<>(heap);
        sorted.sort(order);
        return List.copyOf(sorted);
    }

    void record(AnnualResult result) {
        evaluated = evaluated.add(BigInteger.ONE);
        if (!result.acceptable()) return;
        accepted = accepted.add(BigInteger.ONE);
        if (result.annualCost() < bestCost) {
            bestCost = result.annualCost();
            history.add(new SearchResult.Improvement(evaluated, bestCost));
        }
        if (heap.size() == LIMIT) {
            if (order.compare(result, heap.element()) >= 0) return;
            heap.remove(); // Η ρίζα είναι το χειρότερο από τα δέκα.
        }
        heap.add(result);
    }
}
