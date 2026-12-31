package ec.com.erre.catalog.domain.port;

import ec.com.erre.catalog.domain.Dish;
import ec.com.erre.catalog.domain.Extra;
import ec.com.erre.catalog.domain.Price;
import ec.com.erre.catalog.domain.PricePoint;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

/** What the catalog needs to store and read dishes. Implemented by the infrastructure. */
public interface DishRepository {

    /** By name, then by id. */
    ResultPage<Dish> search(DishSearch search, int page, int size);

    Optional<Dish> findById(UUID id);

    /** Published and active, featured first and then by name. */
    List<Dish> findPublished();

    /** Every dish made with that recipe, or with an extra made with it. */
    List<Dish> findUsingRecipe(UUID recipeId);

    /** Every dish whose recipe produces that item of inventory. */
    List<Dish> findByProducedItem(UUID itemId);

    boolean slugExists(String slug);

    /** Stores a new dish and its first price. */
    Dish create(Dish dish);

    /** Replaces the details of the dish. */
    Dish update(Dish dish);

    /** Sets the price and keeps it in the history. */
    void changePrice(UUID dishId, Price price);

    /** Newest first. */
    List<PricePoint> prices(UUID dishId);

    /** Adds the extra after the others, or replaces the one with its id. */
    void saveExtra(UUID dishId, Extra extra);
}
