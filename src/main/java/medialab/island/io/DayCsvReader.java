package medialab.island.io;

import medialab.island.model.HourlyInput;

import java.io.IOException;
import java.math.BigDecimal;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;

final class DayCsvReader {
    private DayCsvReader() {
    }

    static List<HourlyInput> read(Path file, List<String> categories) throws IOException {
        List<String> lines;
        try {
            lines = Files.readAllLines(file, StandardCharsets.UTF_8);
        } catch (IOException ex) {
            throw new IOException(file + " $: cannot read CSV: " + ex.getMessage(), ex);
        }
        if (lines.isEmpty()) {
            throw new IOException(file + " header: missing header");
        }
        String[] header = lines.getFirst().replaceFirst("^\\uFEFF", "").split(",", -1);
        var required = new LinkedHashSet<>(List.of("hour", "solar", "wind_ms"));
        required.addAll(categories);
        Map<String, Integer> columns = new HashMap<>();
        for (int i = 0; i < header.length; i++) {
            String name = header[i].strip();
            if (required.contains(name) && columns.put(name, i) != null) {
                throw new IOException(file + " header." + name + ": duplicate column");
            }
        }
        for (String name : required) {
            if (!columns.containsKey(name)) {
                throw new IOException(file + " header." + name + ": missing required column");
            }
        }
        if (lines.size() != 25) {
            throw new IOException(file + " rows: expected 24 hourly rows, found " + (lines.size() - 1));
        }
        List<HourlyInput> hours = new ArrayList<>();
        for (int hour = 0; hour < 24; hour++) {
            String location = file + " line " + (hour + 2);
            String[] fields = lines.get(hour + 1).split(",", -1);
            if (fields.length != header.length) {
                throw new IOException(location + ": expected " + header.length + " columns");
            }
            try {
                if (Integer.parseInt(fields[columns.get("hour")].strip()) != hour) {
                    throw new IOException(location + ".hour: expected hour " + hour);
                }
            } catch (NumberFormatException ex) {
                throw new IOException(location + ".hour: expected integer hour " + hour, ex);
            }
            BigDecimal solar = number(fields, columns, "solar", location);
            if (solar.compareTo(BigDecimal.ONE) > 0) {
                throw new IOException(location + ".solar: expected value between 0 and 1");
            }
            double wind = number(fields, columns, "wind_ms", location).doubleValue();
            Map<String, Double> loads = new HashMap<>();
            for (String category : categories) {
                loads.put(category, number(fields, columns, category, location).doubleValue());
            }
            hours.add(new HourlyInput(hour, solar.doubleValue(), wind, loads));
        }
        return hours;
    }

    private static BigDecimal number(String[] fields, Map<String, Integer> columns, String name,
                                 String location) throws IOException {
        try {
            BigDecimal decimal = new BigDecimal(fields[columns.get(name)].strip());
            double value = decimal.doubleValue();
            if (decimal.signum() < 0 || !Double.isFinite(value) || (value == 0 && decimal.signum() != 0)) {
                throw new IOException(location + "." + name + ": expected finite non-negative value");
            }
            return decimal;
        } catch (NumberFormatException ex) {
            throw new IOException(location + "." + name + ": expected finite decimal number", ex);
        }
    }
}
