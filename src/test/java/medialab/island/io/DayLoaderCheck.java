package medialab.island.io;

import medialab.island.model.*;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;

public class DayLoaderCheck {
    public static void main(String[] args) throws IOException {
        Path days = Files.createTempDirectory(Path.of("target"), "synthetic-days-");
        Path weights = days.resolve("weights.json");
        Path first = days.resolve("first.csv");
        Path second = days.resolve("second.csv");
        Path extra = days.resolve("unused.csv");
        var mill = new LoadUnit("test-mill", new Position(0, 0), "μύλος", 1);
        var port = new LoadUnit("test-port", new Position(1, 0), "port", 1);
        var diesel = new DieselUnit("test-gen", new Position(2, 0), 1, 10, 1, 1, 1);
        var island = new Island("Synthetic", 100, new Terrain[][]{
                {Terrain.SETTLEMENT, Terrain.SETTLEMENT, Terrain.LAND}}, diesel, List.of(mill, port), List.of());
        try {
            expectFailure(days, island, weights, "$");
            for (String invalid : List.of("0", "-2", "1.5", "\"365\"", "364")) {
                Files.writeString(weights, "{\"weights\":{\"first.csv\":" + invalid + "}}");
                expectFailure(days, island, weights, "$.weights");
            }
            Files.writeString(weights, "{\"weights\":{\"first.csv\":200,\"second.csv\":165}}");
            var rows = new ArrayList<String>();
            var reordered = new ArrayList<String>();
            rows.add("hour,solar,wind_ms,port,μύλος,unused");
            reordered.add("μύλος,port,wind_ms,hour,unused,solar");
            for (int hour = 0; hour < 24; hour++) {
                rows.add(hour + ",0.5,4,0.2,0.7,ignored");
                reordered.add("0.3,0.9,8," + hour + ",ignored,1");
            }
            Files.write(first, rows);
            expectFailure(days, island, second, "$");
            Files.write(second, reordered);
            Files.writeString(extra, "invalid unreferenced CSV");
            var profiles = ScenarioLoader.loadDays(days, island);
            if (profiles.size() != 2) {
                throw new AssertionError("Expected exactly two referenced days");
            }
            for (DayProfile day : profiles) {
                boolean isFirst = day.filename().equals("first.csv");
                if ((!isFirst && !day.filename().equals("second.csv")) || day.weight() != (isFirst ? 200 : 165)) {
                    throw new AssertionError("Unexpected filename or weight: " + day.filename());
                }
                for (int hour = 0; hour < 24; hour++) {
                    var input = day.hours().get(hour);
                    if (input.hour() != hour || input.solar() != (isFirst ? 0.5 : 1)
                            || input.windMs() != (isFirst ? 4 : 8) || !input.loadProfiles().equals(
                            Map.of("port", isFirst ? 0.2 : 0.9, "μύλος", isFirst ? 0.7 : 0.3))) {
                        throw new AssertionError("Incorrect hourly data: " + input);
                    }
                }
            }

            Files.write(first, rows.subList(0, 24));
            expectFailure(days, island, first, "rows");
            var invalid = new ArrayList<>(rows);
            invalid.set(0, rows.getFirst().replace("μύλος", "unknown"));
            Files.write(first, invalid);
            expectFailure(days, island, first, "header.μύλος");
            invalid.set(0, rows.getFirst());
            for (var entry : Map.of("1,0,0,0,0,", "hour", "0,1.1,0,0,0,", "solar",
                    "0,1.00000000000000001,0,0,0,", "solar",
                    "0,0,-1,0,0,", "wind_ms", "0,0,NaN,0,0,", "wind_ms",
                    "0,0,0,1e309,0,", "port", "0,0,0,0,-1,", "μύλος",
                    "0,0,0,,0,", "port").entrySet()) {
                invalid.set(1, entry.getKey());
                Files.write(first, invalid);
                expectFailure(days, island, first, "line 2." + entry.getValue());
            }
        } finally {
            for (Path path : List.of(extra, second, first, weights, days)) {
                Files.deleteIfExists(path);
            }
        }
        System.out.println("Day profiles and weights check passed");
    }

    private static void expectFailure(Path days, Island island, Path file, String element) throws IOException {
        try {
            ScenarioLoader.loadDays(days, island);
        } catch (IOException ex) {
            if (!ex.getMessage().contains(file + " " + element)) {
                throw new AssertionError("Unexpected diagnostic", ex);
            }
            return;
        }
        throw new AssertionError("Expected error in " + file + " at " + element);
    }
}
