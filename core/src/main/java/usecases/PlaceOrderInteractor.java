package usecases;

import datatransferobjects.OrderItemRequest;
import datatransferobjects.PlaceOrderRequest;
import datatransferobjects.PlaceOrderResponse;
import entities.Customer;
import entities.FulfillmentType;
import entities.LoyaltyAccount;
import entities.Order;
import entities.OrderItem;
import entities.OrderStatus;
import entities.Product;
import entities.Stock;
import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.UUID;
import java.util.function.Function;

/**
 * U2 business logic for A3 Steps 15–16. Customer and loyalty lookup functions
 * temporarily supply current entities, returning null for missing records.
 * Product quantities are keyed by product UUID, giving one requested quantity
 * per product. Expected validation failures throw IllegalArgumentException.
 * The Step 17 handler adapts formal DTOs to these operations. This stage performs
 * no writes. Formal loyalty and transaction gateways remain deferred.
 */
public final class PlaceOrderInteractor implements PlaceOrderRequestHandler {
    private final Function<UUID, Customer> customerLookup;
    private final ProductRepository productRepository;
    private final StockRepository stockRepository;
    private final Function<UUID, LoyaltyAccount> loyaltyLookup;
    private final LoyaltyDiscountPolicy discountPolicy;

    /** Creates the interactor with read-only lookups and an explicit discount policy. */
    public PlaceOrderInteractor(Function<UUID, Customer> customerLookup,
                                ProductRepository productRepository, StockRepository stockRepository,
                                Function<UUID, LoyaltyAccount> loyaltyLookup, LoyaltyDiscountPolicy discountPolicy) {
        this.customerLookup = Objects.requireNonNull(customerLookup, "Customer lookup is required");
        this.productRepository = Objects.requireNonNull(productRepository, "Product repository is required");
        this.stockRepository = Objects.requireNonNull(stockRepository, "Stock repository is required");
        this.loyaltyLookup = Objects.requireNonNull(loyaltyLookup, "Loyalty lookup is required");
        this.discountPolicy = Objects.requireNonNull(discountPolicy, "Discount policy is required");
    }

    /**
     * Handles the UML request without persistence. Preview success describes a
     * completed calculation, with projected redeemed points and no order UUID.
     * Confirmation revalidates amounts but returns unsuccessful while awaiting
     * the future atomic commit gateway, with no order UUID or redeemed points.
     * Validation failures have null monetary values and zero redeemed points.
     * Expected IllegalArgumentException failures become responses. Unexpected
     * programming or infrastructure exceptions propagate to the caller.
     */
    @Override
    public PlaceOrderResponse handle(PlaceOrderRequest request) {
        if (request == null) {
            return new PlaceOrderResponse(false, null, null, null, null, 0, "Order request is required");
        }
        try {
            Map<UUID, Integer> quantities = new LinkedHashMap<>();
            for (OrderItemRequest item : request.getItems()) {
                int existing = quantities.getOrDefault(item.getProductId(), 0);
                if (item.getQuantity() > Integer.MAX_VALUE - existing) {
                    throw new IllegalArgumentException("Combined product quantity exceeds the integer range");
                }
                quantities.put(item.getProductId(), existing + item.getQuantity());
            }
            Preview result = preview(request.getCustomerId(), quantities, request.getPointsToRedeem());
            if (request.isConfirmed()) {
                return new PlaceOrderResponse(false, null, result.subtotal(), result.discount(), result.total(),
                    0, "Confirmation validated, awaiting atomic commit");
            }
            return new PlaceOrderResponse(true, null, result.subtotal(), result.discount(), result.total(),
                request.getPointsToRedeem(), "Preview calculated");
        } catch (IllegalArgumentException exception) {
            return new PlaceOrderResponse(false, null, null, null, null, 0, exception.getMessage());
        }
    }

    /** Validates current data and returns exact amounts without changing any entity. */
    public Preview preview(UUID customerId, Map<UUID, Integer> quantities, int points) {
        return validate(customerId, quantities, points).preview();
    }

    /**
     * Reloads current data and prepares a PENDING_CONFIRMATION order at version zero.
     * Quantities and points are deducted only from detached copies, retaining their
     * original versions for a later atomic commit. A plan is not a reservation or
     * a committed order. The future transaction gateway must recheck all versions
     * and commit the order, stock and optional account together without partial writes.
     */
    public ConfirmationPlan prepareConfirmation(UUID orderId, String orderNumber, UUID customerId,
                                                Map<UUID, Integer> quantities, int points,
                                                FulfillmentType fulfillmentType, String packagingInstructions,
                                                String deliveryNotes) {
        ValidatedOrder validated = validate(customerId, quantities, points);
        Preview preview = validated.preview();
        Order order = new Order(orderId, orderNumber, customerId, preview.items(), preview.subtotal(),
            preview.discount(), preview.total(), points, OrderStatus.PENDING_CONFIRMATION,
            fulfillmentType, packagingInstructions, deliveryNotes, null, null, 0);
        for (int index = 0; index < preview.items().size(); index++) {
            validated.stocks().get(index).decrease(preview.items().get(index).getQuantity());
        }
        LoyaltyAccount account = validated.account();
        if (points > 0) {
            account.redeemPoints(points);
        }
        return new ConfirmationPlan(order, validated.stocks(), points > 0 ? account : null);
    }

    private ValidatedOrder validate(UUID customerId, Map<UUID, Integer> quantities, int points) {
        if (customerId == null) {
            throw new IllegalArgumentException("Customer ID is required");
        }
        Customer customer = customerLookup.apply(customerId);
        if (customer == null) {
            throw new IllegalArgumentException("Unknown customer: " + customerId);
        }
        if (!customerId.equals(customer.getCustomerId())) {
            throw new IllegalArgumentException("Customer lookup returned a different customer");
        }
        if (quantities == null || quantities.isEmpty()) {
            throw new IllegalArgumentException("An order must contain at least one product");
        }
        if (points < 0) {
            throw new IllegalArgumentException("Redeemed points cannot be negative");
        }
        Map<UUID, Integer> requested = new LinkedHashMap<>(quantities);
        List<OrderItem> items = new ArrayList<>();
        List<Stock> stocks = new ArrayList<>();
        BigDecimal subtotal = BigDecimal.ZERO;
        for (Map.Entry<UUID, Integer> entry : requested.entrySet()) {
            UUID productId = entry.getKey();
            Integer quantity = entry.getValue();
            if (productId == null) {
                throw new IllegalArgumentException("Product ID is required");
            }
            if (quantity == null || quantity <= 0) {
                throw new IllegalArgumentException("Product quantity must be positive");
            }
            Product product = productRepository.findById(productId);
            if (product == null) {
                throw new IllegalArgumentException("Unknown product: " + productId);
            }
            if (!productId.equals(product.getProductId())) {
                throw new IllegalArgumentException("Product lookup returned a different product");
            }
            Stock storedStock = stockRepository.findByProductId(productId);
            if (storedStock == null) {
                throw new IllegalArgumentException("Missing stock for product: " + productId);
            }
            if (!productId.equals(storedStock.getProductId())) {
                throw new IllegalArgumentException("Stock does not belong to the requested product");
            }
            Stock stock = new Stock(storedStock.getId(), productId,
                storedStock.getAvailableQuantity(), storedStock.getVersion());
            if (quantity > stock.getAvailableQuantity()) {
                throw new IllegalArgumentException("Insufficient stock for product: " + productId);
            }
            OrderItem item = new OrderItem(UUID.randomUUID(), productId, quantity, product.getUnitPrice());
            items.add(item);
            stocks.add(stock);
            subtotal = subtotal.add(item.getLineTotal());
        }
        LoyaltyAccount storedAccount = loyaltyLookup.apply(customerId);
        LoyaltyAccount account = null;
        if (storedAccount != null) {
            if (!customerId.equals(storedAccount.getCustomerId())) {
                throw new IllegalArgumentException("Loyalty account does not belong to the customer");
            }
            account = new LoyaltyAccount(storedAccount.getId(), customerId,
                storedAccount.getPointsBalance(), storedAccount.getVersion());
        }
        if (points > 0 && (account == null || points > account.getPointsBalance())) {
            throw new IllegalArgumentException("Insufficient loyalty points");
        }
        BigDecimal discount = discountPolicy.calculateDiscount(points);
        if (discount == null || discount.signum() < 0) {
            throw new IllegalArgumentException("Loyalty discount must be nonnegative");
        }
        if (discount.compareTo(subtotal) > 0) {
            throw new IllegalArgumentException("Loyalty discount cannot exceed subtotal");
        }
        Preview preview = new Preview(items, subtotal, discount, subtotal.subtract(discount));
        return new ValidatedOrder(preview, stocks, account);
    }

    /** Temporary calculation result using immutable line items and exact amounts. */
    public record Preview(List<OrderItem> items, BigDecimal subtotal, BigDecimal discount, BigDecimal total) {
        /** Copies the supplied line collection. */
        public Preview {
            items = List.copyOf(items);
        }
    }

    /**
     * Temporary, uncommitted operation plan. Entities are caller-owned detached
     * copies and may be changed by the caller. The stock list itself is immutable.
     * A null account means that no loyalty write is needed for zero redemption.
     */
    public record ConfirmationPlan(Order order, List<Stock> stocks, LoyaltyAccount account) {
        /** Copies the supplied stock collection. */
        public ConfirmationPlan {
            stocks = List.copyOf(stocks);
        }
    }

    private record ValidatedOrder(Preview preview, List<Stock> stocks, LoyaltyAccount account) { }
}
