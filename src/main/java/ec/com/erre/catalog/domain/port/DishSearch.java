package ec.com.erre.catalog.domain.port;

/**
 * The filters of the list of dishes; a null one does not filter.
 *
 * @param text part of the name, ignoring case and accents
 */
public record DishSearch(String text, Boolean published, Boolean active, Boolean available) {}
