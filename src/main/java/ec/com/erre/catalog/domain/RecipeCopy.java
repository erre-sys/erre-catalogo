package ec.com.erre.catalog.domain;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.Instant;
import java.util.List;
import java.util.UUID;

/**
 * What the catalog knows of a recipe of erre-recetas, copied from its events: enough to say what a
 * dish is made with, whether it can be available, and what it costs.
 *
 * @param producedItemId the item of inventory a BATCH recipe produces; null for TO_ORDER
 * @param portionQuantity one portion, in {@code portionUnit} (the base unit: g, ml or unit)
 * @param costPerPortion null when recipes has not costed it
 * @param minimumPrice the least it should sell for; null when recipes has not costed it
 * @param costComplete false when an ingredient has no cost yet
 * @param asOf when recipes published this state: an older one never replaces it
 */
public record RecipeCopy(
        UUID id,
        String name,
        RecipeMode mode,
        UUID producedItemId,
        BigDecimal portionQuantity,
        String portionUnit,
        List<MealTime> mealTimes,
        BigDecimal costPerPortion,
        BigDecimal minimumPrice,
        boolean costComplete,
        boolean active,
        Instant asOf) {

    private static final String GRAMS = "g";

    public RecipeCopy {
        if (id == null || name == null || name.isBlank() || mode == null || asOf == null) {
            throw new IllegalArgumentException("Recipe id, name, mode and time are required");
        }
        if (portionQuantity == null || portionQuantity.signum() <= 0 || portionUnit == null) {
            throw new IllegalArgumentException("Recipe portion is required and more than 0");
        }
        if ((mode == RecipeMode.BATCH) != (producedItemId != null)) {
            throw new IllegalArgumentException(
                    "A BATCH recipe produces an item; a TO_ORDER one does not");
        }
        mealTimes = mealTimes == null ? List.of() : List.copyOf(mealTimes);
    }

    /** The portion in grams, rounded, when it is weighed; null when it is in ml or units. */
    public Integer portionGrams() {
        if (!GRAMS.equals(portionUnit)) {
            return null;
        }
        return portionQuantity.setScale(0, RoundingMode.HALF_UP).intValue();
    }

    /**
     * Whole portions in a stock of what the recipe produces: 0 when there is no stock or it is in
     * another unit. Null for a TO_ORDER recipe, which has no stock.
     */
    public Integer portionsIn(StockCopy stock) {
        if (mode == RecipeMode.TO_ORDER) {
            return null;
        }
        if (stock == null || !portionUnit.equals(stock.unit()) || stock.quantity().signum() <= 0) {
            return 0;
        }
        return stock.quantity().divide(portionQuantity, 0, RoundingMode.DOWN).intValue();
    }
}
