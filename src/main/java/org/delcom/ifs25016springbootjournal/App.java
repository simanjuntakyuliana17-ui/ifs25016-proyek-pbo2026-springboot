package org.delcom.ifs25016springbootjournal;

import com.vaadin.flow.component.dependency.StyleSheet;
import com.vaadin.flow.component.page.AppShellConfigurator;
import com.vaadin.flow.component.page.Meta;
import com.vaadin.flow.component.page.Push;
import com.vaadin.flow.server.AppShellSettings;
import com.vaadin.flow.theme.lumo.Lumo;
import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;

import java.nio.file.Path;
import java.util.Map;

/**
 * Titik masuk aplikasi RefleksiKu. {@code @Push} diperlukan agar hasil AI yang selesai di thread
 * latar langsung muncul di layar (loading indicator berubah menjadi hasil).
 */
@SpringBootApplication
@Push
@Meta(name = "description", content = "RefleksiKu: jurnal harian dan pelacak suasana hati dengan refleksi berbasis AI.")
@StyleSheet(Lumo.STYLESHEET)
@StyleSheet("styles.css")
public class App implements AppShellConfigurator {

    private static final String FONTS = "https://fonts.googleapis.com/css2?family=Fraunces:opsz,wght@9..144,500;"
            + "9..144,600&family=Inter:wght@400;500;600;700&display=swap";
    private static final String ICON = "data:image/svg+xml,%3Csvg xmlns='http://www.w3.org/2000/svg' "
            + "viewBox='0 0 32 32'%3E%3Crect width='32' height='32' rx='8' fill='%232563eb'/%3E%3C/svg%3E";

    @Override
    public void configurePage(AppShellSettings settings) {
        // media="print" membuat browser mengunduh font tanpa menunda tampilan, lalu diaktifkan setelah selesai.
        settings.addLink(FONTS, Map.of("rel", "stylesheet", "media", "print", "onload", "this.media='all'"));
        settings.addFavIcon("icon", ICON, "any");
    }

    public static void main(String[] args) {
        // Muat .env dari folder kerja (root proyek saat dijalankan dari IntelliJ / mvn).
        DotEnv.loadIntoSystemProperties(Path.of(".env"));
        SpringApplication.run(App.class, args);
    }
}
