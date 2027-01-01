package medialab.island.ui;

import java.util.*;
import java.util.function.Supplier;
import javafx.event.ActionEvent;
import javafx.geometry.Insets;
import javafx.scene.Node;
import javafx.scene.control.*;
import javafx.scene.layout.*;
import javafx.stage.Window;
import medialab.island.model.*;

/** Οι έλεγχοι εκτελούνται πριν κλείσει η φόρμα, χωρίς απώλεια των πεδίων. */
final class Forms {
    private final Dialog<ButtonType> dialog=new Dialog<>();
    private final GridPane grid=new GridPane();
    private final Label error=new Label();
    private final ButtonType apply=new ButtonType("Εφαρμογή",ButtonBar.ButtonData.OK_DONE);
    private int line;

    Forms(Window owner,String title) {
        dialog.initOwner(owner);
        dialog.setTitle(title);
        dialog.setHeaderText(title);
        grid.setHgap(16); grid.setVgap(10);
        grid.setPadding(new Insets(8));
        error.setWrapText(true); error.setMaxWidth(420); error.setStyle("-fx-text-fill:#B12236;");
        var body=new VBox(8,grid,error);
        var scroll=new ScrollPane(body);
        scroll.setFitToWidth(true); scroll.setPrefViewportWidth(452);
        scroll.setStyle("-fx-background-color:transparent;-fx-background:white;");
        dialog.getDialogPane().setContent(scroll);
        dialog.getDialogPane().getButtonTypes().addAll(apply,new ButtonType("Ακύρωση",ButtonBar.ButtonData.CANCEL_CLOSE));
        dialog.setResizable(true);
    }

    private void add(String caption,Node value) {
        Label label=new Label(caption);
        label.setLabelFor(value);
        grid.addRow(line++,label,value);
    }
    private TextField field(String label,Object value) {
        TextField input=new TextField(String.valueOf(value));
        input.setPrefColumnCount(18);
        add(label,input);
        return input;
    }
    private static double number(TextField field) {
        try {
            double v=Double.parseDouble(field.getText().strip().replace(',','.'));
            if (Double.isFinite(v)) return v;
        } catch (NumberFormatException ignored) {}
        field.requestFocus();
        throw new IllegalArgumentException("Δώσε πεπερασμένο αριθμό χωρίς διαχωριστικά χιλιάδων.");
    }
    private static int integer(TextField f) {
        try { return Integer.parseInt(f.getText().strip()); }
        catch (NumberFormatException e) { f.requestFocus(); throw new IllegalArgumentException("Χρειάζεται ακέραιος αριθμός."); }
    }
    private boolean show(Runnable commit) {
        var pane=dialog.getDialogPane();
        ((ScrollPane)pane.getContent()).setPrefViewportHeight(Math.min(410,line*41+78));
        pane.lookupButton(apply).addEventFilter(ActionEvent.ACTION,e -> {
            try { commit.run(); }
            catch (IllegalArgumentException ex) {
                error.setText(ex.getMessage());
                ((ScrollPane)pane.getContent()).setVvalue(1);
                e.consume();
            }
        });
        return dialog.showAndWait().orElse(null)==apply;
    }

    boolean settings(EditorSession session) {
        var title=field("Όνομα νησιού",session.island().getName());
        var budget=field("Προϋπολογισμός (€)",session.island().getBudget());
        return show(() -> session.settings(title.getText().strip(),number(budget)));
    }

    boolean element(EditorSession session,Object old,String type,int x,int y) {
        var id=field("Κωδικός",old==null?"":EditorSession.id(old));
        var col=field("Στήλη x",x);
        var row=field("Γραμμή y",y);
        Supplier<String> key=() -> id.getText().strip();
        if (type.equals("DIESEL")) {
            var d=old instanceof DieselUnit gen?gen:new DieselUnit("",new Position(x,y),0,500,0.3,0.75,30);
            var min=field("Ελάχιστη ισχύς (kW)",d.getPmin());
            var max=field("Μέγιστη ισχύς (kW)",d.getPmax());
            var fuel=field("Καύσιμο (€/kWh)",d.getFuel());
            var co2=field("CO₂ (kg/kWh)",d.getCo2());
            var start=field("Εκκίνηση (€)",d.getStart());
            return show(() -> session.put(old,new DieselUnit(key.get(),new Position(integer(col),integer(row)),
                    number(min),number(max),number(fuel),number(co2),number(start)),null));
        }
        if (type.equals("LOAD")) {
            ComboBox<String> category=new ComboBox<>();
            category.getItems().addAll(session.categories());
            category.getSelectionModel().selectFirst();
            if (old instanceof LoadUnit l) category.setValue(l.getCategory());
            add("Προφίλ ζήτησης",category);
            var scale=field("Κλίμακα",old instanceof LoadUnit l?l.getScale():1.0);
            return show(() -> {
                if (category.getValue()==null) throw new IllegalArgumentException("Λείπει κοινή κατηγορία από τις ημέρες.");
                session.put(old,new LoadUnit(key.get(),new Position(integer(col),integer(row)),category.getValue(),number(scale)),null);
            });
        }
        Map<String,CheckBox> boxes=new LinkedHashMap<>();
        VBox allowed=new VBox(8);
        for (var t:List.of("PV","WIND","BATTERY")) {
            var check=new CheckBox(switch(t) {
                case "PV" -> "PV · Φωτοβολταϊκά"; case "WIND" -> "WIND · Αιολικά"; default -> "BATTERY · Μπαταρίες";
            });
            check.setSelected(old instanceof Site s && s.getAllowed().contains(t));
            allowed.getChildren().add(check); boxes.put(t,check);
        }
        add("Επιτρεπτοί τύποι",allowed);
        return show(() -> {
            var set=new ArrayList<String>();
            boxes.forEach((t,box) -> { if (box.isSelected()) set.add(t); });
            session.put(old,new Site(key.get(),new Position(integer(col),integer(row)),set),
                    old==null?null:session.plan().assignments().get(EditorSession.id(old)));
        });
    }
}
