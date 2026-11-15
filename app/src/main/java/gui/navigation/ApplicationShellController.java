package gui.navigation;

import javafx.fxml.FXML;
import javafx.scene.layout.BorderPane;

public final class ApplicationShellController {

    @FXML
    private BorderPane contentContainer;

    private NavigationManager navigationManager;

    @FXML
    private void initialize() {
        navigationManager = new NavigationManager(contentContainer);
        showHome();
    }

    @FXML
    private void showHome() {
        navigationManager.navigateTo("/gui/fxml/home.fxml");
    }

    @FXML
    private void showStock() {
        navigationManager.navigateTo("/gui/fxml/stock.fxml");
    }

    @FXML
    private void showOrders() {
        navigationManager.navigateTo("/gui/fxml/orders.fxml");
    }

    @FXML
    private void showConsultations() {
        System.out.println("Navigation vers Place Order");
        navigationManager.navigateTo("/gui/fxml/consultations.fxml");
    }

    @FXML
    private void showBoutiqueOrders() {
        navigationManager.navigateTo("/gui/fxml/boutique-orders.fxml");
    }
}

