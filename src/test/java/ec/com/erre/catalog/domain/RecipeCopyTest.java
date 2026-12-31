package ec.com.erre.catalog.domain;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;
import java.util.UUID;
import org.junit.jupiter.api.Test;

class RecipeCopyTest {

    private static final UUID ITEM = UUID.randomUUID();

    private static RecipeCopy batch(String portion, String unit) {
        return new RecipeCopy(
                UUID.randomUUID(),
                "Albóndigas",
                RecipeMode.BATCH,
                ITEM,
                new BigDecimal(portion),
                unit,
                List.of(),
                null,
                null,
                false,
                true,
                Instant.now());
    }

    private static StockCopy stock(String quantity, String unit) {
        return new StockCopy(ITEM, new BigDecimal(quantity), unit, Instant.now());
    }

    @Test
    void theWholePortionsInStockAreCounted() {
        var recipe = batch("250", "g");

        assertThat(recipe.portionsIn(stock("749.9", "g"))).isEqualTo(2);
        assertThat(recipe.portionsIn(stock("250", "g"))).isEqualTo(1);
        assertThat(recipe.portionsIn(stock("0", "g"))).isZero();
        assertThat(recipe.portionsIn(stock("-10", "g"))).isZero();
        assertThat(recipe.portionsIn(null)).isZero();
    }

    @Test
    void aStockInAnotherUnitCountsAsNoPortion() {
        assertThat(batch("250", "g").portionsIn(stock("1000", "ml"))).isZero();
    }

    @Test
    void theGramsOfThePortionOnlyWhenItIsWeighed() {
        assertThat(batch("250.4", "g").portionGrams()).isEqualTo(250);
        assertThat(batch("300", "ml").portionGrams()).isNull();
    }

    @Test
    void aRecipeMadeToOrderHasNoStockAndProducesNoItem() {
        var toOrder =
                new RecipeCopy(
                        UUID.randomUUID(),
                        "Queso",
                        RecipeMode.TO_ORDER,
                        null,
                        BigDecimal.ONE,
                        "unit",
                        List.of(),
                        null,
                        null,
                        true,
                        true,
                        Instant.now());

        assertThat(toOrder.portionsIn(stock("10", "unit"))).isNull();
        assertThatThrownBy(() ->
                        new RecipeCopy(
                                UUID.randomUUID(),
                                "Mal",
                                RecipeMode.TO_ORDER,
                                ITEM,
                                BigDecimal.ONE,
                                "unit",
                                List.of(),
                                null,
                                null,
                                true,
                                true,
                                Instant.now()))
                .isInstanceOf(IllegalArgumentException.class);
    }
}
