package medialab.island.ui;

import javafx.application.Platform;
import javafx.scene.Scene;
import javafx.scene.chart.LineChart;
import javafx.scene.control.*;
import medialab.island.model.*;
import medialab.island.simulation.Simulator;
import java.util.Map;
import java.util.concurrent.*;

final class PlaybackSearchCheck {
    private static void check(boolean ok, String message) {
        if (!ok) throw new AssertionError(message);
    }

    @SuppressWarnings("unchecked")
    static void playback(TabPane tabs, Scenario scenario) {
        tabs.getSelectionModel().select(1);
        tabs.applyCss();
        tabs.layout();
        var pane = (SimulationPane)tabs.getTabs().get(1).getContent();
        var days = (ComboBox<String>)pane.lookup("#day");
        days.getSelectionModel().selectLast();
        var expected = new Simulator(scenario,new Plan(Map.of())).simulateDay(scenario.days().getLast());
        var play = (Button)pane.lookup("#play");
        var pause = (Button)pane.lookup("#pause");
        var step = (Button)pane.lookup("#step");
        play.fire();
        check(play.isDisabled() && !pause.isDisabled(), "Playing");
        pause.fire();
        check(!step.isDisabled() && pause.isDisabled(), "Paused");
        var chart = (LineChart<Number,Number>)pane.lookup("#hourlyPower");
        for (int hour = 0; hour < 24; hour++) {
            if (hour > 0) step.fire();
            var h = expected.hours().get(hour);
            double[] values = {h.demand(),h.solar(),h.wind(),h.diesel()};
            for (int i = 0; i < values.length; i++) {
                var points = chart.getData().get(i).getData();
                check(points.size() == hour+1 && points.getLast().getYValue().doubleValue() == values[i], "Hour " + hour);
            }
        }
        check(step.isDisabled() && ((Label)pane.lookup("#daySummary")).getText().contains("Σύνοψη ημέρας"), "Last hour");
        ((Button)pane.lookup("#reset")).fire();
        check(chart.getData().getFirst().getData().isEmpty(), "Rewind");
    }

    private static <T> T fx(Callable<T> work) throws Exception {
        var task = new FutureTask<>(work);
        Platform.runLater(task);
        return task.get(10,TimeUnit.SECONDS);
    }

    static void search(Scenario scenario) throws Exception {
        var pane = fx(() -> {
            var content = new OptimizationPane(scenario);
            new Scene(content);
            ((Button)content.lookup("#startSearch")).fire();
            ((Button)content.lookup("#stopSearch")).fire();
            return content;
        });
        try {
            awaitStatus(pane,"Διακόπηκε");
            fx(() -> {
                ((ComboBox<?>)pane.lookup("#method")).getSelectionModel().select(1);
                ((Button)pane.lookup("#startSearch")).fire();
                return null;
            });
            awaitStatus(pane,"Ολοκληρώθηκε");
            fx(() -> {
                var chart = (LineChart<?,?>)pane.lookup("#convergence");
                check(!chart.getData().getFirst().getData().isEmpty(), "Best cost history");
                check(((ProgressBar)pane.lookup("#progress")).getProgress() == 1, "Complete progress");
                return null;
            });
        } finally { fx(() -> { pane.close(); return null; }); }
    }

    private static void awaitStatus(OptimizationPane pane,String expected) throws Exception {
        long deadline = System.nanoTime()+TimeUnit.SECONDS.toNanos(30);
        while (fx(pane::running) && System.nanoTime()<deadline) Thread.sleep(25);
        String text = fx(() -> ((Label)pane.lookup("#searchStatus")).getText());
        check(text.contains(expected), "Search status: " + text);
    }
}
