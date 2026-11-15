package gui.navigation;

import java.io.IOException;
import java.net.URL;
import java.util.Objects;

import javafx.fxml.FXMLLoader;
import javafx.scene.Node;
import javafx.scene.layout.BorderPane;

public final class NavigationManager {

    private final BorderPane applicationShell;

    public NavigationManager(BorderPane applicationShell) {
        this.applicationShell = Objects.requireNonNull(applicationShell);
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
            Node page = FXMLLoader.load(resource);
            applicationShell.setCenter(page);
        } catch (IOException exception) {
            throw new IllegalStateException(
                "Unable to load page: " + fxmlPath,
                exception
            );
        }
    }
}

