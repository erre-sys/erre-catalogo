package ec.com.erre.catalog.domain;

import java.util.UUID;

/** One "aplica para" of a recipe (breakfast, lunch...), as erre-recetas names it. */
public record MealTime(UUID id, String name) {

    public MealTime {
        if (id == null || name == null || name.isBlank()) {
            throw new IllegalArgumentException("Meal time id and name are required");
        }
    }
}
