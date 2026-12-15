package org.delcom.ifs25016springbootjournal;

import com.vaadin.flow.server.AppShellSettings;

import java.util.Map;

/** Isi {@code <head>} halaman: font yang dimuat tanpa menahan tampilan pertama, dan ikon tab. */
final class PageHead {

    static final String FONTS = "https://fonts.googleapis.com/css2?family=Fraunces:opsz,wght@9..144,500;"
            + "9..144,600&family=Inter:wght@400;500;600;700&display=swap";
    static final String ICON = "data:image/svg+xml,%3Csvg xmlns='http://www.w3.org/2000/svg' "
            + "viewBox='0 0 32 32'%3E%3Crect width='32' height='32' rx='8' fill='%232563eb'/%3E%3C/svg%3E";

    private PageHead() {
    }

    static void apply(AppShellSettings settings) {
        // media="print" membuat browser mengunduh font tanpa menunda tampilan, lalu diaktifkan setelah selesai.
        settings.addLink(FONTS, Map.of("rel", "stylesheet", "media", "print", "onload", "this.media='all'"));
        settings.addFavIcon("icon", ICON, "any");
    }
}
