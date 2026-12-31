package ec.com.erre.catalog.domain;

import java.util.HashSet;
import java.util.List;
import java.util.Locale;

/**
 * What a dish shows and how it is offered: everything but its recipe and its price, which change on
 * their own. Texts are already trimmed; an optional one is null, never blank.
 *
 * @param portionGrams only when the package differs from the portion of the recipe
 * @param soldOut marked sold out by hand
 */
public record DishDetails(
        String name,
        String description,
        Integer portionGrams,
        Integer heatingMinutes,
        String heatingMicrowave,
        String heatingStove,
        String storage,
        List<String> allergens,
        boolean featured,
        boolean published,
        boolean active,
        boolean soldOut) {

    public static final int NAME_MAX = 80;
    public static final int DESCRIPTION_MAX = 500;
    public static final int PORTION_GRAMS_MAX = 5000;
    public static final int HEATING_MINUTES_MAX = 120;
    public static final int TEXT_MAX = 300;
    public static final int ALLERGENS_MAX = 10;
    public static final int ALLERGEN_MAX = 60;

    public DishDetails {
        if (!fits(name, NAME_MAX)) {
            throw new IllegalArgumentException("Dish name is required, up to " + NAME_MAX);
        }
        optional(description, DESCRIPTION_MAX, "description");
        optional(heatingMicrowave, TEXT_MAX, "heating in the microwave");
        optional(heatingStove, TEXT_MAX, "heating on the stove");
        optional(storage, TEXT_MAX, "storage");
        if (portionGrams != null && (portionGrams < 1 || portionGrams > PORTION_GRAMS_MAX)) {
            throw new IllegalArgumentException("Dish portion is 1 to " + PORTION_GRAMS_MAX + " g");
        }
        if (heatingMinutes != null
                && (heatingMinutes < 0 || heatingMinutes > HEATING_MINUTES_MAX)) {
            throw new IllegalArgumentException(
                    "Dish heating is 0 to " + HEATING_MINUTES_MAX + " minutes");
        }
        allergens = allergens == null ? List.of() : List.copyOf(allergens);
        if (!validAllergens(allergens)) {
            throw new IllegalArgumentException(
                    "Up to " + ALLERGENS_MAX + " different allergens, each up to " + ALLERGEN_MAX);
        }
    }

    /** Up to the maximum, each one a text of its own, none repeated ignoring case. */
    public static boolean validAllergens(List<String> allergens) {
        if (allergens.size() > ALLERGENS_MAX) {
            return false;
        }
        var seen = new HashSet<String>();
        for (var allergen : allergens) {
            if (!fits(allergen, ALLERGEN_MAX) || !seen.add(allergen.toLowerCase(Locale.ROOT))) {
                return false;
            }
        }
        return true;
    }

    private static boolean fits(String text, int max) {
        return text != null && !text.isBlank() && text.length() <= max;
    }

    private static void optional(String text, int max, String what) {
        if (text != null && !fits(text, max)) {
            throw new IllegalArgumentException(
                    "Dish " + what + " must not be blank, up to " + max + " characters");
        }
    }
}
