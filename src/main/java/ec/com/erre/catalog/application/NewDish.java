package ec.com.erre.catalog.application;

import ec.com.erre.catalog.domain.DishDetails;
import ec.com.erre.catalog.domain.Price;
import java.util.UUID;

/** What a person provides to create a dish: its recipe, what it shows and its first price. */
public record NewDish(UUID recipeId, DishDetails details, Price price) {}
