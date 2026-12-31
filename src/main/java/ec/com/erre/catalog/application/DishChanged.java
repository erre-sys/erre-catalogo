package ec.com.erre.catalog.application;

import ec.com.erre.catalog.domain.Decimals;
import java.util.List;
import java.util.UUID;

/**
 * Data of the event {@value DishService#DISH_CHANGED}, version 1: the whole dish as it is now, so
 * erre-ventas can sell it without calling back. Amounts as text.
 *
 * @param price VAT included, with two decimals
 * @param available whether it can be sold now
 * @param portionsInStock whole portions in inventory for a BATCH recipe; null for TO_ORDER. A sale
 *     of more than these is refused
 */
public record DishChanged(
        UUID dishId,
        String slug,
        String name,
        UUID recipeId,
        String mode,
        UUID producedItemId,
        Portion portion,
        String price,
        int vatRate,
        List<ExtraData> extras,
        boolean published,
        boolean active,
        boolean soldOut,
        boolean available,
        Integer portionsInStock) {

    /** One portion of the recipe, in its base unit (g, ml or unit). */
    public record Portion(String quantity, String unit) {}

    /** An extra, at the VAT rate of the dish. */
    public record ExtraData(
            UUID extraId, String name, String price, UUID recipeId, boolean active) {}

    static DishChanged of(DishView view) {
        var dish = view.dish();
        var recipe = view.recipe();
        var details = dish.details();
        return new DishChanged(
                dish.id(),
                dish.slug(),
                details.name(),
                recipe.id(),
                recipe.mode().name(),
                recipe.producedItemId(),
                new Portion(Decimals.plain(recipe.portionQuantity()), recipe.portionUnit()),
                Decimals.money(dish.price().amount()),
                dish.price().vatRate().percent(),
                dish.extras().stream()
                        .map(extra ->
                                new ExtraData(
                                        extra.id(),
                                        extra.name(),
                                        Decimals.money(extra.price()),
                                        extra.recipeId(),
                                        extra.active()))
                        .toList(),
                details.published(),
                details.active(),
                details.soldOut(),
                view.available(),
                view.portionsInStock());
    }
}
