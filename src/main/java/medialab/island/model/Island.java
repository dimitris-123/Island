package medialab.island.model;

import java.util.List;

public final class Island {
    private final String name;
    private final double budget;
    private final Terrain[][] map;
    private final DieselUnit diesel;
    private final List<LoadUnit> loads;
    private final List<Site> sites;

    public Island(String name, double budget, Terrain[][] map, DieselUnit diesel,
                  List<LoadUnit> loads, List<Site> sites) {
        this.name = name;
        this.budget = budget;
        if (map.length == 0 || map[0].length == 0) {
            throw new IllegalArgumentException("Map must have at least one cell");
        }
        this.map = new Terrain[map.length][];
        for (int y = 0; y < map.length; y++) {
            if (map[y].length != map[0].length) {
                throw new IllegalArgumentException("Map rows must have the same width");
            }
            this.map[y] = map[y].clone();
        }
        this.diesel = diesel;
        this.loads = List.copyOf(loads);
        this.sites = List.copyOf(sites);
    }

    public String getName() {
        return name;
    }

    public double getBudget() {
        return budget;
    }

    public DieselUnit getDiesel() {
        return diesel;
    }

    public List<LoadUnit> getLoads() {
        return loads;
    }

    public List<Site> getSites() {
        return sites;
    }

    public int getWidth() {
        return map[0].length;
    }

    public int getHeight() {
        return map.length;
    }

    public Terrain getTerrain(int x, int y) {
        return map[y][x];
    }
}
