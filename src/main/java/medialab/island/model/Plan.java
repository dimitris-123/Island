package medialab.island.model;

import java.util.Map;

/** An absent site ID represents an empty site. */
public record Plan(Map<String, String> assignments) {
    public Plan {
        assignments = Map.copyOf(assignments);
    }
}
