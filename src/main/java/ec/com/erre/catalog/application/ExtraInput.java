package ec.com.erre.catalog.application;

import ec.com.erre.catalog.domain.Extra;
import java.math.BigDecimal;
import java.util.UUID;

/** What a person provides to add or replace an extra of a dish. */
public record ExtraInput(String name, BigDecimal price, UUID recipeId, boolean active) {

    Extra toExtra(UUID id) {
        return new Extra(id, name, price, recipeId, active);
    }
}
