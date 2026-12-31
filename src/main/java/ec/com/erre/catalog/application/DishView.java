package ec.com.erre.catalog.application;

import ec.com.erre.catalog.domain.Dish;
import ec.com.erre.catalog.domain.RecipeCopy;
import ec.com.erre.catalog.domain.RecipeMode;
import java.util.Map;
import java.util.UUID;

/**
 * A dish with what the catalog knows of its recipe and its stock: whether it is available, its
 * cost, and the names of the recipes of its extras.
 *
 * @param portionsInStock whole portions in inventory for a BATCH recipe; null for TO_ORDER
 * @param recipes the recipe of the dish and those of its extras, by id
 */
public record DishView(
        Dish dish, RecipeCopy recipe, Integer portionsInStock, Map<UUID, RecipeCopy> recipes) {

    public DishView {
        recipes = Map.copyOf(recipes);
    }

    /** Active, not sold out, its recipe active and, for BATCH, at least one portion in stock. */
    public boolean available() {
        var details = dish.details();
        return details.active()
                && !details.soldOut()
                && recipe.active()
                && (recipe.mode() == RecipeMode.TO_ORDER || portionsInStock >= 1);
    }

    /** The price is below the minimum price of the recipe (allowed, but shown in red). */
    public boolean belowMinimumPrice() {
        return recipe.minimumPrice() != null
                && dish.price().amount().compareTo(recipe.minimumPrice()) < 0;
    }

    /** The one of the dish if it has one; otherwise the portion of the recipe, if it is weighed. */
    public Integer portionGrams() {
        var own = dish.details().portionGrams();
        return own != null ? own : recipe.portionGrams();
    }

    /** The name of a recipe of an extra; null when it has none or it is not in the copy. */
    public String recipeName(UUID recipeId) {
        if (recipeId == null) {
            return null;
        }
        var found = recipes.get(recipeId);
        return found == null ? null : found.name();
    }
}
