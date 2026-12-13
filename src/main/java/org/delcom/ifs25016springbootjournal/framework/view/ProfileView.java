package org.delcom.ifs25016springbootjournal.framework.view;

import com.vaadin.flow.component.UI;
import com.vaadin.flow.component.checkbox.Checkbox;
import com.vaadin.flow.component.timepicker.TimePicker;
import org.delcom.ifs25016springbootjournal.framework.view.components.BrowserActions;
import java.time.LocalTime;
import com.vaadin.flow.component.avatar.Avatar;
import com.vaadin.flow.component.avatar.AvatarVariant;
import com.vaadin.flow.component.button.Button;
import com.vaadin.flow.component.dialog.Dialog;
import com.vaadin.flow.component.html.Div;
import com.vaadin.flow.component.html.Image;
import com.vaadin.flow.component.html.Paragraph;
import com.vaadin.flow.component.icon.VaadinIcon;
import com.vaadin.flow.component.textfield.PasswordField;
import com.vaadin.flow.component.textfield.TextField;
import com.vaadin.flow.component.upload.Upload;
import com.vaadin.flow.router.PageTitle;
import com.vaadin.flow.router.Route;
import com.vaadin.flow.server.streams.UploadHandler;
import org.delcom.ifs25016springbootjournal.domain.entity.User;
import org.delcom.ifs25016springbootjournal.domain.exception.DomainException;
import org.delcom.ifs25016springbootjournal.framework.auth.AuthSession;
import org.delcom.ifs25016springbootjournal.framework.view.components.AbstractPage;
import org.delcom.ifs25016springbootjournal.framework.view.components.Confirm;
import org.delcom.ifs25016springbootjournal.framework.view.components.Toasts;
import org.delcom.ifs25016springbootjournal.framework.view.components.Widgets;
import org.delcom.ifs25016springbootjournal.usecase.ProfileUseCase;

@Route(value = "profile", layout = MainLayout.class)
@PageTitle("Profil · RefleksiKu")
public class ProfileView extends AbstractPage {

    private static final int MAX_PHOTO_BYTES = 2 * 1024 * 1024;
    private static final int ZOOM_BASE_PX = 420;

    private final ProfileUseCase profile;

    public ProfileView(AuthSession auth, ProfileUseCase profile) {
        super(auth);
        this.profile = profile;
    }

    @Override
    protected void render(User user) {
        add(pageHead("Profil", "Kelola nama, password, dan foto akunmu."));
        Div grid = new Div(photoCard(user), formCard(user));
        grid.addClassName("rk-profile");
        add(grid);
        Div reminder = reminderCard(user);
        reminder.getStyle().set("margin-top", "20px");
        add(reminder);
    }

    @SuppressWarnings("deprecation")
    private Div photoCard(User user) {
        Div box = new Div();
        box.addClassName("rk-photo");

        if (user.getPhotoPath() != null) {
            Image img = new Image(user.getPhotoPath(), "Foto profil " + user.getFullName());
            img.addClassName("rk-photo-img");
            img.getElement().setAttribute("title", "Klik untuk memperbesar");
            img.addClickListener(e -> openZoom(user));
            box.add(img);
        } else {
            Avatar avatar = new Avatar(user.getFullName());
            avatar.addThemeVariants(AvatarVariant.LUMO_XLARGE);
            box.add(avatar);
        }

        UI ui = UI.getCurrent();
        Upload upload = new Upload(UploadHandler.inMemory((metadata, data) -> ui.access(() -> {
            try {
                profile.updatePhoto(user.getId(), data, metadata.fileName());
                Toasts.success("Foto profil diperbarui.");
                MainLayout.refreshUser();
                reload();
            } catch (DomainException ex) {
                Toasts.error(ex.getMessage());
            }
        })));
        upload.setAcceptedFileTypes("image/png", "image/jpeg", "image/webp", "image/gif");
        upload.setMaxFiles(1);
        upload.setMaxFileSize(MAX_PHOTO_BYTES);
        upload.setUploadButton(Widgets.primary("Pilih foto", VaadinIcon.UPLOAD));
        upload.setDropLabel(new com.vaadin.flow.component.html.Span("atau seret foto ke sini"));
        upload.addFileRejectedListener(e ->
                Toasts.error("Foto ditolak. Gunakan gambar JPG, PNG, WebP, atau GIF maksimal 2 MB."));
        box.add(upload);

        if (user.getPhotoPath() != null) {
            Button remove = Widgets.danger("Hapus foto", VaadinIcon.TRASH);
            remove.addClickListener(e -> Confirm.ask("Hapus foto profil?",
                    "Fotomu akan dihapus dan diganti inisial namamu.", "Hapus", true, () -> {
                        try {
                            profile.removePhoto(user.getId());
                            Toasts.success("Foto profil dihapus.");
                            MainLayout.refreshUser();
                            reload();
                        } catch (DomainException ex) {
                            Toasts.error(ex.getMessage());
                        }
                    }));
            box.add(remove);
        }
        Paragraph hint = new Paragraph("Maksimal 2 MB. Format JPG, PNG, WebP, atau GIF.");
        hint.addClassName("rk-note");
        box.add(hint);
        return Widgets.card("Foto profil", null, box);
    }

    private Div formCard(User user) {
        TextField username = new TextField("Username");
        username.setValue(user.getUsername());
        username.setReadOnly(true);
        username.setHelperText("Username tidak dapat diubah.");

        TextField fullName = new TextField("Nama lengkap");
        fullName.setValue(user.getFullName());
        fullName.setMaxLength(100);
        fullName.setRequiredIndicatorVisible(true);

        PasswordField password = new PasswordField("Password baru");
        password.setHelperText("Kosongkan bila tidak ingin mengganti. Minimal 8 karakter.");
        PasswordField confirm = new PasswordField("Ulangi password baru");

        Button save = Widgets.primary("Simpan perubahan", VaadinIcon.CHECK);
        save.addClickListener(e -> {
            fullName.setInvalid(false);
            password.setInvalid(false);
            confirm.setInvalid(false);
            boolean valid = true;
            if (fullName.getValue().trim().length() < 2) {
                fullName.setInvalid(true);
                fullName.setErrorMessage("Nama lengkap wajib diisi (minimal 2 karakter).");
                valid = false;
            }
            String pw = password.getValue();
            if (!pw.isEmpty() && pw.length() < 8) {
                password.setInvalid(true);
                password.setErrorMessage("Password minimal 8 karakter.");
                valid = false;
            }
            if (!pw.equals(confirm.getValue())) {
                confirm.setInvalid(true);
                confirm.setErrorMessage("Konfirmasi password tidak sama.");
                valid = false;
            }
            if (!valid) {
                return;
            }
            try {
                profile.updateProfile(user.getId(), fullName.getValue(), pw);
                Toasts.success(pw.isEmpty() ? "Profil diperbarui." : "Profil dan password diperbarui.");
                MainLayout.refreshUser();
                reload();
            } catch (DomainException ex) {
                Toasts.error(ex.getMessage());
            }
        });

        Div form = new Div(username, fullName, password, confirm, save);
        form.addClassName("rk-form");
        return Widgets.card("Data akun", null, form);
    }

    private Div reminderCard(User user) {
        Checkbox enabled = new Checkbox("Ingatkan aku menulis setiap hari");
        enabled.setValue(user.isReminderEnabled());
        TimePicker time = new TimePicker("Jam pengingat");
        time.setStep(java.time.Duration.ofMinutes(15));
        time.setValue(user.getReminderTime());
        Paragraph hint = new Paragraph("Pengingat berupa notifikasi browser saat RefleksiKu terbuka di tab, dan banner di Beranda. "
                + "Browser akan meminta izin notifikasi saat kamu menyimpan.");
        hint.addClassName("rk-note");
        Button save = Widgets.primary("Simpan pengingat", VaadinIcon.BELL);
        save.addClickListener(e -> {
            try {
                LocalTime t = time.getValue() == null ? LocalTime.of(20, 0) : time.getValue();
                profile.updateReminder(user.getId(), enabled.getValue(), t);
                if (enabled.getValue()) {
                    BrowserActions.requestNotificationPermission();
                }
                Toasts.success(enabled.getValue() ? "Pengingat diaktifkan pukul " + t + "." : "Pengingat dimatikan.");
                MainLayout.refreshUser();
            } catch (DomainException ex) {
                Toasts.error(ex.getMessage());
            }
        });
        Div form = new Div(enabled, time, hint, save);
        form.addClassName("rk-form");
        return Widgets.card("Pengingat menulis", "Bantu dirimu menjaga kebiasaan menulis", form);
    }

    private void openZoom(User user) {
        Dialog dialog = new Dialog();
        dialog.setHeaderTitle("Foto profil");
        Image big = new Image(user.getPhotoPath(), "Foto profil " + user.getFullName());
        big.setWidth(ZOOM_BASE_PX + "px");
        Div wrap = new Div(big);
        wrap.addClassName("rk-zoom");
        dialog.add(wrap);

        boolean[] zoomed = {false};
        Button toggle = new Button("Perbesar", VaadinIcon.SEARCH_PLUS.create());
        toggle.addClickListener(e -> {
            zoomed[0] = !zoomed[0];
            big.setWidth((zoomed[0] ? Math.round(ZOOM_BASE_PX * 1.8) : ZOOM_BASE_PX) + "px");
            toggle.setText(zoomed[0] ? "Perkecil" : "Perbesar");
            toggle.setIcon((zoomed[0] ? VaadinIcon.SEARCH_MINUS : VaadinIcon.SEARCH_PLUS).create());
        });
        Button close = Widgets.tertiary("Tutup");
        close.addClickListener(e -> dialog.close());
        dialog.getFooter().add(toggle, close);
        dialog.open();
    }
}
