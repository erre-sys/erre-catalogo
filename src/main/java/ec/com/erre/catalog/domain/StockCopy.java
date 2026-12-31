package ec.com.erre.catalog.domain;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.UUID;

/**
 * How much there is of an item of inventory, copied from its events: only what BATCH recipes
 * produce matters to the catalog.
 *
 * @param quantity in {@code unit}, the base unit of the item (g, ml or unit)
 * @param asOf when inventory published this state: an older one never replaces it
 */
public record StockCopy(UUID itemId, BigDecimal quantity, String unit, Instant asOf) {

    public StockCopy {
        if (itemId == null || quantity == null || unit == null || asOf == null) {
            throw new IllegalArgumentException("Stock item, quantity, unit and time are required");
        }
    }
}
