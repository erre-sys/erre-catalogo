package ec.com.erre.catalog.domain;

import java.util.UUID;

/** The dish has no extra with the given id. */
public class ExtraNotFoundException extends RuntimeException {

    private final UUID dishId;
    private final UUID extraId;

    public ExtraNotFoundException(UUID dishId, UUID extraId) {
        super("Extra " + extraId + " not found in dish " + dishId);
        this.dishId = dishId;
        this.extraId = extraId;
    }

    public UUID dishId() {
        return dishId;
    }

    public UUID extraId() {
        return extraId;
    }
}
