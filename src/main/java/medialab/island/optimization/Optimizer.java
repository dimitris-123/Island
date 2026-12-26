package medialab.island.optimization;

import medialab.island.model.Scenario;

@FunctionalInterface
public interface Optimizer {
    Optimizer EXACT = ExhaustiveSearch::solve;
    Optimizer HEURISTIC = HeuristicSearch::solve;

    SearchResult search(Scenario scenario);
}
