package medialab.island.model;

import java.util.List;

/** A representative day, identified by its CSV filename and weighted in days per year. */
public record DayProfile(String filename, int weight, List<HourlyInput> hours) {
    public DayProfile {
        hours = List.copyOf(hours);
        if (hours.size() != 24) {
            throw new IllegalArgumentException("A day must contain 24 hours");
        }
        for (int hour = 0; hour < hours.size(); hour++) {
            if (hours.get(hour).hour() != hour) {
                throw new IllegalArgumentException("Expected hour " + hour);
            }
        }
    }
}
