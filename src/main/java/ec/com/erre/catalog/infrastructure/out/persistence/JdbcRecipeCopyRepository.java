package ec.com.erre.catalog.infrastructure.out.persistence;

import ec.com.erre.catalog.domain.MealTime;
import ec.com.erre.catalog.domain.RecipeCopy;
import ec.com.erre.catalog.domain.RecipeMode;
import ec.com.erre.catalog.domain.port.RecipeCopyRepository;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Timestamp;
import java.util.ArrayList;
import java.util.Collection;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Repository;

/**
 * Adapter of the copy of recipes, in SQL: "the newest wins" is one statement (an upsert that only
 * replaces an older row), so two events at the same time cannot leave the older one.
 */
@Repository
class JdbcRecipeCopyRepository implements RecipeCopyRepository {

    private final JdbcClient jdbc;

    JdbcRecipeCopyRepository(JdbcClient jdbc) {
        this.jdbc = jdbc;
    }

    @Override
    public Optional<RecipeCopy> findById(UUID id) {
        return Optional.ofNullable(findByIds(List.of(id)).get(id));
    }

    @Override
    public Map<UUID, RecipeCopy> findByIds(Collection<UUID> ids) {
        if (ids.isEmpty()) {
            return Map.of();
        }
        var found =
                withMealTimes(
                        jdbc.sql("SELECT * FROM recipe_copy WHERE id IN (:ids)")
                                .param("ids", List.copyOf(ids))
                                .query((row, number) -> recipe(row, List.of()))
                                .list());
        var byId = new HashMap<UUID, RecipeCopy>();
        found.forEach(recipe -> byId.put(recipe.id(), recipe));
        return byId;
    }

    @Override
    public List<RecipeCopy> findActive() {
        return withMealTimes(
                jdbc.sql("SELECT * FROM recipe_copy WHERE active ORDER BY search_name, id")
                        .query((row, number) -> recipe(row, List.of()))
                        .list());
    }

    @Override
    public boolean save(RecipeCopy recipe) {
        var replaced =
                jdbc.sql(
                                        """
                                        INSERT INTO recipe_copy
                                            (id, name, search_name, mode, produced_item_id,
                                             portion_quantity, portion_unit, cost_per_portion,
                                             minimum_price, cost_complete, active, as_of)
                                        VALUES (:id, :name, :searchName, :mode, :producedItemId,
                                                :portionQuantity, :portionUnit, :costPerPortion,
                                                :minimumPrice, :costComplete, :active, :asOf)
                                        ON CONFLICT (id) DO UPDATE SET
                                            name = EXCLUDED.name,
                                            search_name = EXCLUDED.search_name,
                                            mode = EXCLUDED.mode,
                                            produced_item_id = EXCLUDED.produced_item_id,
                                            portion_quantity = EXCLUDED.portion_quantity,
                                            portion_unit = EXCLUDED.portion_unit,
                                            cost_per_portion = EXCLUDED.cost_per_portion,
                                            minimum_price = EXCLUDED.minimum_price,
                                            cost_complete = EXCLUDED.cost_complete,
                                            active = EXCLUDED.active,
                                            as_of = EXCLUDED.as_of
                                        WHERE recipe_copy.as_of <= EXCLUDED.as_of
                                        """)
                                .param("id", recipe.id())
                                .param("name", recipe.name())
                                .param("searchName", SqlSearch.searchable(recipe.name()))
                                .param("mode", recipe.mode().name())
                                .param("producedItemId", recipe.producedItemId())
                                .param("portionQuantity", recipe.portionQuantity())
                                .param("portionUnit", recipe.portionUnit())
                                .param("costPerPortion", recipe.costPerPortion())
                                .param("minimumPrice", recipe.minimumPrice())
                                .param("costComplete", recipe.costComplete())
                                .param("active", recipe.active())
                                .param("asOf", Timestamp.from(recipe.asOf()))
                                .update()
                        == 1;
        if (replaced) {
            jdbc.sql("DELETE FROM recipe_copy_meal_time WHERE recipe_id = :id")
                    .param("id", recipe.id())
                    .update();
            var mealTimes = recipe.mealTimes();
            for (int position = 0; position < mealTimes.size(); position++) {
                jdbc.sql(
                                """
                                INSERT INTO recipe_copy_meal_time
                                    (recipe_id, position, meal_time_id, name)
                                VALUES (:recipeId, :position, :mealTimeId, :name)
                                """)
                        .param("recipeId", recipe.id())
                        .param("position", position)
                        .param("mealTimeId", mealTimes.get(position).id())
                        .param("name", mealTimes.get(position).name())
                        .update();
            }
        }
        return replaced;
    }

    private List<RecipeCopy> withMealTimes(List<RecipeCopy> recipes) {
        if (recipes.isEmpty()) {
            return recipes;
        }
        var byRecipe = new HashMap<UUID, List<MealTime>>();
        jdbc.sql(
                        """
                        SELECT recipe_id, meal_time_id, name FROM recipe_copy_meal_time
                        WHERE recipe_id IN (:ids) ORDER BY recipe_id, position
                        """)
                .param("ids", recipes.stream().map(RecipeCopy::id).toList())
                .query(row -> {
                    byRecipe.computeIfAbsent(
                                    row.getObject("recipe_id", UUID.class), id -> new ArrayList<>())
                            .add(
                                    new MealTime(
                                            row.getObject("meal_time_id", UUID.class),
                                            row.getString("name")));
                });
        return recipes.stream()
                .map(recipe ->
                        new RecipeCopy(
                                recipe.id(),
                                recipe.name(),
                                recipe.mode(),
                                recipe.producedItemId(),
                                recipe.portionQuantity(),
                                recipe.portionUnit(),
                                byRecipe.getOrDefault(recipe.id(), List.of()),
                                recipe.costPerPortion(),
                                recipe.minimumPrice(),
                                recipe.costComplete(),
                                recipe.active(),
                                recipe.asOf()))
                .toList();
    }

    private static RecipeCopy recipe(ResultSet row, List<MealTime> mealTimes) throws SQLException {
        return new RecipeCopy(
                row.getObject("id", UUID.class),
                row.getString("name"),
                RecipeMode.valueOf(row.getString("mode")),
                row.getObject("produced_item_id", UUID.class),
                row.getBigDecimal("portion_quantity"),
                row.getString("portion_unit"),
                mealTimes,
                row.getBigDecimal("cost_per_portion"),
                row.getBigDecimal("minimum_price"),
                row.getBoolean("cost_complete"),
                row.getBoolean("active"),
                row.getTimestamp("as_of").toInstant());
    }
}
