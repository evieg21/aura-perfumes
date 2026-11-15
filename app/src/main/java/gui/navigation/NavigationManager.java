package gui.navigation;

import java.io.IOException;
import java.net.URL;
import java.util.Objects;

import javafx.fxml.FXMLLoader;
import javafx.scene.Node;
import javafx.scene.layout.BorderPane;
import javafx.util.Callback;

public final class NavigationManager {

    private final BorderPane applicationShell;
    private final Callback<Class<?>, Object> controllerFactory;

    public NavigationManager(BorderPane applicationShell) {
        this(applicationShell, null);
    }

    /** Reuses the application's controller factory when loading a destination page. */
    public NavigationManager(BorderPane applicationShell, Callback<Class<?>, Object> controllerFactory) {
        this.applicationShell = Objects.requireNonNull(applicationShell);
        this.controllerFactory = controllerFactory;
    }

    public void navigateTo(String fxmlPath) {
        Objects.requireNonNull(fxmlPath);

        URL resource = NavigationManager.class.getResource(fxmlPath);

        if (resource == null) {
            throw new IllegalArgumentException(
                "FXML resource not found: " + fxmlPath
            );
        }

        try {
            FXMLLoader loader = new FXMLLoader(resource);
            if (controllerFactory != null) loader.setControllerFactory(controllerFactory);
            Node page = loader.load();
            applicationShell.setCenter(page);
        } catch (IOException exception) {
            throw new IllegalStateException(
                "Unable to load page: " + fxmlPath,
                exception
            );
        }
    }
}

