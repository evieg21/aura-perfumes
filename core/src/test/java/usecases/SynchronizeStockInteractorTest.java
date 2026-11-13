package usecases;

import entities.Product;
import entities.ProductCategory;
import entities.Stock;
import java.math.BigDecimal;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class SynchronizeStockInteractorTest {
    private UUID productId;
    private UUID stockId;
    private InMemoryStockService service;
    private SynchronizeStockInteractor interactor;

    @BeforeEach
    void setUp() {
        productId = UUID.randomUUID();
        stockId = UUID.randomUUID();
        service = new InMemoryStockService();
        service.addProduct(product(productId));
        service.addStock(new Stock(stockId, productId, 10, 4));
        interactor = new SynchronizeStockInteractor(service);
    }

    @Test
    void checkReturnsQuantityWithoutChangingStoredState() {
        assertEquals(10, interactor.checkStock(productId));
        assertEquals(10, interactor.checkStock(productId));
        assertStoredState(10, 4);
        assertEquals(stockId, service.findStock(productId).getId());
        assertEquals(productId, service.findProduct(productId).getProductId());
    }

    @Test
    void increasePersistsQuantityAndAdvancesStoredVersion() {
        assertEquals(15, interactor.increaseStock(productId, 5));
        assertStoredState(15, 5);
        assertEquals(17, interactor.increaseStock(productId, 2));
        assertStoredState(17, 6);
    }

    @Test
    void decreasePersistsQuantityIncludingZero() {
        assertEquals(7, interactor.decreaseStock(productId, 3));
        assertStoredState(7, 5);
        assertEquals(0, interactor.decreaseStock(productId, 7));
        assertStoredState(0, 6);
    }

    @Test
    void rejectsNonPositiveAdjustmentsWithoutChangingStoredState() {
        for (int quantity : new int[] {0, -1, Integer.MIN_VALUE}) {
            assertRejected(() -> interactor.increaseStock(productId, quantity));
            assertStoredState(10, 4);
            assertRejected(() -> interactor.decreaseStock(productId, quantity));
            assertStoredState(10, 4);
        }
    }

    @Test
    void rejectsInsufficientStockWithoutChangingStoredState() {
        assertRejected(() -> interactor.decreaseStock(productId, 11));
        assertStoredState(10, 4);
    }

    @Test
    void rejectsUnknownProductsForEveryOperation() {
        UUID unknown = UUID.randomUUID();
        assertRejected(() -> interactor.checkStock(unknown));
        assertRejected(() -> interactor.increaseStock(unknown, 1));
        assertRejected(() -> interactor.decreaseStock(unknown, 1));
        assertStoredState(10, 4);
    }

    @Test
    void rejectsNullProductIdentifiersForEveryOperation() {
        assertRejected(() -> interactor.checkStock(null));
        assertRejected(() -> interactor.increaseStock(null, 1));
        assertRejected(() -> interactor.decreaseStock(null, 1));
        assertStoredState(10, 4);
    }

    @Test
    void reportsMissingStockForEveryOperation() {
        UUID missingStock = UUID.randomUUID();
        service.addProduct(product(missingStock));
        IllegalArgumentException error = assertThrows(IllegalArgumentException.class,
            () -> interactor.checkStock(missingStock));
        assertTrue(error.getMessage().contains("Missing stock"));
        assertRejected(() -> interactor.increaseStock(missingStock, 1));
        assertRejected(() -> interactor.decreaseStock(missingStock, 1));
        assertStoredState(10, 4);
    }

    @Test
    void preventsOverflowAndPermitsExactIntegerLimit() {
        assertRejected(() -> interactor.increaseStock(productId, Integer.MAX_VALUE));
        assertStoredState(10, 4);
        assertEquals(Integer.MAX_VALUE,
            interactor.increaseStock(productId, Integer.MAX_VALUE - 10));
        assertRejected(() -> interactor.increaseStock(productId, 1));
        assertStoredState(Integer.MAX_VALUE, 5);
    }

    @Test
    void registrationAndRetrievalProtectStoredStockFromExternalMutation() {
        UUID otherId = UUID.randomUUID();
        service.addProduct(product(otherId));
        Stock supplied = new Stock(UUID.randomUUID(), otherId, 3, 0);
        service.addStock(supplied);
        supplied.increase(100);
        Stock retrieved = service.findStock(otherId);
        retrieved.decrease(3);
        assertEquals(3, interactor.checkStock(otherId));
        assertEquals(0, service.findStock(otherId).getVersion());
    }

    @Test
    void rejectsStaleSaveWithoutOverwritingSuccessfulUpdate() {
        Stock stale = service.findStock(productId);
        stale.decrease(5);
        interactor.increaseStock(productId, 2);
        assertRejected(() -> service.saveStock(stale));
        assertStoredState(12, 5);
    }

    @Test
    void enforcesUniqueProductsAndOneStockPerProduct() {
        assertRejected(() -> service.addProduct(product(productId)));
        assertRejected(() -> service.addStock(new Stock(UUID.randomUUID(), productId, 20, 0)));
        assertRejected(() -> service.addStock(new Stock(UUID.randomUUID(), UUID.randomUUID(), 20, 0)));
        UUID otherId = UUID.randomUUID();
        service.addProduct(product(otherId));
        assertRejected(() -> service.addStock(new Stock(stockId, otherId, 20, 0)));
        assertRejected(() -> service.findStock(otherId));
        assertStoredState(10, 4);
    }

    @Test
    void rejectsSaveWithIncorrectIdentityOrMissingAssociation() {
        assertRejected(() -> service.saveStock(new Stock(UUID.randomUUID(), productId, 20, 4)));
        UUID otherId = UUID.randomUUID();
        service.addProduct(product(otherId));
        assertRejected(() -> service.saveStock(new Stock(stockId, otherId, 20, 4)));
        assertRejected(() -> service.saveStock(new Stock(stockId, UUID.randomUUID(), 20, 4)));
        assertStoredState(10, 4);
    }

    @Test
    void rejectsNullServiceRecords() {
        assertRejected(() -> service.addProduct(null));
        assertRejected(() -> service.addStock(null));
        assertRejected(() -> service.saveStock(null));
        assertStoredState(10, 4);
    }

    @Test
    void failedSaveDoesNotPersistAdjustedQuantityWhenVersionIsExhausted() {
        UUID otherId = UUID.randomUUID();
        service.addProduct(product(otherId));
        service.addStock(new Stock(UUID.randomUUID(), otherId, 3, Long.MAX_VALUE));
        assertRejected(() -> interactor.increaseStock(otherId, 1));
        assertRejected(() -> interactor.decreaseStock(otherId, 1));
        assertEquals(3, interactor.checkStock(otherId));
        assertEquals(Long.MAX_VALUE, service.findStock(otherId).getVersion());
    }

    private void assertStoredState(int quantity, long version) {
        Stock stored = service.findStock(productId);
        assertEquals(quantity, stored.getAvailableQuantity());
        assertEquals(version, stored.getVersion());
    }

    private static void assertRejected(org.junit.jupiter.api.function.Executable operation) {
        IllegalArgumentException error = assertThrows(IllegalArgumentException.class, operation);
        assertNotNull(error.getMessage());
        assertFalse(error.getMessage().isBlank());
    }

    private static Product product(UUID id) {
        return new Product(id, "Aura", ProductCategory.PERFUME, BigDecimal.TEN, null);
    }
}
