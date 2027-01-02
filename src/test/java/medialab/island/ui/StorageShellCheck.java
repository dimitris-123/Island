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
        verifyEditor(scenarios,store,a);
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
                    var terrain = (ComboBox<Terrain>)scene.lookup("#terrain");
                    Terrain initial = terrain.getValue();
                    terrain.setValue(initial == Terrain.SEA ? Terrain.LAND : Terrain.SEA);
                    terrain.fireEvent(new javafx.event.ActionEvent());
                    check(summary.getText().contains("Μη αποθηκευμένο νησί"), "Terrain edit updates summary");
                    // Reopen a fresh shell before exercising scenario switching.
                    shell = new MainApp().content(root);
                    scene = new Scene(shell,960,680);
                    shell.applyCss();
                    shell.layout();
                    summary = (Label)scene.lookup("#summary");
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
                    PlaybackSearchCheck.playback((TabPane)scene.lookup(".tab-pane"), b);
                    return null;
                });
                Platform.runLater(test);
                test.get(30,TimeUnit.SECONDS);
                PlaybackSearchCheck.search(b);
            } finally { Platform.exit(); }
        }
        System.out.println("Storage and shell checks passed");
    }

    private static void verifyEditor(ScenarioStore scenarios, ResultStore results, Scenario template) throws Exception {
        var copy = scenarios.createFromTemplate("editor-copy",template.id());
        rejects(() -> scenarios.createFromTemplate("editor-copy",template.id()));
        var session = new EditorSession(copy);
        var diesel = session.island().getDiesel();
        Position p = diesel.getPosition();
        Terrain original = session.island().getTerrain(p.x(),p.y());
        session.terrain(p,Terrain.SEA);
        check(session.islandDirty() && !session.problems().isEmpty(), "Terrain conflict");
        rejects(() -> scenarios.saveIsland(copy.id(),session.island()));
        check(scenarios.load(copy.id()).island().getTerrain(p.x(),p.y()) == original, "Invalid draft on disk");
        session.terrain(p,original);
        check(session.problems().isEmpty(), "Corrected terrain");
        session.remove(diesel);
        check(!session.problems().isEmpty(), "Missing diesel");
        session.put(null,diesel,null);
        var site = session.island().getSites().stream().filter(s -> s.getAllowed().contains("PV")).findFirst().orElseThrow();
        try {
            session.put(site,new Site(site.getId(),p,site.getAllowed()),null);
            throw new AssertionError("Overlapping move accepted");
        } catch (IllegalArgumentException ex) { check(ex.getMessage().contains("occupied cell"), "Collision feedback"); }
        session.assign(site,"pv100");
        check(session.planDirty(), "Plan dirty");
        var renamed = new Site("edited-site",site.getPosition(),List.of("PV"));
        session.put(site,renamed,"pv100");
        session.settings("Edited island",100000);
        scenarios.saveIsland(copy.id(),session.island());
        session.islandSaved();
        results.savePlan("edited",session.scenario(),session.plan());
        session.planSaved();
        check(!session.islandDirty() && !session.planDirty(),"Separate save points");
        var reopened = new EditorSession(scenarios.load(copy.id()));
        reopened.loadPlan(results.loadPlan("edited",reopened.scenario()));
        check(reopened.island().getBudget() == 100000 && reopened.plan().assignments().equals(Map.of("edited-site","pv100")), "Reopen edits");
        reopened.remove(reopened.at(renamed.getPosition()));
        check(reopened.plan().assignments().isEmpty() && reopened.planDirty(), "Deleting site clears installation");
        check(scenarios.load(template.id()).island().getName().equals(template.island().getName()), "Template preserved");
    }
}
