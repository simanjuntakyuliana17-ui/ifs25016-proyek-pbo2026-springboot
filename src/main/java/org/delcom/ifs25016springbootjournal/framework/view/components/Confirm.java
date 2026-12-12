package org.delcom.ifs25016springbootjournal.framework.view.components;

import com.vaadin.flow.component.confirmdialog.ConfirmDialog;

/** Dialog konfirmasi untuk aksi yang tidak bisa dibatalkan (hapus, ubah role, keluar). */
public final class Confirm {

    private Confirm() {
    }

    /**
     * @param danger true untuk aksi destruktif: tombol konfirmasi berwarna merah
     */
    public static void ask(String header, String text, String confirmLabel, boolean danger, Runnable onConfirm) {
        ConfirmDialog dialog = new ConfirmDialog();
        dialog.setHeader(header);
        dialog.setText(text);
        dialog.setCancelable(true);
        dialog.setCancelText("Batal");
        dialog.setConfirmText(confirmLabel);
        dialog.setConfirmButtonTheme(danger ? "error primary" : "primary");
        dialog.addConfirmListener(event -> onConfirm.run());
        dialog.open();
    }
}
