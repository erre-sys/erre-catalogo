package ec.com.erre.catalog.application;

import ec.com.erre.catalog.domain.Dish;
import ec.com.erre.catalog.domain.DishDetails;
import ec.com.erre.catalog.domain.DishNotFoundException;
import ec.com.erre.catalog.domain.Extra;
import ec.com.erre.catalog.domain.ExtraNotFoundException;
import ec.com.erre.catalog.domain.Price;
import ec.com.erre.catalog.domain.PricePoint;
import ec.com.erre.catalog.domain.RecipeCopy;
import ec.com.erre.catalog.domain.Slugs;
import ec.com.erre.catalog.domain.port.DishRepository;
import ec.com.erre.catalog.domain.port.DishSearch;
import ec.com.erre.catalog.domain.port.EventPublisher;
import ec.com.erre.catalog.domain.port.RecipeCopyRepository;
import ec.com.erre.catalog.domain.port.ResultPage;
import ec.com.erre.catalog.domain.port.StockCopyRepository;
import java.util.Collection;
import java.util.HashSet;
import java.util.List;
import java.util.Objects;
import java.util.UUID;
import java.util.function.Supplier;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Use cases of dishes. Permissions are checked by the REST adapter. Every change tells the other
 * services the dish as it is now ({@value #DISH_CHANGED}): erre-ventas keeps a copy to sell it.
 */
@Service
@Transactional(readOnly = true)
public class DishService {

    public static final String DISH_CHANGED = "catalog.dish.changed";

    private final DishRepository dishes;
    private final RecipeCopyRepository recipes;
    private final StockCopyRepository stocks;
    private final EventPublisher events;
    private final Supplier<UUID> ids;

    @Autowired
    public DishService(
            DishRepository dishes,
            RecipeCopyRepository recipes,
            StockCopyRepository stocks,
            EventPublisher events) {
        this(dishes, recipes, stocks, events, UUID::randomUUID);
    }

    /** With fixed ids, for the tests. */
    DishService(
            DishRepository dishes,
            RecipeCopyRepository recipes,
            StockCopyRepository stocks,
            EventPublisher events,
            Supplier<UUID> ids) {
        this.dishes = dishes;
        this.recipes = recipes;
        this.stocks = stocks;
        this.events = events;
        this.ids = ids;
    }

    public ResultPage<DishView> list(DishSearch search, int page, int size) {
        var found = dishes.search(search, page, size);
        return new ResultPage<>(
                views(found.content()), found.page(), found.size(), found.totalElements());
    }

    public DishView get(UUID id) {
        return view(find(id));
    }

    /** What the web shows: published and active, featured first and then by name. */
    public List<DishView> menu() {
        return views(dishes.findPublished());
    }

    /** The active recipes of the copy, to choose one for a dish or an extra. */
    public List<RecipeCopy> recipes() {
        return recipes.findActive();
    }

    public List<PricePoint> prices(UUID id) {
        find(id);
        return dishes.prices(id);
    }

    /** The slug comes from the name; a second dish with the same name gets a number. */
    @Transactional
    public DishView create(NewDish newDish) {
        activeRecipe(newDish.recipeId(), "recipeId");
        var dish =
                new Dish(
                        ids.get(),
                        freeSlug(newDish.details().name()),
                        newDish.recipeId(),
                        newDish.details(),
                        newDish.price(),
                        List.of(),
                        null);
        return changed(dishes.create(dish));
    }

    /** Replaces what the dish shows; the slug, the recipe and the price stay. */
    @Transactional
    public DishView update(UUID id, DishDetails details) {
        var dish = find(id);
        return changed(
                dishes.update(
                        new Dish(
                                dish.id(),
                                dish.slug(),
                                dish.recipeId(),
                                details,
                                dish.price(),
                                dish.extras(),
                                dish.audit())));
    }

    /** A price below the minimum of the recipe is allowed: the dish shows it in red. */
    @Transactional
    public DishView changePrice(UUID id, Price price) {
        find(id);
        dishes.changePrice(id, price);
        return changed(find(id));
    }

    @Transactional
    public DishView addExtra(UUID id, ExtraInput input) {
        var dish = find(id);
        if (dish.extras().size() >= Dish.EXTRAS_MAX) {
            throw new InvalidFieldException("name", "extras.tooMany");
        }
        return saveExtra(dish, input.toExtra(ids.get()));
    }

    @Transactional
    public DishView updateExtra(UUID id, UUID extraId, ExtraInput input) {
        var dish = find(id);
        if (dish.extra(extraId).isEmpty()) {
            throw new ExtraNotFoundException(id, extraId);
        }
        return saveExtra(dish, input.toExtra(extraId));
    }

    /**
     * Tells the others how these dishes are now, after their recipe or their stock changed: their
     * availability or their cost may be different. Runs inside the transaction of the event.
     */
    @Transactional
    public void announce(Collection<Dish> changed) {
        views(List.copyOf(changed)).forEach(this::publish);
    }

    private DishView saveExtra(Dish dish, Extra extra) {
        if (extra.recipeId() != null) {
            activeRecipe(extra.recipeId(), "recipeId");
        }
        dishes.saveExtra(dish.id(), extra);
        return changed(find(dish.id()));
    }

    private DishView changed(Dish dish) {
        var view = view(dish);
        publish(view);
        return view;
    }

    private void publish(DishView view) {
        events.publish(DISH_CHANGED, 1, DishChanged.of(view));
    }

    private Dish find(UUID id) {
        return dishes.findById(id).orElseThrow(() -> new DishNotFoundException(id));
    }

    private void activeRecipe(UUID recipeId, String field) {
        recipes.findById(recipeId)
                .filter(RecipeCopy::active)
                .orElseThrow(() -> new InvalidFieldException(field, "recipe.unavailable"));
    }

    private String freeSlug(String name) {
        var base = Slugs.of(name);
        var slug = base;
        for (int number = 2; dishes.slugExists(slug); number++) {
            slug = Slugs.numbered(base, number);
        }
        return slug;
    }

    private DishView view(Dish dish) {
        return views(List.of(dish)).getFirst();
    }

    /** Reads the recipes and the stock of all the dishes at once, not one query per dish. */
    private List<DishView> views(List<Dish> list) {
        var recipeIds = new HashSet<UUID>();
        for (var dish : list) {
            recipeIds.add(dish.recipeId());
            dish.extras().stream()
                    .map(Extra::recipeId)
                    .filter(Objects::nonNull)
                    .forEach(recipeIds::add);
        }
        var recipesById = recipes.findByIds(recipeIds);
        var items =
                list.stream()
                        .map(dish -> recipesById.get(dish.recipeId()))
                        .filter(Objects::nonNull)
                        .map(RecipeCopy::producedItemId)
                        .filter(Objects::nonNull)
                        .toList();
        var stockByItem = stocks.findByItems(items);
        return list.stream()
                .map(dish -> {
                    var recipe = recipesById.get(dish.recipeId());
                    if (recipe == null) {
                        throw new IllegalStateException(
                                "Dish " + dish.id() + " without its recipe in the copy");
                    }
                    var stock =
                            recipe.producedItemId() == null
                                    ? null
                                    : stockByItem.get(recipe.producedItemId());
                    return new DishView(dish, recipe, recipe.portionsIn(stock), recipesById);
                })
                .toList();
    }
}
