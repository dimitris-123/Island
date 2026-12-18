package medialab.island.model;

public final class Wind extends CatalogItem {
    private final double cutin;
    private final double rated;
    private final double cutout;

    public Wind(String id, double size, double capex, int life,
                double cutin, double rated, double cutout) {
        super(id, "WIND", size, capex, life);
        this.cutin = cutin;
        this.rated = rated;
        this.cutout = cutout;
    }

    public double getCutin() {
        return cutin;
    }

    public double getRated() {
        return rated;
    }

    public double getCutout() {
        return cutout;
    }
}
