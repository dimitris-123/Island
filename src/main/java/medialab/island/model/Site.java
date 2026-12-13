package medialab.island.model;

import java.util.List;

public final class Site {
    private final String id;
    private final Position position;
    private final List<String> allowed;

    public Site(String id, Position position, List<String> allowed) {
        this.id = id;
        this.position = position;
        this.allowed = List.copyOf(allowed);
    }

    public String getId() {
        return id;
    }

    public Position getPosition() {
        return position;
    }

    public List<String> getAllowed() {
        return allowed;
    }
}
