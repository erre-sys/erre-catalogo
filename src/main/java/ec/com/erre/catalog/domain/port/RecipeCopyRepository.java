package ec.com.erre.catalog.domain.port;

import ec.com.erre.catalog.domain.RecipeCopy;
import java.util.Collection;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;

/** The copy of the recipes of erre-recetas. */
public interface RecipeCopyRepository {

    Optional<RecipeCopy> findById(UUID id);

    /** Those of the ids that are in the copy. */
    Map<UUID, RecipeCopy> findByIds(Collection<UUID> ids);

    /** The active ones, by name. */
    List<RecipeCopy> findActive();

    /**
     * Keeps the recipe unless the copy already holds a newer one ({@code asOf}). Returns false when
     * it was older and nothing changed.
     */
    boolean save(RecipeCopy recipe);
}
