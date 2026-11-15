package gui.stock;

import datatransferobjects.StockOperation;
import entities.ProductCategory;
import javafx.fxml.FXML;
import javafx.scene.control.ComboBox;
import javafx.scene.control.Spinner;
import javafx.scene.control.SpinnerValueFactory;
import javafx.scene.control.TableView;

/** Initializes the stock dashboard's presentation-only controls for GUI Task 3A. */
public final class StockFXController {
    @FXML
    private ComboBox<ProductCategory> categoryFilter;
    @FXML
    private ComboBox<StockOperation> adjustmentOperation;
    @FXML
    private Spinner<Integer> adjustmentQuantity;
    @FXML
    private TableView<?> inventoryTable;

    /** Sets available UI choices and table sizing while inventory remains unavailable. */
    @FXML
    private void initialize() {
        categoryFilter.getItems().setAll(ProductCategory.values());
        adjustmentOperation.getItems().setAll(StockOperation.INCREASE, StockOperation.DECREASE);
        adjustmentQuantity.setValueFactory(new SpinnerValueFactory.IntegerSpinnerValueFactory(
            1, Integer.MAX_VALUE, 1));
        inventoryTable.setColumnResizePolicy(TableView.CONSTRAINED_RESIZE_POLICY_FLEX_LAST_COLUMN);
    }
}
