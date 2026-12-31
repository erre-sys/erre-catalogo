package ec.com.erre.catalog.domain;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

/**
 * A dish that is sold: made with a recipe of erre-recetas, at a price with VAT, with its extras.
 *
 * @param slug for the URL of the dish, from its first name; never changes
 * @param audit who created it and changed it last; null for a dish that is not stored yet
 */
public record Dish(
        UUID id,
        String slug,
        UUID recipeId,
        DishDetails details,
        Price price,
        List<Extra> extras,
        Audit audit) {

    public static final int EXTRAS_MAX = 20;

    public Dish {
        if (id == null || slug == null || slug.isBlank() || recipeId == null) {
            throw new IllegalArgumentException("Dish id, slug and recipe are required");
        }
        if (details == null || price == null) {
            throw new IllegalArgumentException("Dish details and price are required");
        }
        extras = extras == null ? List.of() : List.copyOf(extras);
        if (extras.size() > EXTRAS_MAX) {
            throw new IllegalArgumentException("A dish has up to " + EXTRAS_MAX + " extras");
        }
    }

    public Optional<Extra> extra(UUID extraId) {
        return extras.stream().filter(extra -> extra.id().equals(extraId)).findFirst();
    }
}
