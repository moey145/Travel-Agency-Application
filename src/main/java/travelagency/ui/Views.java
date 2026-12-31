package travelagency.ui;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.net.URL;
import java.util.Objects;
import javafx.fxml.FXMLLoader;
import javafx.scene.Parent;

/** Loads FXML views and other files bundled with the app. */
public final class Views {

    private static final String ROOT = "/travelagency/";

    private Views() {
    }

    /** Loads a view, using the given object as its controller. */
    public static Parent load(String name, Object controller) {
        FXMLLoader loader = new FXMLLoader(url("views/" + name + ".fxml"));
        loader.setControllerFactory(type -> controller);
        try {
            return loader.load();
        } catch (IOException e) {
            throw new UncheckedIOException("Could not load the view " + name, e);
        }
    }

    public static String stylesheet() {
        return resource("style.css");
    }

    public static String resource(String path) {
        return url(path).toExternalForm();
    }

    private static URL url(String path) {
        return Objects.requireNonNull(Views.class.getResource(ROOT + path), path);
    }
}
