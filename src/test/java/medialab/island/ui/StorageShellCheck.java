package medialab.island.ui;

import javafx.application.Platform;
import javafx.scene.Scene;
import javafx.scene.control.*;
import medialab.island.io.*;
import medialab.island.model.*;
import medialab.island.optimization.SearchJob;
import medialab.island.simulation.AnnualEvaluator;
import java.io.IOException;
import java.nio.file.*;
import java.util.*;
import java.util.concurrent.*;

public final class StorageShellCheck {
    private static void check(boolean correct, String message) {
        if (!correct) throw new AssertionError(message);
    }

    interface Operation { void run() throws IOException; }

    private static void rejects(Operation action) throws IOException {
        try { action.run(); }
        catch (IOException expected) { return; }
        throw new AssertionError("Invalid input accepted");
    }

    public static void main(String[] args) throws Exception {
        Path root = Files.createTempDirectory(Path.of("target"), "storage-shell-");
        Path source = Path.of("medialab/scenarios");
        try (var paths = Files.walk(source)) {
            for (Path p : paths.toList()) {
                Path copy = root.resolve("scenarios").resolve(source.relativize(p));
                if (Files.isDirectory(p)) Files.createDirectories(copy);
                else Files.copy(p, copy);
            }
        }
        Files.createDirectory(root.resolve("scenarios/incomplete"));
        var scenarios = new ScenarioStore(root);
        check(scenarios.list().equals(List.of("a","b")), "Valid scenarios");
        var a = scenarios.load("a");
        var b = scenarios.load("b");
        var site = a.island().getSites().stream().filter(s -> s.getAllowed().contains("PV")).findFirst().orElseThrow();
        var plan = new Plan(Map.of(site.getId(), "pv100"));
        var annual = AnnualEvaluator.evaluate(a, plan);
        var saved = scenarios.saveIsland("a", a.island());
        check(annual.equals(AnnualEvaluator.evaluate(saved,plan)), "Island round-trip");
        var store = new ResultStore(root);
        store.savePlan("solar", a, plan);
        check(store.plans().equals(List.of("solar")) && plan.equals(store.loadPlan("solar",a)), "Plan round-trip");
        rejects(() -> store.loadPlan("solar", b));
        rejects(() -> store.savePlan("solar", a, new Plan(Map.of("unknown","pv100"))));
        check(plan.equals(store.loadPlan("solar",a)), "Rejected write replaced plan");
        var ranking = new ResultStore.Ranking(ResultStore.Method.EXHAUSTIVE, 2, ResultStore.Status.CANCELLED, 1,
                List.of(new SearchJob.Point(1, annual.annualCost())), List.of(annual));
        store.saveRanking("partial", a, ranking);
        check(store.rankings().equals(List.of("partial")) && ranking.equals(store.loadRanking("partial",a)), "Partial result");
        var csv = Files.readAllLines(store.exportCsv("partial", a, ranking));
        check(csv.size() == 2 && csv.getFirst().contains("annualCostEUR") && csv.getLast().contains("pv100"), "CSV");
        Path json = root.resolve("results/solar.plan.json");
        String original = Files.readString(json);
        Files.writeString(json, original.replace("\"pv100\"", "\"pv100\", \"" + site.getId() + "\": \"pv100\""));
        rejects(() -> store.loadPlan("solar",a));
        Files.writeString(json,original);
        if (!System.getProperty("os.name").startsWith("Linux") || System.getenv("DISPLAY") != null) {
            Platform.startup(() -> {});
            try {
                var test = new FutureTask<Void>(() -> {
                    var shell = new MainApp().content(root);
                    var scene = new Scene(shell, 960, 680);
                    shell.applyCss();
                    shell.layout();
                    var summary = (Label)scene.lookup("#summary");
                    check(summary.getText().contains(a.island().getName()), "Initial island summary");
                    @SuppressWarnings("unchecked")
                    var picker = (ComboBox<String>) scene.lookup("#scenario");
                    @SuppressWarnings("unchecked")
                    var plans = (ComboBox<String>) scene.lookup("#plan");
                    plans.getSelectionModel().select("solar");
                    var map = (IslandMap)scene.lookup("#map").getParent();
                    var p = site.getPosition();
                    check(map.description(p.x(),p.y()).contains("pv100"), "Plan marker");
                    picker.getSelectionModel().select("b");
                    check(summary.getText().contains(b.island().getName()), "Changed island summary");
                    var diesel = b.island().getDiesel();
                    p = diesel.getPosition();
                    check(map.description(p.x(),p.y()).contains(diesel.getId()), "Diesel coordinates");
                    return null;
                });
                Platform.runLater(test);
                test.get(30,TimeUnit.SECONDS);
            } finally { Platform.exit(); }
        }
        System.out.println("Storage and shell checks passed");
    }
}
