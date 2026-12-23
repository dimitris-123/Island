package medialab.island.simulation;

import medialab.island.model.Battery;

/** One instance per installed battery per representative day. Energy is measured in kWh. */
public final class BatteryState {
    private final Battery spec;
    private final String siteId;
    private final double minimum;
    private final double maximum;
    private double stored;
    private int hour = -1;
    // Signed grid-side energy for this hour: positive for charge, negative for discharge.
    private double flow;

    public BatteryState(Battery spec) {
        this(null, spec);
    }

    BatteryState(String siteId, Battery spec) {
        this.siteId = siteId;
        this.spec = spec;
        minimum = spec.getSocMin() * spec.getSize();
        maximum = spec.getSocMax() * spec.getSize();
        stored = Math.clamp(0.5, spec.getSocMin(), spec.getSocMax()) * spec.getSize();
    }

    public double stored() {
        return stored;
    }

    double available() {
        return Math.min(spec.getPmax(), stored - minimum);
    }

    BatteryFlow apply(int hour, double remaining) {
        double before = stored;
        double input = remaining < 0 ? charge(hour, -remaining) : 0;
        double output = remaining > 0 ? discharge(hour, remaining) : 0;
        return new BatteryFlow(siteId, before, input, output, stored, spec.getSize());
    }

    public double charge(int hour, double requested) {
        begin(hour, requested);
        if (flow < 0) return 0;
        double input = Math.min(requested, Math.min(spec.getPmax() - flow, (maximum - stored) / spec.getEff()));
        stored = Math.min(maximum, stored + input * spec.getEff());
        flow += input;
        return input;
    }

    public double discharge(int hour, double requested) {
        begin(hour, requested);
        if (flow > 0) return 0;
        double output = Math.min(requested, Math.min(spec.getPmax() + flow, stored - minimum));
        stored = Math.max(minimum, stored - output);
        flow -= output;
        return output;
    }

    private void begin(int nextHour, double requested) {
        if (nextHour < 0 || nextHour >= 24 || nextHour < hour || !Double.isFinite(requested) || requested < 0) {
            throw new IllegalArgumentException("Expected a chronological hour and finite non-negative energy");
        }
        if (nextHour != hour) {
            hour = nextHour;
            flow = 0;
        }
    }
}
