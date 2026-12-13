package medialab.island.model;

public final class DieselUnit {
    private final String id;
    private final Position position;
    private final double pmin;
    private final double pmax;
    private final double fuel;
    private final double co2;
    private final double start;

    public DieselUnit(String id, Position position, double pmin, double pmax,
                      double fuel, double co2, double start) {
        this.id = id;
        this.position = position;
        this.pmin = pmin;
        this.pmax = pmax;
        this.fuel = fuel;
        this.co2 = co2;
        this.start = start;
    }

    public String getId() {
        return id;
    }

    public Position getPosition() {
        return position;
    }

    public double getPmin() {
        return pmin;
    }

    public double getPmax() {
        return pmax;
    }

    public double getFuel() {
        return fuel;
    }

    public double getCo2() {
        return co2;
    }

    public double getStart() {
        return start;
    }

    public String getType() {
        return "DIESEL";
    }
}
