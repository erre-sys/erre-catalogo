package ec.com.erre.catalog.domain.port;

import ec.com.erre.catalog.domain.StockCopy;
import java.util.Collection;
import java.util.Map;
import java.util.UUID;

/** The copy of the stock of inventory, for the items that BATCH recipes produce. */
public interface StockCopyRepository {

    /** Those of the items that are in the copy. */
    Map<UUID, StockCopy> findByItems(Collection<UUID> itemIds);

    /**
     * Keeps the stock unless the copy already holds a newer one ({@code asOf}). Returns false when
     * it was older and nothing changed.
     */
    boolean save(StockCopy stock);
}
