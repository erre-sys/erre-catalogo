package ec.com.erre.catalog.infrastructure.out.persistence;

import ec.com.erre.catalog.domain.StockCopy;
import ec.com.erre.catalog.domain.port.StockCopyRepository;
import java.sql.Timestamp;
import java.util.Collection;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Repository;

/** Adapter of the copy of stock, in SQL: an upsert that only replaces an older row. */
@Repository
class JdbcStockCopyRepository implements StockCopyRepository {

    private final JdbcClient jdbc;

    JdbcStockCopyRepository(JdbcClient jdbc) {
        this.jdbc = jdbc;
    }

    @Override
    public Map<UUID, StockCopy> findByItems(Collection<UUID> itemIds) {
        if (itemIds.isEmpty()) {
            return Map.of();
        }
        var byItem = new HashMap<UUID, StockCopy>();
        jdbc.sql("SELECT * FROM stock_copy WHERE item_id IN (:ids)")
                .param("ids", List.copyOf(itemIds))
                .query((row, number) ->
                        new StockCopy(
                                row.getObject("item_id", UUID.class),
                                row.getBigDecimal("quantity"),
                                row.getString("unit"),
                                row.getTimestamp("as_of").toInstant()))
                .list()
                .forEach(stock -> byItem.put(stock.itemId(), stock));
        return byItem;
    }

    @Override
    public boolean save(StockCopy stock) {
        return jdbc.sql(
                                """
                                INSERT INTO stock_copy (item_id, quantity, unit, as_of)
                                VALUES (:itemId, :quantity, :unit, :asOf)
                                ON CONFLICT (item_id) DO UPDATE SET
                                    quantity = EXCLUDED.quantity,
                                    unit = EXCLUDED.unit,
                                    as_of = EXCLUDED.as_of
                                WHERE stock_copy.as_of <= EXCLUDED.as_of
                                """)
                        .param("itemId", stock.itemId())
                        .param("quantity", stock.quantity())
                        .param("unit", stock.unit())
                        .param("asOf", Timestamp.from(stock.asOf()))
                        .update()
                == 1;
    }
}
