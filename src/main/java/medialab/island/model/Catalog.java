package medialab.island.model;

import java.util.Collection;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Optional;

public final class Catalog {
    private final Map<String, CatalogItem> itemsById;

    public Catalog(Collection<? extends CatalogItem> items) {
        Map<String, CatalogItem> index = new LinkedHashMap<>();
        for (CatalogItem item : items) {
            if (index.putIfAbsent(item.getId(), item) != null) {
                throw new IllegalArgumentException("Duplicate catalog ID: " + item.getId());
            }
        }
        itemsById = Collections.unmodifiableMap(index);
    }

    public Collection<CatalogItem> getItems() {
        return itemsById.values();
    }

    public Optional<CatalogItem> findById(String id) {
        return Optional.ofNullable(itemsById.get(id));
    }
}
