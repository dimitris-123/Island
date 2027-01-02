package medialab.island.ui;

import java.util.*;
import javafx.animation.*;
import javafx.geometry.*;
import javafx.scene.chart.*;
import javafx.scene.control.*;
import javafx.scene.layout.*;
import javafx.util.Duration;
import medialab.island.io.ResultStore;
import medialab.island.model.Scenario;
import medialab.island.optimization.SearchJob;

/** Η JavaFX διαβάζει αμετάβλητα στιγμιότυπα το πολύ δέκα φορές ανά δευτερόλεπτο. */
final class OptimizationPane extends VBox {
    private final ComboBox<String> method=new ComboBox<>();
    private final ComboBox<Integer> workers=new ComboBox<>();
    private final Button start=new Button("Έναρξη αναζήτησης"),stop=new Button("Διακοπή");
    private final Label status=new Label(),count=new Label(),best=new Label(),elapsed=new Label();
    private final ProgressBar progress=new ProgressBar(0);
    private final LineChart<Number,Number> chart=Plots.chart(false);
    private final Timeline poll=new Timeline(new KeyFrame(Duration.millis(100),e -> update()));
    private final Scenario scenario;
    private SearchJob job;
    private long started;
    private XYChart.Series<Number,Number> series;

    OptimizationPane(Scenario scenario) {
        this.scenario=scenario;
        setPadding(new Insets(14)); setSpacing(12);
        method.getItems().addAll("Εξαντλητική με κλάδεμα","Ευρετική με τοπική αναζήτηση");
        method.getSelectionModel().selectFirst(); method.setId("method");
        for (int i=1;i<=32;i++) workers.getItems().add(i);
        workers.setValue(Math.min(4,Runtime.getRuntime().availableProcessors())); workers.setId("workers");
        start.getStyleClass().add("primary"); start.setId("startSearch"); stop.setId("stopSearch");
        stop.getStyleClass().add("danger"); stop.setDisable(true);
        var tools=new HBox(10,method,new Label("Νήματα"),workers,start,stop);
        tools.setAlignment(Pos.CENTER_LEFT);
        var info=new HBox(24,count,best,elapsed);
        for (var label:List.of(count,best,elapsed)) label.getStyleClass().add("heading");
        progress.setMaxWidth(Double.MAX_VALUE); progress.setId("progress");
        status.setId("searchStatus"); status.setWrapText(true);
        status.setText("Επίλεξε μέθοδο και αριθμό νημάτων αξιολόγησης.");
        chart.getXAxis().setLabel("Πλήθος αξιολογημένων σχεδίων · από την πρώτη αποδεκτή λύση");
        ((NumberAxis)chart.getXAxis()).setForceZeroInRange(false);
        chart.getYAxis().setLabel("Καλύτερο ετήσιο κόστος (€)");
        chart.setId("convergence");
        var heading=new Label("Εξέλιξη καλύτερου αποδεκτού σχεδίου");
        heading.getStyleClass().add("heading");
        var card=new VBox(10,heading,info,chart); card.getStyleClass().add("panel");
        VBox.setVgrow(card,Priority.ALWAYS);
        getChildren().addAll(tools,progress,status,card);
        poll.setCycleCount(Animation.INDEFINITE);
        start.setOnAction(e -> launch());
        stop.setOnAction(e -> { stop.setDisable(true); job.cancel(); status.setText("Διακοπή σε εξέλιξη…"); });
    }

    boolean running() { return start.isDisabled(); }
    void close() { poll.stop(); if (job!=null) job.cancel(); }
    private ResultStore.Method selected() {
        return method.getSelectionModel().getSelectedIndex()==0?ResultStore.Method.EXHAUSTIVE:ResultStore.Method.HEURISTIC;
    }
    private void busy(boolean value) {
        method.setDisable(value); workers.setDisable(value); start.setDisable(value); stop.setDisable(!value);
    }
    private void launch() {
        busy(true);
        chart.getData().clear(); series=Plots.add(chart,null,"Ελάχιστο Κ",2);
        started=System.nanoTime();
        job=new SearchJob(scenario,selected(),workers.getValue());
        Thread thread=new Thread(job,"island-coordinator");
        thread.setDaemon(true);
        update(); thread.start(); poll.playFromStart();
    }
    private void update() {
        var s=job.snapshot();
        elapsed.setText(String.format(Locale.forLanguageTag("el-GR"),"%.2f s",(System.nanoTime()-started)/1e9));
        count.setText("Αξιολογήσεις "+s.evaluated()+"   ·   Αποδεκτά "+s.accepted());
        best.setText(s.rows().isEmpty()?"Κ —":String.format(Locale.forLanguageTag("el-GR"),"Κ %,.2f €",s.rows().getFirst().annualCost()));
        progress.setProgress(s.fraction());
        var points=series.getData();
        points.clear();
        chart.setCreateSymbols(s.points().size()==1 && s.points().getFirst().evaluated()==s.evaluated());
        var axis=(NumberAxis)chart.getXAxis();
        if (!s.points().isEmpty()) {
            long first=s.points().getFirst().evaluated();
            long span=Math.max(1,s.evaluated()-first);
            double step=Math.max(1,Math.ceil(span/8.0));
            axis.setAutoRanging(false);
            axis.setLowerBound(first); axis.setUpperBound(first+step*8);
            axis.setTickUnit(step);
        } else {
            axis.setAutoRanging(true);
        }
        double last=Double.NaN;
        for (var p:s.points()) {
            if (Double.isFinite(last)) points.add(new XYChart.Data<>(p.evaluated(),last));
            points.add(new XYChart.Data<>(p.evaluated(),p.cost()));
            last=p.cost();
        }
        if (Double.isFinite(last)) points.add(new XYChart.Data<>(s.evaluated(),last));
        String stats=s.total()!=null?"Συνδυασμοί "+s.total()+"   ·   Εκτός προϋπολογισμού "+s.skipped()
                :selected()==ResultStore.Method.HEURISTIC?"Τοπική αναζήτηση με όριο 5.000 αξιολογήσεις":"Προετοιμασία";
        if (s.state()==SearchJob.State.READY || s.state()==SearchJob.State.RUNNING || s.state()==SearchJob.State.STOPPING) {
            status.setText(s.state()==SearchJob.State.STOPPING?"Διακοπή σε εξέλιξη…":stats);
            return;
        }
        poll.stop(); busy(false);
        if (s.state()==SearchJob.State.FAILED) { progress.setProgress(0); status.setText("Αποτυχία · "+s.error()); return; }
        if (s.state()==SearchJob.State.CANCELLED) {
            if (s.fraction()<0) progress.setProgress(0);
            status.setText("Διακόπηκε · μερικά αποτελέσματα.   ·   "+stats);
            return;
        }
        status.setText((s.limitReached()?"Συμπληρώθηκε το όριο":"Ολοκληρώθηκε")+"   ·   "+stats+
                (s.rows().isEmpty()?"   ·   Δεν βρέθηκε αποδεκτό σχέδιο.":""));

    }
}
