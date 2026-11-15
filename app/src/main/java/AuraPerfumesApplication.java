import controller.StockController;
import controller.StockOutputBoundary;
import entities.Product;
import entities.ProductCategory;
import entities.Stock;
import java.io.PrintStream;
import java.math.BigDecimal;
import java.util.Objects;
import java.util.Scanner;
import java.util.UUID;
import presenter.StockPresenter;
import presenter.StockViewBoundary;
import repositories.DatabaseProductRepository;
import repositories.DatabaseStockRepository;
import usecases.StockRequestHandler;
import usecases.SynchronizeStockInteractor;
import view.ConsoleStockView;

/** Application composition root and console navigation for A3 Step 25. */
public final class AuraPerfumesApplication {
    private final Scanner input;
    private final PrintStream output;
    private final UUID sampleProductId;
    private final StockController stockController;

    /** Assembles a session using caller-owned streams that remain open. */
    public AuraPerfumesApplication(Scanner input, PrintStream output) {
        this(input, output, UUID.randomUUID());
    }

    /** Assembles the same session with a predictable sample UUID for integration tests. */
    AuraPerfumesApplication(Scanner input, PrintStream output, UUID sampleProductId) {
        this.input = Objects.requireNonNull(input, "Application input is required");
        this.output = Objects.requireNonNull(output, "Application output is required");
        this.sampleProductId = Objects.requireNonNull(sampleProductId, "Sample product UUID is required");

        DatabaseProductRepository products = new DatabaseProductRepository();
        DatabaseStockRepository stocks = new DatabaseStockRepository(products);
        Product product = new Product(sampleProductId, "Aura", ProductCategory.PERFUME,
            new BigDecimal("79.90"), null);
        products.addProduct(product);
        stocks.addStock(new Stock(UUID.randomUUID(), sampleProductId, 10, 0));

        StockRequestHandler handler = new SynchronizeStockInteractor(products, stocks);
        StockViewBoundary view = new ConsoleStockView(output);
        StockOutputBoundary presenter = new StockPresenter(view);
        stockController = new StockController(handler, presenter, input, output);
    }

    /** Runs the main menu, preserving the U1 session between submenu visits. */
    public void run() {
        output.println("Sample product UUID = " + sampleProductId);
        output.println("Sample product name = Aura, initial quantity = 10");
        while (true) {
            output.println("=== Aura Perfumes ===\n1. Stock Management (U1)\n0. Exit");
            output.flush();
            if (!input.hasNextLine()) {
                output.println("Application closed.");
                return;
            }
            switch (input.nextLine().strip()) {
                case "1" -> stockController.run();
                case "0" -> {
                    output.println("Application closed.");
                    return;
                }
                default -> output.println("Invalid main-menu choice. Enter 1 for Stock Management or 0 to exit.");
            }
        }
    }

    /** Starts the application with a single Scanner shared by all active menus. */
    public static void main(String[] args) {
        new AuraPerfumesApplication(new Scanner(System.in), System.out).run();
    }
}
