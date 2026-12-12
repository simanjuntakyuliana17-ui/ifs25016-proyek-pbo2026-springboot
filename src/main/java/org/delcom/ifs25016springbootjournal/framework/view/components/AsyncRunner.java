package org.delcom.ifs25016springbootjournal.framework.view.components;

import com.vaadin.flow.component.UI;
import org.delcom.ifs25016springbootjournal.domain.exception.DomainException;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.stereotype.Component;

import java.util.concurrent.CompletableFuture;
import java.util.concurrent.ExecutorService;
import java.util.function.Consumer;
import java.util.function.Supplier;

/**
 * Menjalankan pekerjaan lambat (panggilan AI) di thread latar lalu memberi hasilnya ke UI lewat
 * {@code ui.access}. Selama menunggu, pemanggil menampilkan loading indicator.
 */
@Component
public class AsyncRunner {

    private static final Logger LOG = LoggerFactory.getLogger(AsyncRunner.class);

    private final ExecutorService executor;

    public AsyncRunner(@Qualifier("aiExecutor") ExecutorService executor) {
        this.executor = executor;
    }

    /**
     * @param onSuccess dipanggil di thread UI dengan hasil kerja
     * @param onError   dipanggil di thread UI dengan pesan yang aman ditampilkan ke pengguna
     * @param onFinally dipanggil di thread UI setelah salah satu di atas (untuk menyembunyikan loading)
     */
    public <T> void run(UI ui, Supplier<T> work, Consumer<T> onSuccess, Consumer<String> onError, Runnable onFinally) {
        CompletableFuture.supplyAsync(work, executor).whenComplete((result, error) -> {
            if (error != null) {
                Throwable cause = error.getCause() != null ? error.getCause() : error;
                LOG.warn("Pekerjaan latar gagal: {}", cause.toString());
                String message = cause instanceof DomainException
                        ? cause.getMessage()
                        : "Terjadi kesalahan tak terduga. Coba lagi.";
                access(ui, () -> {
                    onError.accept(message);
                    onFinally.run();
                });
                return;
            }
            access(ui, () -> {
                onSuccess.accept(result);
                onFinally.run();
            });
        });
    }

    private static void access(UI ui, Runnable action) {
        // ui.access melempar UIDetachedException bila pengguna sudah menutup halaman; itu normal.
        try {
            ui.access(action::run);
        } catch (RuntimeException e) {
            LOG.debug("UI sudah tidak aktif, hasil dibuang: {}", e.toString());
        }
    }
}
