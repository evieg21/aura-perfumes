package gui;

import application.DemoInventory;
import controller.BoutiqueOrderController;
import gui.boutique.BoutiqueOrdersFXController;
import repositories.DatabaseBoutiqueOrderRepository;
import repositories.DatabaseBoutiqueEmployeeRepository;
import usecases.ProcessBoutiqueOrderInteractor;
import database.SQLiteDatabaseInitializer;
import gui.navigation.ApplicationShellController;
import gui.stock.StockDashboardModel;
import gui.stock.StockDashboardService;
import gui.stock.StockFXController;
import inventory.RepositoryInventoryQuery;
import java.util.UUID;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import repositories.DatabaseProductRepository;
import repositories.DatabaseStockRepository;
import usecases.SynchronizeStockInteractor;

/** Owns the GUI session's shared repositories, U1 boundary, and background worker. */
public final class GuiCompositionRoot implements AutoCloseable {
    /** Temporary presentation default; configure with -Daura.stock.lowThreshold=N. */
    public static final int DEFAULT_LOW_STOCK_THRESHOLD = 5;
    private final ExecutorService worker;
    private final DatabaseBoutiqueOrderRepository boutiqueOrders = new DatabaseBoutiqueOrderRepository();
    private final DatabaseBoutiqueEmployeeRepository boutiqueEmployees = new DatabaseBoutiqueEmployeeRepository();
    private final StockDashboardService stockDashboard;
    private final StockDashboardModel stockModel;

    /** Uses caller-owned session repositories so other use cases can share their state. */
    public GuiCompositionRoot(DatabaseProductRepository products, DatabaseStockRepository stocks,
                              ExecutorService worker, int lowStockThreshold) {
        this.worker = worker;
        try {
            SQLiteDatabaseInitializer.initialize();
        } catch (java.sql.SQLException exception) {
            throw new IllegalStateException("Unable to initialize boutique order storage", exception);
        }
        stockDashboard = new StockDashboardService(new RepositoryInventoryQuery(products, stocks),
            new SynchronizeStockInteractor(products, stocks), worker);
        stockModel = new StockDashboardModel(lowStockThreshold);
    }

    /** Reuses the existing console demonstration dataset, initialized once per GUI session. */
    public static GuiCompositionRoot demonstration() {
        DatabaseProductRepository products = new DatabaseProductRepository();
        DatabaseStockRepository stocks = new DatabaseStockRepository(products);
        DemoInventory.populate(products, stocks, UUID.randomUUID(), new UUID(0, 200));
        ExecutorService worker = Executors.newSingleThreadExecutor(
            Thread.ofPlatform().daemon().name("aura-inventory").factory());
        return new GuiCompositionRoot(products, stocks, worker,
            Integer.getInteger("aura.stock.lowThreshold", DEFAULT_LOW_STOCK_THRESHOLD));
    }

    /** Supplies injected controllers to every FXMLLoader in this GUI session. */
    public Object createController(Class<?> type) {
        if (type == BoutiqueOrdersFXController.class) {
            BoutiqueOrdersFXController view = new BoutiqueOrdersFXController(boutiqueOrders::findById);
            view.setController(new BoutiqueOrderController(
                new ProcessBoutiqueOrderInteractor(boutiqueOrders, boutiqueEmployees), view));
            return view;
        }
        if (type == StockFXController.class) return new StockFXController(stockDashboard, stockModel);
        if (type == ApplicationShellController.class) return new ApplicationShellController(this::createController);
        try {
            return type.getDeclaredConstructor().newInstance();
        } catch (ReflectiveOperationException exception) {
            throw new IllegalStateException("Unable to create GUI controller " + type.getName(), exception);
        }
    }

    /** Stops accepting background work when the application closes. */
    @Override
    public void close() { worker.shutdown(); }
}
