package org.delcom.ifs25016springbootjournal.framework.view.components;

import com.vaadin.flow.component.UI;

import java.time.LocalTime;

/** Aksi di sisi browser: unduh berkas teks dan pengingat menulis lewat Notification API. */
public final class BrowserActions {

    private BrowserActions() {
    }

    /** Mengunduh {@code content} sebagai berkas lewat Blob; tanpa endpoint server tambahan. */
    public static void download(String filename, String mime, String content) {
        UI ui = UI.getCurrent();
        if (ui == null) {
            return;
        }
        ui.getPage().executeJs("""
                const blob = new Blob([$0], {type: $1 + ';charset=utf-8'});
                const url = URL.createObjectURL(blob);
                const a = document.createElement('a');
                a.href = url; a.download = $2;
                document.body.appendChild(a); a.click(); a.remove();
                setTimeout(() => URL.revokeObjectURL(url), 2000);
                """, content, mime, filename);
    }

    /**
     * Memasang pengingat harian di tab yang terbuka. Notifikasi muncul sekali per hari bila jam pengingat
     * sudah lewat, jurnal hari ini belum ditulis, dan izin notifikasi sudah diberikan.
     */
    public static void scheduleReminder(boolean enabled, LocalTime time, boolean wroteToday) {
        UI ui = UI.getCurrent();
        if (ui == null) {
            return;
        }
        ui.getPage().executeJs("""
                if (window.__rkReminder) { clearInterval(window.__rkReminder); window.__rkReminder = null; }
                if (!$0 || $2) { return; }
                const tick = () => {
                  if (!('Notification' in window) || Notification.permission !== 'granted') { return; }
                  const now = new Date();
                  const hhmm = String(now.getHours()).padStart(2, '0') + ':' + String(now.getMinutes()).padStart(2, '0');
                  const key = 'rk-reminded-' + now.toISOString().slice(0, 10);
                  let done = false;
                  try { done = localStorage.getItem(key) === '1'; } catch (e) { }
                  if (hhmm >= $1 && !done) {
                    new Notification('RefleksiKu', {body: 'Sudah waktunya menulis jurnal hari ini. Ceritakan harimu sebentar saja.'});
                    try { localStorage.setItem(key, '1'); } catch (e) { }
                  }
                };
                tick();
                window.__rkReminder = setInterval(tick, 60000);
                """, enabled, time.toString().substring(0, 5), wroteToday);
    }

    /** Meminta izin notifikasi browser; harus dipanggil dari klik pengguna. */
    public static void requestNotificationPermission() {
        UI ui = UI.getCurrent();
        if (ui != null) {
            ui.getPage().executeJs("if ('Notification' in window) { Notification.requestPermission(); }");
        }
    }
}
