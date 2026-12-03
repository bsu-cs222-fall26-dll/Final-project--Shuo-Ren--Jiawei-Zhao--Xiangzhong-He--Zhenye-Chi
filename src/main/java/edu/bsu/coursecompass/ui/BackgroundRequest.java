package edu.bsu.coursecompass.ui;

import javafx.concurrent.Task;
import java.util.concurrent.Callable;
import java.util.function.Consumer;

/** Network calls run off the JavaFX thread; completion callbacks run on it. */
final class BackgroundRequest {
    private BackgroundRequest() { }
    static <T> void run(Callable<T> request, Consumer<T> success, Consumer<Throwable> failure) {
        Task<T> task = new Task<>() {
            @Override protected T call() throws Exception { return request.call(); }
        };
        task.setOnSucceeded(event -> success.accept(task.getValue()));
        task.setOnFailed(event -> failure.accept(task.getException()));
        Thread worker = new Thread(task, "coursecompass-canvas");
        worker.setDaemon(true);
        worker.start();
    }
}
