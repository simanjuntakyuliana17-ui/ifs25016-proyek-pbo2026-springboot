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

    @Override
    public void configurePage(AppShellSettings settings) {
        PageHead.apply(settings);
    }

    public static void main(String[] args) {
        // Muat .env dari folder kerja (root proyek saat dijalankan dari IntelliJ / mvn).
        DotEnv.loadIntoSystemProperties(Path.of(".env"));
        SpringApplication.run(App.class, args);
    }
}
