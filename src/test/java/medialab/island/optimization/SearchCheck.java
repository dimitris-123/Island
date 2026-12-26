package medialab.island.optimization;

import java.nio.file.Path;
import java.util.*;
import medialab.island.io.ScenarioLoader;
import medialab.island.simulation.*;
import medialab.island.model.*;

/** Ανεξάρτητη απαρίθμηση χωρίς κλάδεμα και με πλήρη ταξινόμηση για μικρά σενάρια. */
public final class SearchCheck {
    private SearchCheck() {}

    private static void check(boolean ok, String detail) {
        if (!ok) throw new AssertionError(detail);
    }

    private static void verify(Scenario s, int total, int evaluated, int accepted, int ties, double cost) {
        var result = ExhaustiveSearch.solve(s);
        check(result.total().intValueExact() == total, "total");
        check(result.evaluated().intValueExact() == evaluated, "evaluated");
        check(result.accepted().intValueExact() == accepted, "accepted");
        var sites = s.island().getSites();
        List<List<String>> options = new ArrayList<>();
        int count = 1;
        for (var site : sites) {
            var ids = s.catalog().getItems().stream().filter(item -> site.getAllowed().contains(item.getType()))
                    .map(CatalogItem::getId).sorted().toList();
            options.add(ids);
            count = Math.multiplyExact(count, ids.size()+1);
        }
        check(count == total, "product");
        List<AnnualResult> valid = new ArrayList<>();
        int inBudget = 0;
        // Αύξουσα λεξικογραφική σειρά με το τελευταίο ψηφίο να αλλάζει πρώτο.
        for (int index = 0; index < count; index++) {
            int value = index;
            Map<String,String> map = new HashMap<>();
            for (int i = sites.size()-1; i >= 0; i--) {
                int base = options.get(i).size()+1;
                int digit = value % base;
                value /= base;
                if (digit > 0) map.put(sites.get(i).getId(), options.get(i).get(digit-1));
            }
            var r = AnnualEvaluator.evaluate(s, new Plan(map));
            if (r.withinBudget()) inBudget++;
            if (r.acceptable()) valid.add(r);
        }
        check(inBudget == evaluated && valid.size() == accepted, "unpruned counts");
        valid.sort(Comparator.comparingDouble(AnnualResult::annualCost).thenComparing(AnnualResult::investment));
        check(result.top().size() == Math.min(10, accepted), "top size");
        for (int i = 0; i < result.top().size(); i++) {
            var actual = result.top().get(i);
            check(actual.plan().assignments().equals(valid.get(i).plan().assignments()), "rank " + (i+1));
            check(actual.annualCost() == valid.get(i).annualCost() && actual.acceptable(), "cost");
        }
        check(result.best().isPresent() == (accepted > 0), "empty");
        if (accepted > 0) {
            double best = result.best().orElseThrow().annualCost();
            check(Math.abs(best - cost) < 0.005, "optimum");
            check(valid.stream().filter(r -> Math.abs(r.annualCost()-best)<1e-8).count() == ties, "ties");
        }
        if (s.island().getBudget() > 0) compare(s, result);
        System.out.println(s.id() + " OK, unpruned = " + count + ", accepted = " + valid.size());
    }

    private static void compare(Scenario scenario, SearchResult exact) {
        var heuristic = Optimizer.HEURISTIC.search(scenario);
        double optimum = exact.best().orElseThrow().annualCost();
        check(Math.abs(heuristic.best().orElseThrow().annualCost() - optimum) < 1e-8, "heuristic cost");
        check(heuristic.evaluated().compareTo(exact.evaluated()) < 0, "heuristic evaluations");
        check(exact.prunedBranches().signum() > 0 && exact.evaluated().compareTo(exact.total()) < 0, "pruning");
        for (var result : List.of(exact, heuristic)) {
            var top = result.top();
            check(top.size() == 10 && top.stream().map(AnnualResult::plan).distinct().count() == 10, "unique");
            double previous = Double.NEGATIVE_INFINITY;
            for (var row : top) {
                check(row.acceptable() && row.annualCost() >= previous, "ranking");
                previous = row.annualCost();
            }
            previous = Double.POSITIVE_INFINITY;
            for (var point : result.history()) {
                check(point.annualCost() < previous, "history");
                previous = point.annualCost();
            }
            check(previous == result.best().orElseThrow().annualCost(), "final history");
        }
        var limited = HeuristicSearch.solve(scenario, 1);
        check(limited.limitReached() && limited.evaluated().intValueExact() == 1, "evaluation limit");
        System.out.printf(Locale.ROOT, "%s exact / heuristic: %.2f / %.2f EUR, %s / %s evaluations%n",
                scenario.id(), optimum, heuristic.best().orElseThrow().annualCost(), exact.evaluated(), heuristic.evaluated());
    }

    private static Scenario withBudget(Scenario s, double budget) {
        Island i = s.island();
        Terrain[][] map = new Terrain[i.getHeight()][i.getWidth()];
        for (int y = 0; y < map.length; y++)
            for (int x = 0; x < map[y].length; x++) map[y][x] = i.getTerrain(x, y);
        return new Scenario(s.id(), new Island(i.getName(), budget, map, i.getDiesel(),
                i.getLoads(), i.getSites()), s.catalog(), s.days());
    }

    private static void verifyLocalMinimum() {
        var sites = new ArrayList<Site>();
        for (int x = 2; x <= 4; x++)
            sites.add(new Site("s" + x, new Position(x, 0), List.of("PV")));
        var island = new Island("fixture", 300, new Terrain[][]{{
                Terrain.LAND, Terrain.SETTLEMENT, Terrain.LAND, Terrain.LAND, Terrain.LAND}},
                new DieselUnit("diesel", new Position(0, 0), 0, 500, 0.3, 0.75, 30),
                List.of(new LoadUnit("load", new Position(1, 0), "v", 1)), sites);
        var hours = new ArrayList<HourlyInput>();
        for (int h = 0; h < 24; h++)
            hours.add(new HourlyInput(h, h == 12 ? 1 : 0, 0, Map.of("v", 0.35)));
        var fixture = new Scenario("fixture", island, new Catalog(List.of(
                new PV("small", 100, 100, 10), new PV("large", 250, 300, 10))),
                List.of(new DayProfile("day.csv", 365, hours)));
        var exact = Optimizer.EXACT.search(fixture);
        var heuristic = Optimizer.HEURISTIC.search(fixture);
        check(exact.best().orElseThrow().plan().assignments().equals(
                Map.of("s2", "small", "s3", "small", "s4", "small")), "three small panels");
        check(heuristic.best().orElseThrow().annualCost() > exact.best().orElseThrow().annualCost(),
                "heuristic local minimum");
        check(heuristic.equals(Optimizer.HEURISTIC.search(fixture)), "repeatable heuristic");
    }

    public static void main(String[] args) throws Exception {
        verifyLocalMinimum();
        var a = ScenarioLoader.load(Path.of("medialab/scenarios/a"));
        var b = ScenarioLoader.load(Path.of("medialab/scenarios/b"));
        verify(a,384,348,348,8,295845.70);
        var exactB = Optimizer.EXACT.search(b);
        check(exactB.evaluated().intValueExact() == 7524 && exactB.accepted().intValueExact() == 683, "b counts");
        compare(b, exactB);
        check(Math.abs(exactB.best().orElseThrow().annualCost() - 950820.48) < 0.005, "b optimum");
        verify(withBudget(a,0),384,1,1,1,876688.17);
        var empty = ExhaustiveSearch.solve(withBudget(b,0));
        check(empty.best().isEmpty() && empty.top().isEmpty() && empty.evaluated().intValueExact()==1, "no solution");
        System.out.println("Optimization checks passed.");
    }
}
