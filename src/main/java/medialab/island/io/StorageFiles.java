package medialab.island.io;

import java.io.*;
import java.nio.file.*;
import java.util.*;
import jakarta.json.*;
import jakarta.json.stream.JsonGenerator;

final class StorageFiles {
    private StorageFiles() {}

    static String name(String value) throws IOException {
        if (value.isBlank() || value.equals(".") || value.equals("..") || value.endsWith(".")
                || !value.equals(value.strip()) || value.matches("(?s).*[\\\\/:*?\"<>|\\p{Cntrl}].*"))
            throw new IOException("Μη έγκυρο όνομα αρχείου ή φακέλου " + value);
        return value;
    }

    static String json(JsonObject obj) {
        var buffer = new StringWriter();
        try (var writer = Json.createWriterFactory(Map.of(JsonGenerator.PRETTY_PRINTING,true)).createWriter(buffer)) {
            writer.writeObject(obj);
        }
        return buffer.toString().strip()+"\n";
    }

    static void replace(Path tmp, Path target) throws IOException {
        try {
            Files.move(tmp,target,StandardCopyOption.ATOMIC_MOVE,StandardCopyOption.REPLACE_EXISTING);
        } catch (AtomicMoveNotSupportedException e) {
            Files.move(tmp,target,StandardCopyOption.REPLACE_EXISTING);
        }
    }

    static void write(Path target, String content) throws IOException {
        Path tmp = Files.createTempFile(target.getParent(),".save-",".tmp");
        try {
            Files.writeString(tmp,content);
            replace(tmp,target);
        } finally {
            Files.deleteIfExists(tmp);
        }
    }

    static String quote(String s) { return "\"" + s.replace("\"","\"\"") + "\""; }
}
