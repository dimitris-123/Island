package medialab.island.simulation;

/**
 * Κατάσταση μίας εγκατάστασης σε kWh. Η φόρτιση μετριέται στην πλευρά του δικτύου.
 * @param siteId κωδικός θέσης
 * @param before αρχική ενέργεια σε kWh
 * @param charge ενέργεια φόρτισης από το δίκτυο σε kWh
 * @param discharge ενέργεια εκφόρτισης προς το δίκτυο σε kWh
 * @param after τελική ενέργεια σε kWh
 * @param capacity χωρητικότητα σε kWh
 */
public record BatteryFlow(String siteId, double before, double charge, double discharge,
                          double after, double capacity) {
    /**
     * Κλάσμα αποθηκευμένης ενέργειας στο τέλος της ώρας.
     * @return κλάσμα αποθηκευμένης ενέργειας στο τέλος της ώρας
     */
    public double soc() {
        return after / capacity;
    }
}
