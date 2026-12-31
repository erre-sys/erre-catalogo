package ec.com.erre.catalog.domain;

import java.text.Normalizer;
import java.util.Locale;

/** The slug of a dish: its name in lower case, without accents, with dashes between words. */
public final class Slugs {

    public static final int MAX = 60;

    private static final String FALLBACK = "plato";

    private Slugs() {}

    /** "Sánduche de Albóndigas" → {@code sanduche-de-albondigas}. */
    public static String of(String name) {
        var plain =
                Normalizer.normalize(name, Normalizer.Form.NFD)
                        .replaceAll("\\p{M}", "")
                        .toLowerCase(Locale.ROOT);
        var slug = new StringBuilder();
        boolean dash = false;
        for (int index = 0; index < plain.length() && slug.length() < MAX; index++) {
            char letter = plain.charAt(index);
            if ((letter >= 'a' && letter <= 'z') || (letter >= '0' && letter <= '9')) {
                if (dash && !slug.isEmpty()) {
                    slug.append('-');
                }
                slug.append(letter);
                dash = false;
            } else {
                dash = true;
            }
        }
        var result = slug.length() > MAX ? slug.substring(0, MAX) : slug.toString();
        if (result.endsWith("-")) {
            result = result.substring(0, result.length() - 1);
        }
        return result.isEmpty() ? FALLBACK : result;
    }

    /** The slug with a number, for the second dish with the same name: {@code lasana-2}. */
    public static String numbered(String slug, int number) {
        var suffix = "-" + number;
        var base =
                slug.length() + suffix.length() > MAX
                        ? slug.substring(0, MAX - suffix.length())
                        : slug;
        return base + suffix;
    }
}
