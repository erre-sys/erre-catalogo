package ec.com.erre.catalog.domain;

/** How the recipe of a dish is made, as erre-recetas says. */
public enum RecipeMode {
    /** Produced ahead in batches (tandas): there is stock of it in inventory. */
    BATCH,
    /** Made when it is served (al momento): it has no stock. */
    TO_ORDER
}
