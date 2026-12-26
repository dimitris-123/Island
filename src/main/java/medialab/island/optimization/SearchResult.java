package medialab.island.optimization;

import java.math.BigInteger;
import java.util.List;
import java.util.Optional;
import medialab.island.simulation.AnnualResult;

/** Total counts all compatible combinations. Pruned branches count budget cuts in exact DFS. */
public record SearchResult(BigInteger total, BigInteger evaluated, BigInteger accepted,
                           BigInteger prunedBranches, boolean limitReached,
                           List<AnnualResult> top, List<Improvement> history) {
    public record Improvement(BigInteger evaluated, double annualCost) {}

    public SearchResult {
        top = List.copyOf(top);
        history = List.copyOf(history);
    }

    public Optional<AnnualResult> best() {
        return top.stream().findFirst();
    }
}
