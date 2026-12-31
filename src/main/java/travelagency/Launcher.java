package travelagency;

/**
 * Starts the app from the packaged jar. Java refuses to start a class that extends Application
 * when JavaFX is on the classpath, so the jar needs this separate entry point.
 */
public final class Launcher {

    private Launcher() {
    }

    public static void main(String[] args) {
        App.main(args);
    }
}
