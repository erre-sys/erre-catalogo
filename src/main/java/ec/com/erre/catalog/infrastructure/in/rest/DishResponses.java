package ec.com.erre.catalog.infrastructure.in.rest;

import ec.com.erre.catalog.application.DishView;
import ec.com.erre.catalog.domain.Decimals;
import ec.com.erre.catalog.domain.Price;
import ec.com.erre.catalog.domain.PricePoint;
import ec.com.erre.catalog.domain.RecipeCopy;
import ec.com.erre.catalog.domain.RecipeMode;
import java.time.Instant;
import java.util.List;
import java.util.UUID;

/**
 * Dishes as the API returns them (contract: {@code Dish}, {@code DishSummary}, {@code Public*}).
 */
final class DishResponses {

    private DishResponses() {}

    record PriceResponse(String price, int vatRate, String base, String vat) {
        static PriceResponse from(Price price) {
            return new PriceResponse(
                    Decimals.money(price.amount()),
                    price.vatRate().percent(),
                    Decimals.money(price.base()),
                    Decimals.money(price.vat()));
        }
    }

    record PortionResponse(String quantity, String unit) {}

    record RecipeResponse(
            UUID id,
            String name,
            RecipeMode mode,
            boolean active,
            PortionResponse portion,
            String costPerPortion,
            String minimumPrice,
            boolean costComplete,
            Integer portionsInStock) {}

    record MealTimeResponse(UUID id, String name) {}

    record HeatingResponse(String microwave, String stove) {}

    record ExtraResponse(
            UUID id, String name, String price, UUID recipeId, String recipeName, boolean active) {}

    record DishResponse(
            UUID id,
            String slug,
            String name,
            String description,
            RecipeResponse recipe,
            List<MealTimeResponse> mealTimes,
            Integer portionGrams,
            Integer portionGramsOverride,
            Integer heatingMinutes,
            HeatingResponse heating,
            String storage,
            List<String> allergens,
            PriceResponse price,
            List<ExtraResponse> extras,
            boolean featured,
            boolean published,
            boolean active,
            boolean soldOut,
            boolean available,
            boolean belowMinimumPrice,
            String createdBy,
            Instant createdAt,
            String updatedBy,
            Instant updatedAt) {

        static DishResponse from(DishView view) {
            var dish = view.dish();
            var details = dish.details();
            var recipe = view.recipe();
            var audit = dish.audit();
            return new DishResponse(
                    dish.id(),
                    dish.slug(),
                    details.name(),
                    details.description(),
                    new RecipeResponse(
                            recipe.id(),
                            recipe.name(),
                            recipe.mode(),
                            recipe.active(),
                            new PortionResponse(
                                    Decimals.plain(recipe.portionQuantity()), recipe.portionUnit()),
                            Decimals.plain(recipe.costPerPortion()),
                            Decimals.plain(recipe.minimumPrice()),
                            recipe.costComplete(),
                            view.portionsInStock()),
                    recipe.mealTimes().stream()
                            .map(mealTime -> new MealTimeResponse(mealTime.id(), mealTime.name()))
                            .toList(),
                    view.portionGrams(),
                    details.portionGrams(),
                    details.heatingMinutes(),
                    new HeatingResponse(details.heatingMicrowave(), details.heatingStove()),
                    details.storage(),
                    details.allergens(),
                    PriceResponse.from(dish.price()),
                    dish.extras().stream()
                            .map(extra ->
                                    new ExtraResponse(
                                            extra.id(),
                                            extra.name(),
                                            Decimals.money(extra.price()),
                                            extra.recipeId(),
                                            view.recipeName(extra.recipeId()),
                                            extra.active()))
                            .toList(),
                    details.featured(),
                    details.published(),
                    details.active(),
                    details.soldOut(),
                    view.available(),
                    view.belowMinimumPrice(),
                    audit == null ? null : audit.createdBy(),
                    audit == null ? null : audit.createdAt(),
                    audit == null ? null : audit.updatedBy(),
                    audit == null ? null : audit.updatedAt());
        }
    }

    record DishSummaryResponse(
            UUID id,
            String slug,
            String name,
            String recipeName,
            RecipeMode mode,
            PriceResponse price,
            boolean published,
            boolean active,
            boolean soldOut,
            boolean available,
            boolean belowMinimumPrice) {

        static DishSummaryResponse from(DishView view) {
            var dish = view.dish();
            var details = dish.details();
            return new DishSummaryResponse(
                    dish.id(),
                    dish.slug(),
                    details.name(),
                    view.recipe().name(),
                    view.recipe().mode(),
                    PriceResponse.from(dish.price()),
                    details.published(),
                    details.active(),
                    details.soldOut(),
                    view.available(),
                    view.belowMinimumPrice());
        }
    }

    record PricePointResponse(String price, int vatRate, Instant validFrom, String createdBy) {
        static PricePointResponse from(PricePoint point) {
            return new PricePointResponse(
                    Decimals.money(point.price().amount()),
                    point.price().vatRate().percent(),
                    point.validFrom(),
                    point.createdBy());
        }
    }

    record RecipeCopyResponse(
            UUID id, String name, RecipeMode mode, String costPerPortion, String minimumPrice) {
        static RecipeCopyResponse from(RecipeCopy recipe) {
            return new RecipeCopyResponse(
                    recipe.id(),
                    recipe.name(),
                    recipe.mode(),
                    Decimals.plain(recipe.costPerPortion()),
                    Decimals.plain(recipe.minimumPrice()));
        }
    }

    record PublicExtraResponse(String name, String price) {}

    /** What the web may show: never costs nor minimum prices. */
    record PublicDishResponse(
            String slug,
            String name,
            String description,
            List<String> mealTimes,
            Integer portionGrams,
            Integer heatingMinutes,
            HeatingResponse heating,
            String storage,
            List<String> allergens,
            String price,
            List<PublicExtraResponse> extras,
            boolean featured,
            boolean available) {

        static PublicDishResponse from(DishView view) {
            var dish = view.dish();
            var details = dish.details();
            return new PublicDishResponse(
                    dish.slug(),
                    details.name(),
                    details.description(),
                    view.recipe().mealTimes().stream().map(mealTime -> mealTime.name()).toList(),
                    view.portionGrams(),
                    details.heatingMinutes(),
                    new HeatingResponse(details.heatingMicrowave(), details.heatingStove()),
                    details.storage(),
                    details.allergens(),
                    Decimals.money(dish.price().amount()),
                    dish.extras().stream()
                            .filter(extra -> extra.active())
                            .map(extra ->
                                    new PublicExtraResponse(
                                            extra.name(), Decimals.money(extra.price())))
                            .toList(),
                    details.featured(),
                    view.available());
        }
    }
}
