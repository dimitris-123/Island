package medialab.island.ui;

import javafx.application.Application;
import javafx.geometry.Insets;
import javafx.scene.Scene;
import javafx.scene.control.*;
import javafx.scene.layout.*;
import javafx.stage.Stage;
import javafx.stage.Window;
import medialab.island.io.*;
import medialab.island.model.*;
import medialab.island.simulation.AnnualEvaluator;
import java.io.IOException;
import java.nio.file.Path;
import java.util.*;

public class MainApp extends Application {
    private final Tab simulationTab = new Tab("Προσομοίωση");
    private final TabPane tabs = new TabPane();
    private final Tab optimizationTab = new Tab("Βελτιστοποίηση");
    private SimulationPane simulation;
    private OptimizationPane optimization;
    private Scenario activeScenario;
    private Plan activePlan;
    private EditorSession session;
    private ScenarioStore scenarios;
    private ResultStore results;
    private IslandMap map;
    private Position cell = new Position(0,0);
    private final Label details = new Label(), summary = new Label(), errors = new Label();
    private final ComboBox<String> picker = new ComboBox<>(), plans = new ComboBox<>();
    private final VBox tools = new VBox(8);
    private boolean syncing;

    @Override public void start(Stage stage) throws IOException {
        stage.setTitle("MediaLab Energy Island");
        stage.setScene(new Scene(content(Path.of("medialab")), 1080, 720));
        stage.setOnCloseRequest(e -> { if (!discard(true)) e.consume(); });
        stage.show();
    }

    private Window window() { return details.getScene() == null ? null : details.getScene().getWindow(); }

    private boolean confirm(String question) {
        var alert = new Alert(Alert.AlertType.CONFIRMATION, question, ButtonType.YES, ButtonType.CANCEL);
        alert.initOwner(window());
        return alert.showAndWait().orElse(ButtonType.CANCEL) == ButtonType.YES;
    }

    private boolean discard(boolean includeIsland) {
        return session == null || (!(includeIsland && session.islandDirty()) && !session.planDirty())
                || confirm("Υπάρχουν μη αποθηκευμένες αλλαγές. Να απορριφθούν;");
    }

    private Optional<String> name(String prompt, String initial) {
        var dialog = new TextInputDialog(initial == null ? "" : initial);
        dialog.initOwner(window());
        dialog.setHeaderText(prompt);
        return dialog.showAndWait().map(String::strip);
    }

    @FunctionalInterface private interface Action { void run() throws IOException; }

    private void run(Action action) {
        try { action.run(); }
        catch (IOException | IllegalArgumentException ex) { details.setText(ex.getMessage()); }
    }

    private Button button(String text, Action action) {
        var b = new Button(text);
        b.setOnAction(e -> run(action));
        return b;
    }

    BorderPane content(Path root) throws IOException {
        scenarios = new ScenarioStore(root);
        results = new ResultStore(root);
        picker.setId("scenario"); plans.setId("plan"); summary.setId("summary");
        plans.setPromptText("Επιλογή σχεδίου");
        var toolbar = new FlowPane(8,6,new Label("Σενάριο"),picker,
                button("Νέο από πρότυπο",this::createScenario),button("Αποθήκευση νησιού",this::saveIsland),
                new Label("Σχέδιο"),plans,button("Κενό σχέδιο",() -> {
                    if (session != null && discard(false)) {
                        session.loadPlan(new Plan(Map.of()));
                        selectSilently(plans,null);
                        refresh();
                    }
                }),button("Αποθήκευση σχεδίου",this::savePlan));
        map = new IslandMap((x,y) -> { cell = new Position(x,y); selectCell(); });
        var scroll = new ScrollPane(tools);
        scroll.setFitToWidth(true); scroll.setPrefWidth(245);
        tools.setPadding(new Insets(10));
        var editor = new BorderPane(map,null,scroll,null,null);
        tabs.getTabs().add(new Tab("Χάρτης και επεξεργασία",editor));
        var resultsTab = new Tab("Αποτελέσματα");
        resultsTab.setDisable(true);
        simulationTab.setDisable(true);
        optimizationTab.setDisable(true);
        tabs.getTabs().addAll(simulationTab,optimizationTab,resultsTab);
        tabs.getSelectionModel().selectedItemProperty().addListener((o,old,next) -> {
            if (old == simulationTab && simulation != null) simulation.stop();
            showWorkspace();
        });
        tabs.setTabClosingPolicy(TabPane.TabClosingPolicy.UNAVAILABLE);
        summary.setWrapText(true); details.setWrapText(true); errors.setWrapText(true);
        errors.setStyle("-fx-text-fill: #a51d35");
        var header = new VBox(8,toolbar,summary);
        header.setPadding(new Insets(12));
        var footer = new VBox(4,details,errors);
        footer.setPadding(new Insets(8));
        var shell = new BorderPane(tabs,header,null,footer,null);
        picker.valueProperty().addListener((o,old,id) -> {
            if (syncing || id == null) return;
            if (!discard(true)) { selectSilently(picker,old); return; }
            try { open(scenarios.load(id)); }
            catch (IOException ex) { selectSilently(picker,old); details.setText(ex.getMessage()); }
        });
        plans.valueProperty().addListener((o,old,key) -> {
            if (syncing || key == null) return;
            if (!discard(false)) { selectSilently(plans,old); return; }
            try {
                session.loadPlan(results.loadPlan(key,session.scenario()));
                refresh();
            } catch (IOException ex) { selectSilently(plans,old); details.setText(ex.getMessage()); }
        });
        picker.getItems().setAll(scenarios.list());
        if (picker.getItems().isEmpty()) summary.setText("Δεν βρέθηκε έγκυρο πρότυπο στο medialab/scenarios.");
        else picker.getSelectionModel().selectFirst();
        return shell;
    }

    private void selectSilently(ComboBox<String> box, String value) {
        syncing = true;
        try { box.setValue(value); } finally { syncing = false; }
    }

    private void open(Scenario next) throws IOException {
        var compatible = new ArrayList<String>();
        for (String key : results.plans()) {
            try { results.loadPlan(key,next); compatible.add(key); }
            catch (IOException incompatible) { /* List only plans for this island. */ }
        }
        session = new EditorSession(next);
        selectSilently(plans,null);
        plans.getItems().setAll(compatible);
        cell = new Position(0,0);
        refresh();
    }

    private void createScenario() throws IOException {
        if (session == null) return;
        var id = name("Νέος φάκελος από το αποθηκευμένο πρότυπο " + session.scenario().id(), "");
        if (id.isEmpty() || !discard(true)) return;
        var next = scenarios.createFromTemplate(id.get(),session.scenario().id());
        open(next);
        picker.getItems().add(next.id());
        selectSilently(picker,next.id());
    }

    private void requireValid() {
        var issues = session.problems();
        if (!issues.isEmpty()) throw new IllegalArgumentException("Διόρθωσε το προσχέδιο πριν την αποθήκευση. " + issues.getFirst());
    }

    private void saveIsland() throws IOException {
        if (session == null) return;
        requireValid();
        scenarios.saveIsland(session.scenario().id(),session.island());
        session.islandSaved();
        refresh();
    }

    private void savePlan() throws IOException {
        if (session == null) return;
        requireValid();
        var key = name("Όνομα σχεδίου",plans.getValue());
        if (key.isEmpty()) return;
        if (results.plans().contains(key.get()) && !confirm("Αντικατάσταση του σχεδίου " + key.get() + ";")) return;
        if (session.islandDirty()) {
            if (!confirm("Να αποθηκευτούν πρώτα οι αλλαγές του νησιού για αυτό το σχέδιο;")) return;
            saveIsland();
        }
        results.savePlan(key.get(),session.scenario(),session.plan());
        session.planSaved();
        if (!plans.getItems().contains(key.get())) plans.getItems().add(key.get());
        selectSilently(plans,key.get());
        refresh();
    }

    private void refresh() {
        var issues = session.problems();
        errors.setText(issues.isEmpty() ? "" : String.join("\n",issues.stream().distinct().limit(3).toList()));
        String dirty = (session.islandDirty() ? " · Μη αποθηκευμένο νησί" : "")
                + (session.planDirty() ? " · Μη αποθηκευμένο σχέδιο" : "");
        var island = session.island();
        String heading = String.format("%s · %d × %d   |   Budget %,.2f €",island.getName(),island.getWidth(),island.getHeight(),island.getBudget());
        if (issues.isEmpty()) {
            var result = AnnualEvaluator.evaluate(session.scenario(),session.plan());
            var share = result.renewableShare();
            summary.setText(heading + String.format("   |   CAPEX %,.2f €   |   Ετήσιο κόστος %,.2f €   |   ΑΠΕ %s   |   %s",
                    result.investment(),result.annualCost(),share.isPresent() ? String.format("%.1f%%",100*share.getAsDouble()) : "—",
                    result.acceptable() ? "Αποδεκτό" : "Μη αποδεκτό") + dirty);
        } else summary.setText(heading + "   |   Άκυρο προσχέδιο" + dirty);
        updateWorkspaces(issues.isEmpty());
        map.display(session.scenario(),session.plan(),issues);
        selectCell();
    }

    private void updateWorkspaces(boolean valid) {
        Scenario next = valid ? session.scenario() : null;
        Plan plan = valid ? session.plan() : null;
        if (next != activeScenario || !Objects.equals(plan,activePlan)) {
            if (simulation != null) simulation.stop();
            simulation = null;
            simulationTab.setContent(null);
        }
        if (next != activeScenario) {
            if (optimization != null) optimization.close();
            optimization = null;
            optimizationTab.setContent(null);
        }
        activeScenario = next;
        activePlan = plan;
        simulationTab.setDisable(!valid);
        optimizationTab.setDisable(!valid);
        showWorkspace();
    }

    private void showWorkspace() {
        if (activeScenario == null) return;
        Tab selected = tabs.getSelectionModel().getSelectedItem();
        if (selected == simulationTab && simulation == null) {
            simulation = new SimulationPane(activeScenario,activePlan);
            simulationTab.setContent(simulation);
        }
        if (selected == optimizationTab && optimization == null) {
            optimization = new OptimizationPane(activeScenario);
            optimizationTab.setContent(optimization);
        }
    }

    @Override public void stop() {
        if (simulation != null) simulation.stop();
        if (optimization != null) optimization.close();
    }

    private void selectCell() {
        if (session == null) return;
        map.select(cell.x(),cell.y());
        details.setText(map.description(cell.x(),cell.y()));
        var terrain = new ComboBox<Terrain>();
        terrain.setId("terrain");
        terrain.getItems().setAll(Terrain.values());
        terrain.setValue(session.island().getTerrain(cell.x(),cell.y()));
        terrain.setOnAction(e -> { session.terrain(cell,terrain.getValue()); refresh(); });
        tools.getChildren().setAll(button("Όνομα και budget",() -> {
            if (new Forms(window(),"Στοιχεία νησιού").settings(session)) refresh();
        }),new Separator(),new Label("Έδαφος κελιού"),terrain);
        Object item = session.at(cell);
        if (item == null) {
            for (String type : List.of("LOAD","SITE","DIESEL"))
                tools.getChildren().add(button("Προσθήκη " + type,() -> edit(null,type)));
        } else {
            String type = item instanceof Site ? "SITE" : item instanceof LoadUnit ? "LOAD" : "DIESEL";
            tools.getChildren().addAll(button("Ιδιότητες και μετακίνηση",() -> edit(item,type)),
                    button("Διαγραφή " + EditorSession.id(item),() -> { session.remove(item); refresh(); }));
            if (item instanceof Site site) {
                var choice = new ComboBox<String>();
                for (var entry : session.scenario().catalog().getItems())
                    if (site.getAllowed().contains(entry.getType())) choice.getItems().add(entry.getId());
                choice.setPromptText("Κενή θέση");
                choice.setValue(session.plan().assignments().get(site.getId()));
                choice.setOnAction(e -> run(() -> { session.assign(site,choice.getValue()); refresh(); }));
                tools.getChildren().addAll(new Label("Εγκατάσταση"),choice,
                        button("Αφαίρεση εγκατάστασης",() -> { session.assign(site,null); refresh(); }));
            }
        }
    }

    private void edit(Object old, String type) {
        if (new Forms(window(),type).element(session,old,type,cell.x(),cell.y())) refresh();
    }

    public static void main(String[] args) { launch(args); }
}
