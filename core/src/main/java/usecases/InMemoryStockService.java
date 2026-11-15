package usecases;

import entities.Product;
import entities.Stock;
import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

/**
 * Temporary concrete storage for A3 Steps 15–16.
 * Stock snapshots prevent callers from changing stored quantities before saving.
 * All rejected requests throw IllegalArgumentException with a descriptive message.
 */
public final class InMemoryStockService {
    private final Map<UUID, Product> products = new HashMap<>();
    private final Map<UUID, Stock> stocks = new HashMap<>();

    /** Registers a product, rejecting null products and duplicate identifiers. */
    public synchronized void addProduct(Product product) {
        if (product == null) {
            throw new IllegalArgumentException("Product is required");
        }
        if (products.containsKey(product.getProductId())) {
            throw new IllegalArgumentException("Product already exists: " + product.getProductId());
        }
        products.put(product.getProductId(), product);
    }

    /** Registers one stock record per existing product with a unique stock UUID. */
    public synchronized void addStock(Stock stock) {
        if (stock == null) {
            throw new IllegalArgumentException("Stock is required");
        }
        findProduct(stock.getProductId());
        if (stocks.containsKey(stock.getProductId())) {
            throw new IllegalArgumentException("Stock already exists for product: " + stock.getProductId());
        }
        for (Stock existing : stocks.values()) {
            if (existing.getId().equals(stock.getId())) {
                throw new IllegalArgumentException("Stock ID already exists: " + stock.getId());
            }
        }
        stocks.put(stock.getProductId(), copy(stock));
    }

    /** Returns an existing product, rejecting null or unknown identifiers. */
    public synchronized Product findProduct(UUID productId) {
        if (productId == null) {
            throw new IllegalArgumentException("Product ID is required");
        }
        Product product = products.get(productId);
        if (product == null) {
            throw new IllegalArgumentException("Unknown product: " + productId);
        }
        return product;
    }

    /** Returns an independent stock snapshot for an existing product. */
    public synchronized Stock findStock(UUID productId) {
        findProduct(productId);
        Stock stock = stocks.get(productId);
        if (stock == null) {
            throw new IllegalArgumentException("Missing stock for product: " + productId);
        }
        return copy(stock);
    }

    /**
     * Saves an existing stock snapshot and advances its stored version.
     * Rejects changed stock identity, stale versions, and version overflow before writing.
     * Callers must retrieve a fresh snapshot before saving another adjustment.
     */
    public synchronized void saveStock(Stock stock) {
        if (stock == null) {
            throw new IllegalArgumentException("Stock is required");
        }
        Stock current = findStock(stock.getProductId());
        if (!current.getId().equals(stock.getId())) {
            throw new IllegalArgumentException("Stock ID does not match the registered product stock");
        }
        if (current.getVersion() != stock.getVersion()) {
            throw new IllegalArgumentException("Stock update conflicts with the stored version");
        }
        if (current.getVersion() == Long.MAX_VALUE) {
            throw new IllegalArgumentException("Stock version cannot be increased beyond Long.MAX_VALUE");
        }
        Stock updated = new Stock(current.getId(), current.getProductId(),
            stock.getAvailableQuantity(), current.getVersion() + 1);
        stocks.put(current.getProductId(), updated);
    }

    private static Stock copy(Stock stock) {
        return new Stock(stock.getId(), stock.getProductId(),
            stock.getAvailableQuantity(), stock.getVersion());
    }
}
