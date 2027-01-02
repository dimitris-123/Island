package medialab.island.ui;

import java.util.*;
import javafx.animation.*;
import javafx.geometry.*;
import javafx.scene.chart.*;
import javafx.scene.control.*;
import javafx.scene.layout.*;
import javafx.util.Duration;
import medialab.island.model.*;
import medialab.island.simulation.*;

/** Μία επιλεγμένη ημέρα σε 24 στιγμιότυπα. Το Timeline ενημερώνει μόνο την προβολή. */
final class SimulationPane extends BorderPane {
    private static final Locale EL=Locale.forLanguageTag("el-GR");
    private final Scenario scenario;
    private final Plan plan;
    private final IslandMap map=new IslandMap((x,y)->{});
    private final ComboBox<String> day=new ComboBox<>();
    private final Button play=new Button("Έναρξη"),pause=new Button("Παύση"),step=new Button("Βήμα"),
            reset=new Button("Αρχή");
    private final Label time=new Label(),summary=new Label(),energy=new Label();
    private final VBox units=new VBox(4);
    private final Timeline timer=new Timeline(new KeyFrame(Duration.seconds(1),e->advance()));
    private final LineChart<Number,Number> power=Plots.chart(true),storage=Plots.chart(true);
    private final FlowPane sources=new FlowPane(12,2),batteries=new FlowPane(12,2);
    private DayResult result;
    private int index=-1;

    SimulationPane(Scenario scenario, Plan plan) {
        this.scenario=scenario;
        this.plan=plan;
        setPadding(new Insets(10,14,10,14));
        power.setId("hourlyPower");
        storage.setId("hourlyStorage");
        timer.setCycleCount(Animation.INDEFINITE);
        time.getStyleClass().add("heading");
        time.setMinWidth(83); time.setId("clock");
        var speed=new ComboBox<Double>(); speed.getItems().addAll(0.5,1.0,2.0,4.0);
        speed.setValue(1.0); speed.setOnAction(e -> timer.setRate(speed.getValue()));
        var next=new Region(); HBox.setHgrow(next,Priority.ALWAYS);
        day.setId("day"); day.setPrefWidth(185);
        var tools=new HBox(8,new Label("Ημέρα"),day,time,next,play,pause,step,reset,new Label("×"),speed);
        tools.setAlignment(Pos.CENTER_LEFT); tools.setPadding(new Insets(0,0,9,0));
        setTop(tools);
        play.getStyleClass().add("primary"); play.setId("play"); pause.setId("pause"); step.setId("step"); reset.setId("reset");
        play.setOnAction(e -> {
            if (index==23) rewind();
            if (index<0) advance();
            timer.play(); controls();
        });
        pause.setOnAction(e -> stop()); step.setOnAction(e -> { stop(); advance(); });
        reset.setOnAction(e -> rewind());
        var keys=new FlowPane(10,2);
        String[] names={"ΑΠΕ","Μπαταρία","Diesel","Φορτίο"};
        String[] inks={"#00796B","#7349AC","#37465E","#943B19"};
        for (int i=0;i<names.length;i++) {
            var key=new Label("●  "+names[i]);
            key.setStyle("-fx-text-fill:"+inks[i]+";-fx-font-size:12px;");
            keys.getChildren().add(key);
        }
        var left=new VBox(5,title("Ροές στο δίκτυο"),map,keys,energy);
        left.getStyleClass().add("panel");
        map.setMinSize(235,145); map.setPrefSize(480,295);
        VBox.setVgrow(map,Priority.ALWAYS);
        energy.setWrapText(true); energy.setMinHeight(Region.USE_PREF_SIZE); energy.setMaxWidth(Double.MAX_VALUE);
        units.setPadding(new Insets(4));
        var scroll=new ScrollPane(units); scroll.setFitToWidth(true); scroll.setPrefHeight(124);
        scroll.setMinHeight(72); scroll.setHbarPolicy(ScrollPane.ScrollBarPolicy.NEVER);
        left.getChildren().addAll(new Separator(),title("Κατάσταση μονάδων"),scroll);
        var right=new VBox(4,title("Ζήτηση και παραγωγή   ·   kWh ανά ώρα"),sources,power,
                title("Στάθμη μπαταριών   ·   % ανά ώρα"),batteries,storage);
        right.getStyleClass().add("panel");
        var layout=new GridPane(); layout.setHgap(12);
        var c1=new ColumnConstraints(); c1.setPercentWidth(46);
        var c2=new ColumnConstraints(); c2.setPercentWidth(54);
        layout.getColumnConstraints().addAll(c1,c2);
        var row=new RowConstraints(); row.setPercentHeight(100); layout.getRowConstraints().add(row);
        layout.addRow(0,left,right);
        layout.setMinHeight(410);
        var viewport=new ScrollPane(layout);
        viewport.setFitToWidth(true); viewport.setFitToHeight(true);
        viewport.setHbarPolicy(ScrollPane.ScrollBarPolicy.NEVER);
        setCenter(viewport);
        summary.setWrapText(true); summary.setMinHeight(Region.USE_PREF_SIZE); summary.setPadding(new Insets(10,0,6,0)); summary.setId("daySummary");
        summary.setStyle("-fx-text-fill:#164459;-fx-font-weight:bold;-fx-font-size:13px;");
        setBottom(summary);
        map.display(scenario,plan,List.of());
        map.select(-1,-1);
        for (var d:scenario.days()) day.getItems().add(d.filename());
        day.valueProperty().addListener((o,old,value) -> initDay());
        day.getSelectionModel().selectFirst();

    }

    private static Label title(String text) {
        var label=new Label(text); label.getStyleClass().add("section"); return label;
    }

    private void initDay() {
        stop();
        result=new Simulator(scenario,plan).simulateDay(scenario.days().get(day.getSelectionModel().getSelectedIndex()));
        rewind();
    }

    void stop() { timer.stop(); controls(); }

    private void controls() {
        boolean playing=timer.getStatus()==Animation.Status.RUNNING;
        play.setDisable(playing); pause.setDisable(!playing); step.setDisable(playing || index==23);
        play.setText(index==23?"Επανάληψη":index>=0?"Συνέχεια":"Έναρξη");
    }

    private void rewind() {
        index=-1; stop(); map.flow(null); time.setText("— : —");
        units.getChildren().setAll(new Label("Πάτησε Έναρξη ή Βήμα για την ώρα 00:00."));
        energy.setText("Τρέχον σχέδιο   ·   "+plan.assignments().size()+" εγκαταστάσεις");
        energy.setStyle("-fx-text-fill:#164459;");
        summary.setText("Ημέρα "+result.fileName()+"   ·   Βάρος "+result.weight()+"   ·   24 ωριαία βήματα");
        power.getData().clear(); storage.getData().clear();
        power.setCreateSymbols(false); storage.setCreateSymbols(false);
        sources.getChildren().clear(); batteries.getChildren().clear();
        int n=0;
        for (String name:List.of("Ζήτηση","Φωτοβολταϊκά","Αιολικά","Diesel")) Plots.add(power,sources,name,n++);
        n=4;
        for (var b:result.hours().getFirst().batteries()) Plots.add(storage,batteries,b.siteId(),n++);
        if (storage.getData().isEmpty()) batteries.getChildren().add(new Label("Δεν υπάρχουν μπαταρίες στο τρέχον σχέδιο."));
        var axis=(NumberAxis)storage.getYAxis();
        axis.setAutoRanging(false); axis.setLowerBound(0); axis.setUpperBound(100); axis.setTickUnit(25);
    }

    private void advance() {
        if (index>=23) return;
        var h=result.hours().get(++index);
        if (index<=1) { power.setCreateSymbols(index==0); storage.setCreateSymbols(index==0); }
        time.setText(String.format(Locale.ROOT,"%02d:00",h.hour()));
        map.flow(h);
        energy.setStyle(h.unmet()>0?"-fx-text-fill:#ae2838;":"-fx-text-fill:#164459;");
        energy.setText(String.format(EL,"Ζήτηση %,.2f · ΑΠΕ %,.2f · Diesel %,.2f kWh%nΈλλειμμα %,.3f · Περικοπή %,.3f kWh · %,.2f €",
                h.demand(),h.solar()+h.wind(),h.diesel(),h.unmet(),h.curtailed(),h.operatingCost()));
        double[] values={h.demand(),h.solar(),h.wind(),h.diesel()};
        for (int j=0;j<values.length;j++) power.getData().get(j).getData().add(new XYChart.Data<>(index,values[j]));
        units.getChildren().clear();
        for (var load : scenario.island().getLoads())
            detail("%s   ·   %s   ·   ζήτηση %,.2f kWh",load.getId(),load.getCategory(),h.loadById().get(load.getId()));
        detail("%s   ·   Diesel   ·   %s   ·   %,.2f kWh",scenario.island().getDiesel().getId(),
                h.started()?"εκκίνηση":h.diesel()>0?"σε λειτουργία":"εκτός",h.diesel());
        for (var s:scenario.island().getSites()) {
            String id=s.getId();
            if (h.productionBySite().containsKey(id)) detail("%s   ·   %s   ·   %,.2f kWh",id,plan.assignments().get(id),h.productionBySite().get(id));
        }
        int j=0;
        for (var b:h.batteries()) {
            storage.getData().get(j++).getData().add(new XYChart.Data<>(index,b.soc()*100));
            detail("%s   ·   %.1f%%   ·   %,.2f kWh   ·   %s %,.2f kWh",b.siteId(),100*b.soc(),b.after(),
                    b.charge()>0?"φόρτιση":b.discharge()>0?"εκφόρτιση":"αναμονή",b.charge()+b.discharge());
        }
        summary.setText(String.format(EL,"Ώρα %d από 24   ·   Εκπομπές %,.2f kg CO₂   ·   Φόρτιση %,.2f kWh   ·   Εκφόρτιση %,.2f kWh",
                index+1,h.emissionsKg(),h.charge(),h.discharge()));
        if (index==23) {
            stop();
            summary.setText(String.format(EL,"Σύνοψη ημέρας   ·   %,.2f €   ·   %,.2f kg CO₂   ·   Μπλακάουτ %d ώρες   ·   Ακάλυπτη ενέργεια %,.3f kWh   ·   Περικοπή %,.3f kWh",
                    result.operatingCost(),result.emissionsKg(),result.blackoutHours(),result.unmet(),result.curtailed()));
        }
        controls();
    }

    private void detail(String format,Object... args) {
        var line=new Label(String.format(EL,format,args)); line.setWrapText(true); units.getChildren().add(line);
    }
}
