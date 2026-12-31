package ec.com.erre.catalog.infrastructure.out.persistence;

import ec.com.erre.catalog.domain.Audit;
import ec.com.erre.catalog.domain.Dish;
import ec.com.erre.catalog.domain.DishDetails;
import ec.com.erre.catalog.domain.Extra;
import ec.com.erre.catalog.domain.Price;
import ec.com.erre.catalog.domain.PricePoint;
import ec.com.erre.catalog.domain.VatRate;
import ec.com.erre.catalog.domain.port.DishRepository;
import ec.com.erre.catalog.domain.port.DishSearch;
import ec.com.erre.catalog.domain.port.ResultPage;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Timestamp;
import java.time.Clock;
import java.time.Instant;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.springframework.data.domain.AuditorAware;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Repository;

/**
 * Adapter of the dishes, in SQL. A dish is read with its allergens and extras in three queries for
 * any number of dishes, never one query per dish.
 */
@Repository
class JdbcDishRepository implements DishRepository {

    /** The dish with its recipe and the stock of what the recipe produces. */
    private static final String FROM =
            " FROM dish d JOIN recipe_copy r ON r.id = d.recipe_id"
                    + " LEFT JOIN stock_copy s ON s.item_id = r.produced_item_id";

    /** The same rule as {@code DishView.available()}, for filtering in the database. */
    private static final String AVAILABLE =
            "COALESCE(d.active AND NOT d.sold_out AND r.active AND (r.mode = 'TO_ORDER'"
                    + " OR (s.unit = r.portion_unit AND s.quantity >= r.portion_quantity)), FALSE)";

    private final JdbcClient jdbc;
    private final AuditorAware<String> auditor;
    private final Clock clock;

    JdbcDishRepository(JdbcClient jdbc, AuditorAware<String> auditor, Clock clock) {
        this.jdbc = jdbc;
        this.auditor = auditor;
        this.clock = clock;
    }

    @Override
    public ResultPage<Dish> search(DishSearch search, int page, int size) {
        var found =
                new SqlSearch()
                        .contains("d.search_name", search.text())
                        .equal("d.published", search.published())
                        .equal("d.active", search.active())
                        .condition(AVAILABLE + " = :available", "available", search.available())
                        .page(
                                jdbc,
                                "SELECT d.*" + FROM,
                                FROM,
                                "d.search_name, d.id",
                                page,
                                size,
                                (row, number) -> dish(row));
        return new ResultPage<>(
                complete(found.content()), found.page(), found.size(), found.totalElements());
    }

    @Override
    public Optional<Dish> findById(UUID id) {
        return complete(
                        jdbc.sql("SELECT * FROM dish WHERE id = :id")
                                .param("id", id)
                                .query((row, number) -> dish(row))
                                .list())
                .stream()
                .findFirst();
    }

    @Override
    public List<Dish> findPublished() {
        return complete(
                jdbc.sql(
                                """
                                SELECT * FROM dish WHERE published AND active
                                ORDER BY featured DESC, search_name, id
                                """)
                        .query((row, number) -> dish(row))
                        .list());
    }

    @Override
    public List<Dish> findUsingRecipe(UUID recipeId) {
        return complete(
                jdbc.sql(
                                """
                                SELECT * FROM dish d WHERE d.recipe_id = :recipeId
                                   OR EXISTS (SELECT 1 FROM dish_extra e
                                              WHERE e.dish_id = d.id AND e.recipe_id = :recipeId)
                                ORDER BY d.search_name, d.id
                                """)
                        .param("recipeId", recipeId)
                        .query((row, number) -> dish(row))
                        .list());
    }

    @Override
    public List<Dish> findByProducedItem(UUID itemId) {
        return complete(
                jdbc.sql(
                                """
                                SELECT d.* FROM dish d JOIN recipe_copy r ON r.id = d.recipe_id
                                WHERE r.produced_item_id = :itemId
                                ORDER BY d.search_name, d.id
                                """)
                        .param("itemId", itemId)
                        .query((row, number) -> dish(row))
                        .list());
    }

    @Override
    public boolean slugExists(String slug) {
        return jdbc.sql("SELECT EXISTS (SELECT 1 FROM dish WHERE slug = :slug)")
                .param("slug", slug)
                .query(Boolean.class)
                .single();
    }

    @Override
    public Dish create(Dish dish) {
        var details = dish.details();
        var who = currentUser();
        var now = Timestamp.from(clock.instant());
        jdbc.sql(
                        """
                        INSERT INTO dish
                            (id, slug, name, search_name, description, recipe_id, portion_grams,
                             heating_minutes, heating_microwave, heating_stove, storage,
                             featured, published, active, sold_out, price, vat_rate,
                             created_by, created_at)
                        VALUES (:id, :slug, :name, :searchName, :description, :recipeId,
                                :portionGrams, :heatingMinutes, :heatingMicrowave, :heatingStove,
                                :storage, :featured, :published, :active, :soldOut, :price,
                                :vatRate, :who, :now)
                        """)
                .param("id", dish.id())
                .param("slug", dish.slug())
                .param("name", details.name())
                .param("searchName", SqlSearch.searchable(details.name()))
                .param("description", details.description())
                .param("recipeId", dish.recipeId())
                .param("portionGrams", details.portionGrams())
                .param("heatingMinutes", details.heatingMinutes())
                .param("heatingMicrowave", details.heatingMicrowave())
                .param("heatingStove", details.heatingStove())
                .param("storage", details.storage())
                .param("featured", details.featured())
                .param("published", details.published())
                .param("active", details.active())
                .param("soldOut", details.soldOut())
                .param("price", dish.price().amount())
                .param("vatRate", dish.price().vatRate().percent())
                .param("who", who)
                .param("now", now)
                .update();
        saveAllergens(dish.id(), details.allergens());
        addPrice(dish.id(), dish.price(), who, now);
        return findById(dish.id()).orElseThrow();
    }

    @Override
    public Dish update(Dish dish) {
        var details = dish.details();
        jdbc.sql(
                        """
                        UPDATE dish SET
                            name = :name, search_name = :searchName, description = :description,
                            portion_grams = :portionGrams, heating_minutes = :heatingMinutes,
                            heating_microwave = :heatingMicrowave, heating_stove = :heatingStove,
                            storage = :storage, featured = :featured, published = :published,
                            active = :active, sold_out = :soldOut,
                            updated_by = :who, updated_at = :now
                        WHERE id = :id
                        """)
                .param("id", dish.id())
                .param("name", details.name())
                .param("searchName", SqlSearch.searchable(details.name()))
                .param("description", details.description())
                .param("portionGrams", details.portionGrams())
                .param("heatingMinutes", details.heatingMinutes())
                .param("heatingMicrowave", details.heatingMicrowave())
                .param("heatingStove", details.heatingStove())
                .param("storage", details.storage())
                .param("featured", details.featured())
                .param("published", details.published())
                .param("active", details.active())
                .param("soldOut", details.soldOut())
                .param("who", currentUser())
                .param("now", Timestamp.from(clock.instant()))
                .update();
        jdbc.sql("DELETE FROM dish_allergen WHERE dish_id = :id").param("id", dish.id()).update();
        saveAllergens(dish.id(), details.allergens());
        return findById(dish.id()).orElseThrow();
    }

    @Override
    public void changePrice(UUID dishId, Price price) {
        var who = currentUser();
        var now = Timestamp.from(clock.instant());
        jdbc.sql(
                        """
                        UPDATE dish SET price = :price, vat_rate = :vatRate,
                            updated_by = :who, updated_at = :now
                        WHERE id = :id
                        """)
                .param("id", dishId)
                .param("price", price.amount())
                .param("vatRate", price.vatRate().percent())
                .param("who", who)
                .param("now", now)
                .update();
        addPrice(dishId, price, who, now);
    }

    @Override
    public List<PricePoint> prices(UUID dishId) {
        return jdbc.sql(
                        """
                        SELECT price, vat_rate, valid_from, created_by FROM dish_price
                        WHERE dish_id = :id ORDER BY valid_from DESC, id DESC
                        """)
                .param("id", dishId)
                .query((row, number) ->
                        new PricePoint(
                                new Price(
                                        row.getBigDecimal("price"),
                                        VatRate.of(row.getInt("vat_rate"))),
                                row.getTimestamp("valid_from").toInstant(),
                                row.getString("created_by")))
                .list();
    }

    @Override
    public void saveExtra(UUID dishId, Extra extra) {
        var replaced =
                jdbc.sql(
                                """
                                UPDATE dish_extra SET name = :name, price = :price,
                                    recipe_id = :recipeId, active = :active
                                WHERE id = :id AND dish_id = :dishId
                                """)
                        .param("id", extra.id())
                        .param("dishId", dishId)
                        .param("name", extra.name())
                        .param("price", extra.price())
                        .param("recipeId", extra.recipeId())
                        .param("active", extra.active())
                        .update();
        if (replaced == 0) {
            jdbc.sql(
                            """
                            INSERT INTO dish_extra (id, dish_id, position, name, price, recipe_id, active)
                            SELECT :id, :dishId, COALESCE(MAX(position), 0) + 1, :name, :price,
                                   :recipeId, :active
                            FROM dish_extra WHERE dish_id = :dishId
                            """)
                    .param("id", extra.id())
                    .param("dishId", dishId)
                    .param("name", extra.name())
                    .param("price", extra.price())
                    .param("recipeId", extra.recipeId())
                    .param("active", extra.active())
                    .update();
        }
        jdbc.sql("UPDATE dish SET updated_by = :who, updated_at = :now WHERE id = :id")
                .param("id", dishId)
                .param("who", currentUser())
                .param("now", Timestamp.from(clock.instant()))
                .update();
    }

    private void addPrice(UUID dishId, Price price, String who, Timestamp now) {
        jdbc.sql(
                        """
                        INSERT INTO dish_price (dish_id, price, vat_rate, valid_from, created_by)
                        VALUES (:dishId, :price, :vatRate, :now, :who)
                        """)
                .param("dishId", dishId)
                .param("price", price.amount())
                .param("vatRate", price.vatRate().percent())
                .param("now", now)
                .param("who", who)
                .update();
    }

    private void saveAllergens(UUID dishId, List<String> allergens) {
        for (int position = 0; position < allergens.size(); position++) {
            jdbc.sql(
                            """
                            INSERT INTO dish_allergen (dish_id, position, name)
                            VALUES (:dishId, :position, :name)
                            """)
                    .param("dishId", dishId)
                    .param("position", position)
                    .param("name", allergens.get(position))
                    .update();
        }
    }

    /** The allergens and the extras of the dishes, in two queries for all of them. */
    private List<Dish> complete(List<Dish> dishes) {
        if (dishes.isEmpty()) {
            return dishes;
        }
        var ids = dishes.stream().map(Dish::id).toList();
        var allergens = new HashMap<UUID, List<String>>();
        jdbc.sql(
                        """
                        SELECT dish_id, name FROM dish_allergen
                        WHERE dish_id IN (:ids) ORDER BY dish_id, position
                        """)
                .param("ids", ids)
                .query(row -> {
                    allergens
                            .computeIfAbsent(
                                    row.getObject("dish_id", UUID.class), id -> new ArrayList<>())
                            .add(row.getString("name"));
                });
        var extras = new HashMap<UUID, List<Extra>>();
        jdbc.sql(
                        """
                        SELECT * FROM dish_extra
                        WHERE dish_id IN (:ids) ORDER BY dish_id, position
                        """)
                .param("ids", ids)
                .query(row -> {
                    extras.computeIfAbsent(
                                    row.getObject("dish_id", UUID.class), id -> new ArrayList<>())
                            .add(
                                    new Extra(
                                            row.getObject("id", UUID.class),
                                            row.getString("name"),
                                            row.getBigDecimal("price"),
                                            row.getObject("recipe_id", UUID.class),
                                            row.getBoolean("active")));
                });
        return dishes.stream()
                .map(dish -> {
                    var details = dish.details();
                    return new Dish(
                            dish.id(),
                            dish.slug(),
                            dish.recipeId(),
                            new DishDetails(
                                    details.name(),
                                    details.description(),
                                    details.portionGrams(),
                                    details.heatingMinutes(),
                                    details.heatingMicrowave(),
                                    details.heatingStove(),
                                    details.storage(),
                                    allergens.getOrDefault(dish.id(), List.of()),
                                    details.featured(),
                                    details.published(),
                                    details.active(),
                                    details.soldOut()),
                            dish.price(),
                            extras.getOrDefault(dish.id(), List.of()),
                            dish.audit());
                })
                .toList();
    }

    /** The dish of a row, without allergens nor extras: {@link #complete} adds them. */
    private static Dish dish(ResultSet row) throws SQLException {
        return new Dish(
                row.getObject("id", UUID.class),
                row.getString("slug"),
                row.getObject("recipe_id", UUID.class),
                new DishDetails(
                        row.getString("name"),
                        row.getString("description"),
                        row.getObject("portion_grams", Integer.class),
                        row.getObject("heating_minutes", Integer.class),
                        row.getString("heating_microwave"),
                        row.getString("heating_stove"),
                        row.getString("storage"),
                        List.of(),
                        row.getBoolean("featured"),
                        row.getBoolean("published"),
                        row.getBoolean("active"),
                        row.getBoolean("sold_out")),
                new Price(row.getBigDecimal("price"), VatRate.of(row.getInt("vat_rate"))),
                List.of(),
                new Audit(
                        row.getString("created_by"),
                        instant(row.getTimestamp("created_at")),
                        row.getString("updated_by"),
                        instant(row.getTimestamp("updated_at"))));
    }

    private static Instant instant(Timestamp timestamp) {
        return timestamp == null ? null : timestamp.toInstant();
    }

    private String currentUser() {
        return auditor.getCurrentAuditor().orElse("system");
    }
}
