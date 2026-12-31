package ec.com.erre.catalog.infrastructure.in.rest;

import ec.com.erre.catalog.application.ExtraInput;
import ec.com.erre.catalog.application.InvalidFieldException;
import ec.com.erre.catalog.application.NewDish;
import ec.com.erre.catalog.domain.DishDetails;
import ec.com.erre.catalog.domain.Extra;
import ec.com.erre.catalog.domain.Price;
import ec.com.erre.catalog.domain.VatRate;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;
import java.math.BigDecimal;
import java.util.List;
import java.util.UUID;

/**
 * Bodies of the requests on dishes (contract: {@code DishCreate}, {@code DishUpdate}, {@code
 * PriceChange}, {@code ExtraInput}). Unknown fields are rejected. Texts are trimmed; a missing
 * optional one is cleared.
 */
final class DishRequests {

    private DishRequests() {}

    record HeatingRequest(
            @Pattern(regexp = ApiPatterns.NOT_BLANK, message = "{heating.invalid}")
                    @Size(max = DishDetails.TEXT_MAX, message = "{heating.invalid}")
                    String microwave,
            @Pattern(regexp = ApiPatterns.NOT_BLANK, message = "{heating.invalid}")
                    @Size(max = DishDetails.TEXT_MAX, message = "{heating.invalid}")
                    String stove) {}

    record DishCreateRequest(
            @NotNull(message = "{field.required}")
                    @Pattern(regexp = ApiPatterns.NOT_BLANK, message = "{dish.name.invalid}")
                    @Size(max = DishDetails.NAME_MAX, message = "{dish.name.invalid}")
                    String name,
            @Pattern(regexp = ApiPatterns.NOT_BLANK, message = "{description.invalid}")
                    @Size(max = DishDetails.DESCRIPTION_MAX, message = "{description.invalid}")
                    String description,
            @NotNull(message = "{field.required}") UUID recipeId,
            @NotNull(message = "{field.required}")
                    @Pattern(regexp = ApiPatterns.MONEY, message = "{price.invalid}")
                    String price,
            @NotNull(message = "{field.required}") Integer vatRate,
            @Min(value = 1, message = "{portionGrams.invalid}")
                    @Max(value = DishDetails.PORTION_GRAMS_MAX, message = "{portionGrams.invalid}")
                    Integer portionGrams,
            @Min(value = 0, message = "{heatingMinutes.invalid}")
                    @Max(
                            value = DishDetails.HEATING_MINUTES_MAX,
                            message = "{heatingMinutes.invalid}")
                    Integer heatingMinutes,
            @Valid HeatingRequest heating,
            @Pattern(regexp = ApiPatterns.NOT_BLANK, message = "{storage.invalid}")
                    @Size(max = DishDetails.TEXT_MAX, message = "{storage.invalid}")
                    String storage,
            @Size(max = DishDetails.ALLERGENS_MAX, message = "{allergens.invalid}")
                    List<
                                    @NotNull(message = "{allergens.invalid}")
                                    @Pattern(
                                            regexp = ApiPatterns.NOT_BLANK,
                                            message = "{allergens.invalid}")
                                    @Size(
                                            max = DishDetails.ALLERGEN_MAX,
                                            message = "{allergens.invalid}")
                                    String>
                            allergens,
            Boolean featured,
            Boolean published) {

        NewDish toNewDish() {
            return new NewDish(
                    recipeId,
                    details(
                            name,
                            description,
                            portionGrams,
                            heatingMinutes,
                            heating,
                            storage,
                            allergens,
                            Boolean.TRUE.equals(featured),
                            Boolean.TRUE.equals(published),
                            true,
                            false),
                    priceOf(price, vatRate));
        }
    }

    record DishUpdateRequest(
            @NotNull(message = "{field.required}")
                    @Pattern(regexp = ApiPatterns.NOT_BLANK, message = "{dish.name.invalid}")
                    @Size(max = DishDetails.NAME_MAX, message = "{dish.name.invalid}")
                    String name,
            @Pattern(regexp = ApiPatterns.NOT_BLANK, message = "{description.invalid}")
                    @Size(max = DishDetails.DESCRIPTION_MAX, message = "{description.invalid}")
                    String description,
            @Min(value = 1, message = "{portionGrams.invalid}")
                    @Max(value = DishDetails.PORTION_GRAMS_MAX, message = "{portionGrams.invalid}")
                    Integer portionGrams,
            @Min(value = 0, message = "{heatingMinutes.invalid}")
                    @Max(
                            value = DishDetails.HEATING_MINUTES_MAX,
                            message = "{heatingMinutes.invalid}")
                    Integer heatingMinutes,
            @Valid HeatingRequest heating,
            @Pattern(regexp = ApiPatterns.NOT_BLANK, message = "{storage.invalid}")
                    @Size(max = DishDetails.TEXT_MAX, message = "{storage.invalid}")
                    String storage,
            @Size(max = DishDetails.ALLERGENS_MAX, message = "{allergens.invalid}")
                    List<
                                    @NotNull(message = "{allergens.invalid}")
                                    @Pattern(
                                            regexp = ApiPatterns.NOT_BLANK,
                                            message = "{allergens.invalid}")
                                    @Size(
                                            max = DishDetails.ALLERGEN_MAX,
                                            message = "{allergens.invalid}")
                                    String>
                            allergens,
            @NotNull(message = "{field.required}") Boolean featured,
            @NotNull(message = "{field.required}") Boolean published,
            @NotNull(message = "{field.required}") Boolean active,
            @NotNull(message = "{field.required}") Boolean soldOut) {

        DishDetails toDetails() {
            return details(
                    name,
                    description,
                    portionGrams,
                    heatingMinutes,
                    heating,
                    storage,
                    allergens,
                    featured,
                    published,
                    active,
                    soldOut);
        }
    }

    record PriceChangeRequest(
            @NotNull(message = "{field.required}")
                    @Pattern(regexp = ApiPatterns.MONEY, message = "{price.invalid}")
                    String price,
            @NotNull(message = "{field.required}") Integer vatRate) {

        Price toPrice() {
            return priceOf(price, vatRate);
        }
    }

    record ExtraRequest(
            @NotNull(message = "{field.required}")
                    @Pattern(regexp = ApiPatterns.NOT_BLANK, message = "{extra.name.invalid}")
                    @Size(max = Extra.NAME_MAX, message = "{extra.name.invalid}")
                    String name,
            @NotNull(message = "{field.required}")
                    @Pattern(regexp = ApiPatterns.MONEY, message = "{price.invalid}")
                    String price,
            UUID recipeId,
            @NotNull(message = "{field.required}") Boolean active) {

        ExtraInput toInput() {
            return new ExtraInput(name.strip(), amountOf(price), recipeId, active);
        }
    }

    private static DishDetails details(
            String name,
            String description,
            Integer portionGrams,
            Integer heatingMinutes,
            HeatingRequest heating,
            String storage,
            List<String> allergens,
            boolean featured,
            boolean published,
            boolean active,
            boolean soldOut) {
        var cleanAllergens =
                allergens == null
                        ? List.<String>of()
                        : allergens.stream().map(String::strip).toList();
        if (!DishDetails.validAllergens(cleanAllergens)) {
            throw new InvalidFieldException("allergens", "allergens.repeated");
        }
        return new DishDetails(
                name.strip(),
                strip(description),
                portionGrams,
                heatingMinutes,
                heating == null ? null : strip(heating.microwave()),
                heating == null ? null : strip(heating.stove()),
                strip(storage),
                cleanAllergens,
                featured,
                published,
                active,
                soldOut);
    }

    /** The pattern of the request already checked it is a number with up to two decimals. */
    private static BigDecimal amountOf(String text) {
        var value = new BigDecimal(text);
        if (!Price.isValid(value)) {
            throw new InvalidFieldException("price", "price.invalid");
        }
        return value;
    }

    private static Price priceOf(String text, Integer vatRate) {
        var amount = amountOf(text);
        if (vatRate != VatRate.ZERO.percent() && vatRate != VatRate.STANDARD.percent()) {
            throw new InvalidFieldException("vatRate", "vatRate.invalid");
        }
        return new Price(amount, VatRate.of(vatRate));
    }

    private static String strip(String text) {
        return text == null ? null : text.strip();
    }
}
