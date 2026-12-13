package medialab.island.model;

public final class LoadUnit {
    private final String id;
    private final Position position;
    private final String category;
    private final double scale;

    public LoadUnit(String id, Position position, String category, double scale) {
        this.id = id;
        this.position = position;
        this.category = category;
        this.scale = scale;
    }

    public String getId() {
        return id;
    }

    public Position getPosition() {
        return position;
    }

    public String getCategory() {
        return category;
    }

    public double getScale() {
        return scale;
    }

    public String getType() {
        return "LOAD";
    }
}
