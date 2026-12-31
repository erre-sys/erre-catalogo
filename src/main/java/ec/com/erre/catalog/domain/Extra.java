package ec.com.erre.catalog.domain;

import java.math.BigDecimal;
import java.util.UUID;

/**
 * Something added to a dish for a price (doble queso), VAT included at the rate of the dish.
 *
 * @param recipeId with a recipe, a sale of the extra uses its ingredients, like a dish; without
 *     one, it only adds its price
 */
public record Extra(UUID id, String name, BigDecimal price, UUID recipeId, boolean active) {

    public static final int NAME_MAX = 60;

    public Extra {
        if (id == null) {
            throw new IllegalArgumentException("Extra id is required");
        }
        if (name == null || name.isBlank() || name.length() > NAME_MAX) {
            throw new IllegalArgumentException("Extra name is required, up to " + NAME_MAX);
        }
        price = Price.checked(price);
    }
}
