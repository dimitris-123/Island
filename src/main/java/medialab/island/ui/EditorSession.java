package medialab.island.ui;

import medialab.island.model.*;
import medialab.island.io.*;
import java.util.*;

/** Edits replace immutable snapshots. Island and plan have independent save points. */
final class EditorSession {
    private Scenario current;
    private Plan plan = new Plan(Map.of());
    private Island savedIsland;
    private Plan savedPlan = plan;

    EditorSession(Scenario scenario) {
        current = scenario;
        savedIsland = scenario.island();
    }

    Scenario scenario() { return current; }
    Island island() { return current.island(); }
    Plan plan() { return plan; }
    boolean islandDirty() { return island() != savedIsland; }
    boolean planDirty() { return !plan.equals(savedPlan); }
    void islandSaved() { savedIsland = island(); }
    void planSaved() { savedPlan = plan; }
    void loadPlan(Plan next) {
        var check = PlanValidator.check(island(), current.catalog(), next);
        if (!check.valid()) throw new IllegalArgumentException(String.join("\n",check.errors()));
        plan = savedPlan = next;
    }

    List<String> problems() {
        var errors = new ArrayList<>(ScenarioValidator.check(current));
        errors.addAll(PlanValidator.check(island(),current.catalog(),plan).errors());
        return errors;
    }

    Set<String> categories() {
        var names = new TreeSet<>(current.days().getFirst().hours().getFirst().loadProfiles().keySet());
        for (var day : current.days()) for (var hour : day.hours()) names.retainAll(hour.loadProfiles().keySet());
        return names;
    }

    static String id(Object item) {
        return switch (item) {
            case Site s -> s.getId();
            case LoadUnit l -> l.getId();
            case DieselUnit d -> d.getId();
            default -> throw new IllegalArgumentException("Άγνωστο στοιχείο.");
        };
    }

    Object at(Position p) {
        var i = island();
        if (i.getDiesel() != null && i.getDiesel().getPosition().equals(p)) return i.getDiesel();
        for (var l : i.getLoads()) if (l.getPosition().equals(p)) return l;
        for (var s : i.getSites()) if (s.getPosition().equals(p)) return s;
        return null;
    }

    private Terrain[][] terrainCopy() {
        var i = island();
        var rows = new Terrain[i.getHeight()][i.getWidth()];
        for (int y=0; y<rows.length; y++)
            for (int x=0; x<rows[y].length; x++) rows[y][x]=i.getTerrain(x,y);
        return rows;
    }

    private void update(Island next) {
        current = new Scenario(current.id(), next, current.catalog(), current.days());
    }

    void terrain(Position p, Terrain terrain) {
        var i = island();
        if (i.getTerrain(p.x(),p.y()) == terrain) return;
        var rows = terrainCopy();
        rows[p.y()][p.x()] = terrain;
        update(new Island(i.getName(),i.getBudget(),rows,i.getDiesel(),i.getLoads(),i.getSites()));
    }

    void settings(String title, double budget) {
        if (title.isBlank()) throw new IllegalArgumentException("Συμπλήρωσε όνομα νησιού.");
        var i = island();
        var next = new Island(title,budget,terrainCopy(),i.getDiesel(),i.getLoads(),i.getSites());
        validateChange(next);
        update(next);
    }

    private void validateChange(Island next) {
        var errors = new ArrayList<>(ScenarioValidator.checkIsland(next));
        errors.removeAll(ScenarioValidator.checkIsland(island()));
        if (!errors.isEmpty()) throw new IllegalArgumentException(String.join("\n",errors));
    }

    private static <T> void replace(List<T> rows, Object old, T next) {
        if (old == null) rows.add(next);
        else if (next == null) rows.remove(old);
        else rows.set(rows.indexOf(old),next);
    }

    void remove(Object item) { change(item,null,null); }

    void put(Object old, Object value, String assignment) {
        if (id(value).isBlank()) throw new IllegalArgumentException("Συμπλήρωσε τον κωδικό.");
        change(old,value,assignment);
    }

    private void change(Object old, Object value, String assignment) {
        var i = island();
        var sites = new ArrayList<>(i.getSites());
        var loads = new ArrayList<>(i.getLoads());
        var diesel = i.getDiesel();
        var assignments = new HashMap<>(plan.assignments());
        Object type = value == null ? old : value;
        if (type instanceof Site) {
            replace(sites,old,(Site)value);
            if (old != null) assignments.remove(id(old));
            if (assignment != null) assignments.put(id(value),assignment);
        } else if (type instanceof LoadUnit) {
            replace(loads,old,(LoadUnit)value);
        } else {
            if (old == null && diesel != null) throw new IllegalArgumentException("Υπάρχει ήδη μονάδα diesel.");
            diesel = (DieselUnit)value;
        }
        var next = new Island(i.getName(),i.getBudget(),terrainCopy(),diesel,loads,sites);
        if (value != null) validateChange(next);
        var nextPlan = new Plan(assignments);
        var check = PlanValidator.check(next,current.catalog(),nextPlan);
        if (!check.valid()) throw new IllegalArgumentException(String.join("\n",check.errors()));
        update(next);
        plan = nextPlan;
    }

    void assign(Site site, String item) {
        var assignments = new HashMap<>(plan.assignments());
        if (item == null) assignments.remove(site.getId());
        else assignments.put(site.getId(),item);
        var next = new Plan(assignments);
        var check = PlanValidator.check(island(),current.catalog(),next);
        if (!check.valid()) throw new IllegalArgumentException(String.join("\n",check.errors()));
        plan = next;
    }
}
