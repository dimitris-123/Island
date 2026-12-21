package medialab.island.io;

import medialab.island.model.*;
import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;

public final class PlanValidator {
    private PlanValidator() {}

    public record Result(List<String> errors, BigDecimal capex, double annualCapital, boolean withinBudget) {
        public boolean valid() {
            return errors.isEmpty();
        }
    }

    /** Costs include every resolved catalog ID, once per assignment. */
    public static Result check(Island island, Catalog catalog, Plan plan) {
        var sites = new HashMap<String, Site>();
        for (Site site : island.getSites()) {
            sites.put(site.getId(), site);
        }
        var errors = new ArrayList<String>();
        BigDecimal capex = BigDecimal.ZERO;
        double annual = 0;
        for (var assignment : plan.assignments().entrySet()) {
            String id = assignment.getKey();
            Site site = sites.get(id);
            if (site == null) {
                errors.add("Unknown site: " + id);
            }
            CatalogItem item = catalog.findById(assignment.getValue()).orElse(null);
            if (item == null) {
                errors.add(id + ": unknown catalog ID " + assignment.getValue());
                continue;
            }
            if (site != null && !site.getAllowed().contains(item.getType())) {
                errors.add(id + ": incompatible item " + item.getId());
            }
            capex = capex.add(BigDecimal.valueOf(item.getCapex()));
            annual += item.getCapex() / item.getLife();
        }
        return new Result(List.copyOf(errors), capex, annual, capex.compareTo(BigDecimal.valueOf(island.getBudget())) <= 0);
    }
}
