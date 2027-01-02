package medialab.island.ui;

import java.util.*;
import java.util.function.BiConsumer;
import javafx.geometry.VPos;
import javafx.scene.canvas.*;
import javafx.scene.control.Tooltip;
import javafx.scene.layout.Region;
import javafx.scene.paint.Color;
import javafx.scene.text.*;
import medialab.island.model.*;


/** Ο καμβάς παραμένει στο μέγεθος του παραθύρου. Η επιλογή κελιού χρησιμοποιεί την ίδια κλίμακα. */
final class IslandMap extends Region {
    static final String[] NAMES={"Θάλασσα","Ξηρά","Βουνό","Οικισμός"};
    static final String[] COLORS={"#B9E4EF","#CBE4AF","#A8B9A6","#FFE1AD"};
    static final String SYMBOLS="~.^H";
    private final Canvas canvas=new Canvas();
    private final Tooltip tip=new Tooltip();
    private medialab.island.simulation.HourResult hour;
    void flow(medialab.island.simulation.HourResult value) { hour=value; paint(); }
    private Scenario scenario;
    private Plan plan;
    private List<String> problems = List.of();
    private final Map<Position, String> occupants = new HashMap<>();
    private double size,left,top;
    private int sx,sy;

    private static Color c(String color) { return Color.web(color); }

    IslandMap(BiConsumer<Integer,Integer> select) {
        setMinSize(320,260);
        setPrefSize(760,560);
        getChildren().add(canvas);
        canvas.setId("map");
        Tooltip.install(canvas,tip);
        tip.setShowDelay(javafx.util.Duration.millis(200));
        canvas.setOnMouseClicked(e -> {
            int x=col(e.getX()),y=row(e.getY());
            if (inside(x,y)) select.accept(x,y);
        });
        canvas.setOnMouseMoved(e -> {
            int x=col(e.getX()),y=row(e.getY());
            if (!inside(x,y)) { tip.hide(); tip.setText(""); return; }
            tip.setText(description(x,y));
        });
    }
    private int col(double x) { return (int)Math.floor((x-left)/size); }
    private int row(double y) { return (int)Math.floor((y-top)/size); }
    private boolean inside(int x,int y) {
        return scenario!=null && x>=0 && y>=0 && x<scenario.island().getWidth() && y<scenario.island().getHeight();
    }

    void display(Scenario current, Plan selectedPlan, List<String> errors) {
        problems = errors;
        scenario=current; plan=selectedPlan; sx=0; sy=0;
        occupants.clear();
        var island = current.island();
        if (island.getDiesel() != null)
            occupants.put(island.getDiesel().getPosition(), "Diesel · " + island.getDiesel().getId());
        for (var load : island.getLoads()) occupants.put(load.getPosition(), "Φορτίο · " + load.getId());
        for (var site : island.getSites()) occupants.put(site.getPosition(), "Θέση " + site.getId() + " · " + plan.assignments().getOrDefault(site.getId(), "κενή"));
        paint();
    }

    String description(int x, int y) {
        char terrain = scenario.island().getTerrain(x,y).getSymbol();
        return "(" + x + ", " + y + ")   " + NAMES[SYMBOLS.indexOf(terrain)] + "   " + occupants.getOrDefault(new Position(x,y), "");
    }

    void select(int x, int y) { sx=x; sy=y; paint(); }

    @Override protected void layoutChildren() {
        canvas.setWidth(getWidth()); canvas.setHeight(getHeight()); paint();
    }
    private void paint() {
        double w=canvas.getWidth(),h=canvas.getHeight();
        var g=canvas.getGraphicsContext2D();
        g.clearRect(0,0,w,h);
        if (scenario==null || w<40 || h<40) return;
        Island island=scenario.island();
        int cols=island.getWidth(),rows=island.getHeight();
        size=Math.min((w-38)/cols,(h-34)/rows);
        left=(w-size*cols)/2+10; top=(h-size*rows)/2+9;
        g.setTextAlign(TextAlignment.CENTER); g.setTextBaseline(VPos.CENTER);
        g.setFont(Font.font(11)); g.setFill(c("#567184"));
        int tick=Math.max(1,(int)Math.ceil(21/size));
        for (int x=0;x<cols;x+=tick) g.fillText(""+x,left+(x+.5)*size,top-12);
        for (int y=0;y<rows;y+=tick) g.fillText(""+y,left-15,top+(y+.5)*size);
        for (int y=0;y<rows;y++) for (int x=0;x<cols;x++) {
            double px=left+x*size,py=top+y*size;
            char ch=island.getTerrain(x,y).getSymbol();
            g.setFill(c(COLORS[SYMBOLS.indexOf(ch)])); g.fillRect(px,py,size+.3,size+.3);
            g.setStroke(c("#ffffff88")); g.setLineWidth(.85); g.strokeRect(px,py,size,size);
            g.save(); g.translate(px,py); g.scale(size/32,size/32);
            if (ch=='^') {
                g.setFill(c("#637F72")); g.fillPolygon(new double[]{4,16,28},new double[]{24,6,24},3);
                g.setFill(c("#F5FAF3")); g.fillPolygon(new double[]{11,16,21},new double[]{14,6,14},3);
            } else if (ch=='H') {
                g.setFill(c("#CC8A44")); g.fillRect(9,14,14,11); g.fillPolygon(new double[]{5,16,27},new double[]{15,6,15},3);
            } else if (ch=='~' && (x*7+y*3)%11==0) {
                g.setStroke(c("#83C3D7")); g.setLineWidth(1.4); g.beginPath(); g.moveTo(6,16);
                g.bezierCurveTo(13,9,19,23,26,16); g.stroke();
            }
            g.restore();
        }
        if (hour != null) drawFlows(g,island);
        var diesel = island.getDiesel();
        if (diesel != null) marker(g, diesel.getId(), diesel.getPosition(), "DIESEL");
        for (var load : island.getLoads()) marker(g, load.getId(), load.getPosition(), "LOAD");
        for (var site : island.getSites()) marker(g, site.getId(), site.getPosition(), "SITE");
        if (inside(sx,sy)) {
            g.setLineWidth(2.5); g.setStroke(c("#102F49"));
            g.strokeRect(left+sx*size-1,top+sy*size-1,size+2,size+2);
        }
    }

    // Το κοινό σημείο αντιπροσωπεύει τον ζυγό του νησιού και όχι φυσικές γραμμές δικτύου.
    private void drawFlows(GraphicsContext g,Island island) {
        double cx=left+size*island.getWidth()/2,cy=top+size*island.getHeight()/2;
        for (var load : island.getLoads())
            if (hour.loadById().get(load.getId()) > 0) arrow(g,load.getPosition(),cx,cy,false,"#943B19");
        if (hour.diesel() > 0) arrow(g,island.getDiesel().getPosition(),cx,cy,true,"#37465E");
        for (var site:island.getSites()) {
            if (hour.productionBySite().getOrDefault(site.getId(),0.0)>0) arrow(g,site.getPosition(),cx,cy,true,"#00796B");
            for (var b:hour.batteries()) if (b.siteId().equals(site.getId()) && (b.charge()>0||b.discharge()>0))
                arrow(g,site.getPosition(),cx,cy,b.discharge()>0,"#7349AC");
        }
        g.setFill(Color.WHITE); g.fillOval(cx-6,cy-6,12,12);
        g.setFill(c(hour.unmet()>0?"#D42A3A":"#113747")); g.fillOval(cx-4,cy-4,8,8);
    }

    private void arrow(GraphicsContext g,Position position,double cx,double cy,boolean supply,String color) {
        double px=left+(position.x()+.5)*size,py=top+(position.y()+.5)*size;
        double dx=cx-px,dy=cy-py,length=Math.hypot(dx,dy);
        if (length<1) return;
        g.setStroke(Color.WHITE); g.setLineWidth(4); g.strokeLine(px,py,cx,cy);
        g.setStroke(c(color)); g.setLineWidth(2.4); g.strokeLine(px,py,cx,cy);
        g.save(); g.translate(px+.62*dx,py+.62*dy);
        g.rotate(Math.toDegrees(Math.atan2(dy,dx))+(supply?0:180));
        g.setFill(c(color)); g.fillPolygon(new double[]{-5,6,-5},new double[]{-5,0,5},3);
        g.restore();
    }

    private void marker(GraphicsContext g, String id, Position position, String type) {
        int x=position.x(), y=position.y();
        String item=plan.assignments().get(id);
        g.save(); g.translate(left+x*size,top+y*size); g.scale(size/32,size/32);
        g.setFill(c("#FFFFFF")); g.setStroke(c("#FFFFFF")); g.setLineWidth(1.7);
        if (type.equals("DIESEL")) {
            g.setFill(c("#34485D")); g.fillRoundRect(2,2,28,28,7,7);
            g.setFill(c("#FFD85C")); g.fillPolygon(new double[]{16,10,15,14,22,17,19},new double[]{4,13,13,19,10,10,4},7);
        } else if (type.equals("LOAD")) {
            g.setFill(c("#AB4B27")); g.fillRoundRect(2,2,28,28,7,7);
            g.strokePolyline(new double[]{8,16,24},new double[]{12,5,12},3);
            g.strokeRect(11,11,10,6); g.strokeLine(16,14,16,17);
        } else {
            g.setFill(c(item==null?"#FFFFFF":"#00766F")); g.fillOval(1,1,30,30);
            g.setStroke(c("#00766F")); g.strokeOval(1,1,30,30);
            if (item==null) {
                g.strokeLine(11,11,21,11); g.strokeLine(16,6,16,16);
            } else {
                g.setFill(c("#FFFFFF")); g.setFont(Font.font("System",FontWeight.BOLD,8));
                g.fillText(scenario.catalog().findById(item).orElseThrow().getType(),16,11,21);
            }
        }
        g.setFill(c(type.equals("SITE") && item==null?"#00635C":"#FFFFFF"));
        g.setFont(Font.font("System",FontWeight.BOLD,9)); g.fillText(id,16,22,21);
        if (problems.stream().anyMatch(error -> error.contains("[" + id + "]"))) {
            g.setStroke(c("#C31C37")); g.setLineWidth(3); g.strokeRect(2,2,28,28);
        }
        g.restore();
    }
}
