package medialab.island.model;

import java.util.List;

import static medialab.island.model.Terrain.*;

public class IslandModelCheck {
    public static void main(String[] args) {
        checkSymbol(SEA, '~');
        checkSymbol(LAND, '.');
        checkSymbol(MOUNTAIN, '^');
        checkSymbol(SETTLEMENT, 'H');

        Terrain[][] map = {
                {SEA, LAND, MOUNTAIN},
                {SETTLEMENT, LAND, SEA},
                {LAND, MOUNTAIN, LAND}
        };
        DieselUnit diesel = new DieselUnit("generator-west", new Position(1, 0),
                12, 85, 0.4, 0.7, 9);
        LoadUnit load = new LoadUnit("pump-east", new Position(0, 1), "waterworks", 0.27);
        Site ridge = new Site("ridge", new Position(2, 0), List.of("WIND"));
        Site field = new Site("field", new Position(1, 1), List.of("PV", "BATTERY"));
        Island island = new Island("Test island", 7350.5, map, diesel,
                List.of(load), List.of(ridge, field));

        check(island.getName().equals("Test island") && island.getBudget() == 7350.5, "Island fields");
        check(island.getWidth() == 3 && island.getHeight() == 3, "Square dimensions");
        check(island.getTerrain(2, 0) == MOUNTAIN && island.getTerrain(0, 2) == LAND, "Cell coordinates");
        check(island.getDiesel() == diesel && island.getLoads().equals(List.of(load)), "Island units");
        check(diesel.getId().equals("generator-west") && diesel.getType().equals("DIESEL")
                && diesel.getPosition().x() == 1 && diesel.getPosition().y() == 0, "Diesel identity");
        check(diesel.getPmin() == 12 && diesel.getPmax() == 85 && diesel.getFuel() == 0.4
                && diesel.getCo2() == 0.7 && diesel.getStart() == 9, "Diesel parameters");
        check(load.getId().equals("pump-east") && load.getType().equals("LOAD")
                && load.getPosition().equals(new Position(0, 1)) && load.getCategory().equals("waterworks")
                && load.getScale() == 0.27, "Load fields");
        check(island.getSites().equals(List.of(ridge, field)), "Site order");
        check(field.getId().equals("field") && field.getPosition().equals(new Position(1, 1))
                && field.getAllowed().equals(List.of("PV", "BATTERY")), "Site fields");

        Terrain[][] rectangle = {map[0], map[1]};
        Island narrow = new Island("Rectangle", 100, rectangle, diesel, List.of(load), List.of(ridge));
        check(narrow.getWidth() == 3 && narrow.getHeight() == 2, "Rectangular dimensions");
        check(narrow.getTerrain(2, 0) == MOUNTAIN && narrow.getTerrain(2, 1) == SEA, "Rightmost column");
        System.out.println("Island model check passed");
    }

    private static void checkSymbol(Terrain terrain, char symbol) {
        check(terrain.getSymbol() == symbol && Terrain.fromSymbol(symbol) == terrain, "Terrain " + symbol);
    }

    private static void check(boolean condition, String description) {
        if (!condition) {
            throw new AssertionError(description);
        }
    }
}
