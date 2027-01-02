package medialab.island.ui;

import java.util.*;
import javafx.scene.chart.*;
import javafx.scene.layout.*;
import javafx.scene.control.Label;
import javafx.geometry.Pos;
import javafx.util.StringConverter;

/** Κοινή εμφάνιση γραφημάτων και χρωματική αντιστοίχιση του υπομνήματος. */
final class Plots {
    static final String[] COLORS={"#174766","#d9840c","#008574","#be4b41","#8059b5","#3579cf","#c44389","#658512"};
    private Plots() {}

    static LineChart<Number,Number> chart(boolean hourly) {
        NumberAxis x=hourly?new NumberAxis(0,23,2):new NumberAxis();
        NumberAxis y=new NumberAxis();
        x.setMinorTickVisible(false); y.setMinorTickVisible(false);
        y.setForceZeroInRange(hourly);
        y.setTickLabelFormatter(new StringConverter<>() {
            @Override public String toString(Number n) {
                return String.format(Locale.forLanguageTag("el-GR"),"%,.2f",n).replaceFirst(",00$","");
            }
            @Override public Number fromString(String s) { return Double.valueOf(s); }
        });
        var chart=new LineChart<Number,Number>(x,y);
        chart.setAnimated(false); chart.setCreateSymbols(false);
        chart.setLegendVisible(false); chart.setMinSize(140,90);
        chart.setPrefHeight(185); chart.setVerticalGridLinesVisible(false);
        VBox.setVgrow(chart,Priority.ALWAYS);
        return chart;
    }
    static XYChart.Series<Number,Number> add(LineChart<Number,Number> chart,FlowPane legend,String text,int color) {
        var series=new XYChart.Series<Number,Number>();
        series.setName(text); chart.getData().add(series);
        String hex=COLORS[color%COLORS.length];
        series.getNode().setStyle("-fx-stroke:"+hex+";-fx-stroke-width:2.5;");
        if (legend!=null) {
            var key=new Label("●  "+text);
            key.setStyle("-fx-font-size:12px;-fx-text-fill:"+hex+";-fx-font-weight:bold;");
            legend.getChildren().add(key); legend.setAlignment(Pos.CENTER_LEFT);
        }
        return series;
    }
}
