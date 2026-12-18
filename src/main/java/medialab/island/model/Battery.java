package medialab.island.model;

public final class Battery extends CatalogItem {
    private final double pmax;
    private final double eff;
    private final double socMin;
    private final double socMax;

    public Battery(String id, double size, double capex, int life,
                double pmax, double eff, double socMin, double socMax) {
        super(id, "BATTERY", size, capex, life);
        this.pmax = pmax;
        this.eff = eff;
        this.socMin = socMin;
        this.socMax = socMax;
    }

    public double getPmax() {
        return pmax;
    }

    public double getEff() {
        return eff;
    }

    public double getSocMin() {
        return socMin;
    }

    public double getSocMax() {
        return socMax;
    }
}
