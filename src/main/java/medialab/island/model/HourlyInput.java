package medialab.island.model;

import java.util.Map;

public record HourlyInput(int hour, double solar, double windMs, Map<String, Double> loadProfiles) {
    public HourlyInput {
        loadProfiles = Map.copyOf(loadProfiles);
    }
}
