package org.delcom.ifs25016springbootjournal.framework.view.components;

import com.vaadin.flow.component.notification.Notification;

/** Notifikasi singkat di pojok kanan atas. Pesan error tinggal lebih lama agar sempat dibaca. */
public final class Toasts {

    private Toasts() {
    }

    public static void success(String message) {
        show(message, 3500, "success");
    }

    public static void info(String message) {
        show(message, 4000, "primary");
    }

    public static void error(String message) {
        show(message, 7000, "error");
    }

    private static void show(String message, int durationMs, String theme) {
        Notification n = new Notification(message, durationMs, Notification.Position.TOP_END);
        n.addThemeName(theme);
        n.open();
    }
}
