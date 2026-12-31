package ec.com.erre.catalog.domain;

import java.util.UUID;

/** No dish has the given id. */
public class DishNotFoundException extends RuntimeException {

    private final UUID id;

    public DishNotFoundException(UUID id) {
        super("Dish not found: " + id);
        this.id = id;
    }

    public UUID id() {
        return id;
    }
}
