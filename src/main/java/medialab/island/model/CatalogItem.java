package medialab.island.model;

public abstract class CatalogItem {
    private final String id;
    private final String type;
    private final double size;
    private final double capex;
    private final int life;

    protected CatalogItem(String id, String type, double size, double capex, int life) {
        this.id = id;
        this.type = type;
        this.size = size;
        this.capex = capex;
        this.life = life;
    }

    public String getId() {
        return id;
    }

    public String getType() {
        return type;
    }

    public double getSize() {
        return size;
    }

    public double getCapex() {
        return capex;
    }

    public int getLife() {
        return life;
    }
}
