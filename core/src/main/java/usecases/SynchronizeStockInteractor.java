package usecases;

import entities.Product;
import entities.ProductCategory;
import entities.Stock;
import java.math.BigDecimal;
import java.util.Objects;
import java.util.UUID;

/**
 * U1 stock operations for A3 Steps 15–16 using a temporary concrete service.
 * Successful calls return the available quantity. Invalid requests consistently
 * throw IllegalArgumentException with a descriptive message and preserve storage.
 * Step 17 will adapt checkStock, increaseStock, and decreaseStock to
 * handle(StockRequest request) returning StockResponse.
 */
public final class SynchronizeStockInteractor {
    private final InMemoryStockService stockService;

    /** Creates an interactor using the supplied in-memory storage. */
    public SynchronizeStockInteractor(InMemoryStockService stockService) {
        this.stockService = Objects.requireNonNull(stockService, "Stock service is required");
    }

    /** Returns current stock without changing quantity or version. */
    public int checkStock(UUID productId) {
        return stockService.findStock(productId).getAvailableQuantity();
    }

    /** Adds a positive quantity, saves it, and returns the updated quantity. */
    public int increaseStock(UUID productId, int quantity) {
        synchronized (stockService) {
            Stock stock = stockService.findStock(productId);
            stock.increase(quantity);
            stockService.saveStock(stock);
            return stock.getAvailableQuantity();
        }
    }

    /** Removes a positive quantity, saves it, and returns the updated quantity. */
    public int decreaseStock(UUID productId, int quantity) {
        synchronized (stockService) {
            Stock stock = stockService.findStock(productId);
            stock.decrease(quantity);
            stockService.saveStock(stock);
            return stock.getAvailableQuantity();
        }
    }

    /** Demonstrates successful adjustments and rejection without partial changes. */
    public static void main(String[] args) {
        UUID productId = UUID.randomUUID();
        Product product = new Product(productId, "Aura", ProductCategory.PERFUME,
            new BigDecimal("79.90"), null);
        Stock stock = new Stock(UUID.randomUUID(), productId, 10, 0);
        InMemoryStockService service = new InMemoryStockService();
        service.addProduct(product);
        service.addStock(stock);
        SynchronizeStockInteractor interactor = new SynchronizeStockInteractor(service);

        System.out.println("Initial quantity = " + interactor.checkStock(productId));
        System.out.println("After increasing by 5 = " + interactor.increaseStock(productId, 5));
        System.out.println("After decreasing by 3 = " + interactor.decreaseStock(productId, 3));
        int before = interactor.checkStock(productId);
        try {
            interactor.decreaseStock(productId, 100);
            throw new IllegalStateException("Excessive decrease should have failed");
        } catch (IllegalArgumentException exception) {
            System.out.println("Rejected decrease by 100: " + exception.getMessage());
        }
        int after = interactor.checkStock(productId);
        System.out.println("Quantity after rejection = " + after);
        System.out.println("Stored quantity unchanged = " + (before == after));
        if (before != after) {
            throw new IllegalStateException("Rejected adjustment changed stored stock");
        }
    }
}
