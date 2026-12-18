package medialab.island.model;

import java.util.List;

public record Scenario(String id, Island island, Catalog catalog, List<DayProfile> days) {
    public Scenario {
        days = List.copyOf(days);
    }
}
