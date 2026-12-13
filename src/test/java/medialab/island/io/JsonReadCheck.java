package medialab.island.io;

import java.io.StringReader;
import jakarta.json.Json;
import jakarta.json.JsonObject;
import jakarta.json.JsonReader;

public class JsonReadCheck {
    public static void main(String[] args) {
        String input = """
                {"name":"Νησί","hours":24}
                """;
        try (JsonReader reader = Json.createReader(new StringReader(input))) {
            JsonObject data = reader.readObject();
            if (!"Νησί".equals(data.getString("name")) || data.getInt("hours") != 24) {
                throw new AssertionError("Unexpected JSON-P values");
            }
        }
        System.out.println("JSON-P read check passed");
    }
}
