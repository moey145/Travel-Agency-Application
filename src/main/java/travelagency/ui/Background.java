package travelagency.ui;

import java.util.concurrent.Callable;
import java.util.function.Consumer;
import javafx.concurrent.Task;
import travelagency.service.ValidationException;

/** Runs slow work without freezing the window. */
final class Background {

    private Background() {
    }

    /**
     * Runs work on another thread, then exactly one of the callbacks on the JavaFX thread.
     *
     * @param onInvalid receives the message when the work fails with a ValidationException
     */
    static <T> void run(Callable<T> work, Consumer<T> onDone, Consumer<String> onInvalid) {
        Task<T> task = new Task<>() {
            @Override
            protected T call() throws Exception {
                return work.call();
            }
        };
        task.setOnSucceeded(event -> onDone.accept(task.getValue()));
        task.setOnFailed(event -> {
            Throwable error = task.getException();
            if (error instanceof ValidationException) {
                onInvalid.accept(error.getMessage());
            } else {
                onInvalid.accept("Something went wrong. Try again.");
                System.getLogger(Background.class.getName())
                        .log(System.Logger.Level.ERROR, "Background work failed", error);
            }
        });
        Thread.ofPlatform().daemon().name("background").start(task);
    }
}
