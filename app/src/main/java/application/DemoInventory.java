package application;

import entities.Product;
import entities.ProductCategory;
import entities.Stock;
import java.math.BigDecimal;
import java.util.UUID;
import repositories.DatabaseProductRepository;
import repositories.DatabaseStockRepository;

/** Existing console demonstration inventory, shared by application bootstraps. */
public final class DemoInventory {
    private DemoInventory() { }

    /** Seeds the existing two demonstration products into the supplied session stores. */
    public static void populate(DatabaseProductRepository products, DatabaseStockRepository stocks,
                                UUID perfumeId, UUID candleId) {
        products.addProduct(new Product(perfumeId, "Aura", ProductCategory.PERFUME,
            new BigDecimal("79.90"), null));
        stocks.addStock(new Stock(UUID.randomUUID(), perfumeId, 10, 0));
        products.addProduct(new Product(candleId, "Aura Candle", ProductCategory.SCENTED_CANDLE,
            new BigDecimal("24.50"), null));
        stocks.addStock(new Stock(UUID.randomUUID(), candleId, 20, 0));
    }
}
