package ec.com.erre.catalog.application;

import ec.com.erre.catalog.domain.MealTime;
import ec.com.erre.catalog.domain.RecipeCopy;
import ec.com.erre.catalog.domain.RecipeMode;
import ec.com.erre.catalog.domain.StockCopy;
import ec.com.erre.catalog.domain.port.DishRepository;
import ec.com.erre.catalog.domain.port.EventHandler;
import ec.com.erre.catalog.domain.port.ReceivedEvent;
import ec.com.erre.catalog.domain.port.RecipeCopyRepository;
import ec.com.erre.catalog.domain.port.StockCopyRepository;
import java.math.BigDecimal;
import java.util.List;
import java.util.UUID;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Component;

/**
 * The copies the catalog keeps of erre-recetas and erre-inventario (contract: {@code
 * asyncapi/catalog-events.yaml}). Each event carries the whole new state: it replaces the copy,
 * unless the copy already holds a newer one, because an event may arrive late. When a copy changes,
 * the dishes that depend on it are announced again: their availability may be different.
 */
public final class Copies {

    private static final Logger log = LoggerFactory.getLogger(Copies.class);

    private Copies() {}

    /** Data of {@code recipes.recipe.changed}, version 1. Amounts as text. */
    public record RecipeChanged(
            UUID recipeId,
            String name,
            String mode,
            UUID producedItemId,
            Portion portion,
            List<MealTimeData> mealTimes,
            String costPerPortion,
            String minimumPrice,
            boolean costComplete,
            boolean active) {

        /** One portion, in the base unit (g, ml or unit). */
        public record Portion(String quantity, String unit) {}

        public record MealTimeData(UUID id, String name) {}
    }

    /** Data of {@code inventory.stock.changed}, version 1: in the base unit of the item. */
    public record StockChanged(UUID itemId, String quantity, String unit) {}

    @Component
    public static class Recipes implements EventHandler<RecipeChanged> {

        private final RecipeCopyRepository recipes;
        private final DishRepository dishes;
        private final DishService service;

        public Recipes(RecipeCopyRepository recipes, DishRepository dishes, DishService service) {
            this.recipes = recipes;
            this.dishes = dishes;
            this.service = service;
        }

        @Override
        public String type() {
            return "recipes.recipe.changed";
        }

        @Override
        public Class<RecipeChanged> dataType() {
            return RecipeChanged.class;
        }

        @Override
        public void handle(ReceivedEvent<RecipeChanged> event) {
            var data = event.data();
            var mealTimes =
                    data.mealTimes() == null
                            ? List.<MealTime>of()
                            : data.mealTimes().stream()
                                    .map(mealTime -> new MealTime(mealTime.id(), mealTime.name()))
                                    .toList();
            var copied =
                    recipes.save(
                            new RecipeCopy(
                                    data.recipeId(),
                                    data.name(),
                                    RecipeMode.valueOf(data.mode()),
                                    data.producedItemId(),
                                    new BigDecimal(data.portion().quantity()),
                                    data.portion().unit(),
                                    mealTimes,
                                    amount(data.costPerPortion()),
                                    amount(data.minimumPrice()),
                                    data.costComplete(),
                                    data.active(),
                                    event.occurredAt()));
            if (copied) {
                service.announce(dishes.findUsingRecipe(data.recipeId()));
            } else {
                skipped("recipe", data.recipeId());
            }
        }
    }

    @Component
    public static class Stock implements EventHandler<StockChanged> {

        private final StockCopyRepository stocks;
        private final DishRepository dishes;
        private final DishService service;

        public Stock(StockCopyRepository stocks, DishRepository dishes, DishService service) {
            this.stocks = stocks;
            this.dishes = dishes;
            this.service = service;
        }

        @Override
        public String type() {
            return "inventory.stock.changed";
        }

        @Override
        public Class<StockChanged> dataType() {
            return StockChanged.class;
        }

        @Override
        public void handle(ReceivedEvent<StockChanged> event) {
            var data = event.data();
            var copied =
                    stocks.save(
                            new StockCopy(
                                    data.itemId(),
                                    new BigDecimal(data.quantity()),
                                    data.unit(),
                                    event.occurredAt()));
            if (copied) {
                service.announce(dishes.findByProducedItem(data.itemId()));
            } else {
                skipped("stock of item", data.itemId());
            }
        }
    }

    private static BigDecimal amount(String text) {
        return text == null ? null : new BigDecimal(text);
    }

    private static void skipped(String what, Object key) {
        log.info("Copy of {} {} not replaced: it already holds a newer one", what, key);
    }
}
