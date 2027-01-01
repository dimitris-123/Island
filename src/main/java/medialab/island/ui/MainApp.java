package medialab.island.ui;

import javafx.application.Application;
import javafx.scene.Scene;
import javafx.geometry.Insets;
import javafx.scene.control.*;
import javafx.scene.layout.*;
import javafx.stage.Stage;
import medialab.island.io.*;
import medialab.island.model.*;
import medialab.island.simulation.AnnualEvaluator;
import java.io.IOException;
import java.nio.file.Path;
import java.util.Map;

public class MainApp extends Application {
    private Scenario current;
    private ResultStore results;
    private IslandMap map;
    private final Label details = new Label();
    private final Label summary = new Label();
    private final ComboBox<String> plans = new ComboBox<>();

    @Override
    public void start(Stage stage) throws IOException {
        stage.setTitle("MediaLab Energy Island");
        stage.setScene(new Scene(content(Path.of("medialab")), 960, 680));
        stage.show();
    }

    BorderPane content(Path root) throws IOException {
        var scenarios = new ScenarioStore(root);
        results = new ResultStore(root);
        var picker = new ComboBox<String>();
        picker.setId("scenario");
        plans.setId("plan");
        summary.setId("summary");
        picker.setPromptText("Επιλογή σεναρίου");
        plans.setPromptText("Κενό σχέδιο");
        var clear = new Button("Κενό σχέδιο");
        clear.setOnAction(e -> {
            plans.getSelectionModel().clearSelection();
            if (current != null) display(new Plan(Map.of()));
        });
        var toolbar = new HBox(10, new Label("Σενάριο"), picker, new Label("Σχέδιο"), plans, clear);
        toolbar.setAlignment(javafx.geometry.Pos.CENTER_LEFT);
        map = new IslandMap((x,y) -> {
            map.select(x,y);
            details.setText(map.description(x,y));
        });
        var tabs = new TabPane(new Tab("Χάρτης και επεξεργασία", map));
        for (String name : new String[]{"Προσομοίωση", "Βελτιστοποίηση", "Αποτελέσματα"}) {
            var tab = new Tab(name);
            tab.setDisable(true);
            tabs.getTabs().add(tab);
        }
        tabs.setTabClosingPolicy(TabPane.TabClosingPolicy.UNAVAILABLE);
        summary.setWrapText(true);
        var header = new VBox(10, toolbar, summary);
        header.setPadding(new Insets(14));
        details.setPadding(new Insets(8,14,8,14));
        var shell = new BorderPane(tabs, header, null, details, null);
        picker.valueProperty().addListener((observable, oldId, id) -> {
            try {
                current = scenarios.load(id);
                plans.getSelectionModel().clearSelection();
                plans.getItems().clear();
                for (String name : results.plans()) {
                    try { results.loadPlan(name, current); plans.getItems().add(name); }
                    catch (IOException incompatible) { /* Only compatible plans are selectable. */ }
                }
                display(new Plan(Map.of()));
            } catch (IOException ex) { details.setText(ex.getMessage()); }
        });
        plans.valueProperty().addListener((observable, oldName, name) -> {
            if (plans.getValue() == null) return;
            try { display(results.loadPlan(plans.getValue(), current)); }
            catch (IOException ex) { details.setText(ex.getMessage()); }
        });
        picker.getItems().setAll(scenarios.list());
        if (picker.getItems().isEmpty()) summary.setText("Δεν βρέθηκαν έγκυρα σενάρια στο medialab/scenarios.");
        else picker.getSelectionModel().selectFirst();
        return shell;
    }

    private void display(Plan plan) {
        var island = current.island();
        var result = AnnualEvaluator.evaluate(current, plan);
        var share = result.renewableShare();
        summary.setText(String.format("%s · %d × %d   |   Budget %,.2f €   |   CAPEX %,.2f €   |   Ετήσιο κόστος %,.2f €   |   ΑΠΕ %s   |   %s",
                island.getName(), island.getWidth(), island.getHeight(), result.budget(), result.investment(),
                result.annualCost(), share.isPresent() ? String.format("%.1f%%", 100 * share.getAsDouble()) : "—",
                result.acceptable() ? "Αποδεκτό" : "Μη αποδεκτό"));
        map.display(current, plan);
        details.setText(map.description(0,0));
    }

    public static void main(String[] args) {
        launch(args);
    }
}
