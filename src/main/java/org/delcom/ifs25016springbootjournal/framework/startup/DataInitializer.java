package org.delcom.ifs25016springbootjournal.framework.startup;

import org.delcom.ifs25016springbootjournal.adapter.ai.LexiconJournalAiService;
import org.delcom.ifs25016springbootjournal.domain.entity.User;
import org.delcom.ifs25016springbootjournal.domain.exception.DomainException;
import org.delcom.ifs25016springbootjournal.domain.repository.IJournalEntryRepository;
import org.delcom.ifs25016springbootjournal.domain.repository.IUserRepository;
import org.delcom.ifs25016springbootjournal.usecase.AuthUseCase;
import org.delcom.ifs25016springbootjournal.usecase.JournalUseCase;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.stereotype.Component;

import java.time.Clock;
import java.time.LocalDate;

/**
 * Berjalan sekali saat start: membuat akun admin dari ROOT_* bila belum ada, dan (opsional)
 * akun demo berisi contoh jurnal bila APP_SEED_DEMO=true.
 */
@Component
public class DataInitializer implements ApplicationRunner {

    private static final Logger LOG = LoggerFactory.getLogger(DataInitializer.class);
    static final String DEMO_USERNAME = "demo";
    static final String DEMO_PASSWORD = "demo12345";

    private final AuthUseCase auth;
    private final IUserRepository users;
    private final IJournalEntryRepository entries;
    private final Clock clock;
    private final String rootUsername;
    private final String rootFullName;
    private final String rootPassword;
    private final boolean seedDemo;

    public DataInitializer(AuthUseCase auth, IUserRepository users, IJournalEntryRepository entries, Clock clock,
                           @Value("${app.root.username:}") String rootUsername,
                           @Value("${app.root.full-name:Administrator}") String rootFullName,
                           @Value("${app.root.password:}") String rootPassword,
                           @Value("${app.seed-demo:false}") boolean seedDemo) {
        this.auth = auth;
        this.users = users;
        this.entries = entries;
        this.clock = clock;
        this.rootUsername = rootUsername;
        this.rootFullName = rootFullName;
        this.rootPassword = rootPassword;
        this.seedDemo = seedDemo;
    }

    @Override
    public void run(ApplicationArguments args) {
        seedAdmin();
        if (seedDemo) {
            seedDemoAccount();
        }
    }

    private void seedAdmin() {
        if (rootUsername == null || rootUsername.isBlank()) {
            LOG.warn("ROOT_USERNAME kosong: akun admin tidak dibuat. Isi ROOT_USERNAME dan ROOT_PASSWORD di .env.");
            return;
        }
        try {
            auth.ensureAdmin(rootUsername, rootFullName, rootPassword);
            LOG.info("Akun admin '{}' siap dipakai.", rootUsername.trim().toLowerCase());
        } catch (DomainException e) {
            LOG.error("Akun admin tidak dapat dibuat: {}", e.getMessage());
        }
    }

    private void seedDemoAccount() {
        if (users.findByUsername(DEMO_USERNAME).isPresent()) {
            return;
        }
        User demo = auth.register(DEMO_USERNAME, "Pengguna Demo", DEMO_PASSWORD);
        // Analisis demo memakai mesin lokal agar start-up tidak memanggil layanan AI eksternal.
        JournalUseCase local = new JournalUseCase(entries, new LexiconJournalAiService(), clock);
        LocalDate today = LocalDate.now(clock);
        String[][] samples = {
                {"Presentasi yang melelahkan", "Hari ini presentasi proyek akhir dan aku sangat cemas sejak pagi. Jantung deg-degan dan takut salah bicara di depan dosen."},
                {"Lega setelah presentasi", "Presentasinya berjalan lancar dan aku merasa lega, bersyukur, dan bangga pada diriku sendiri. Teman-teman juga memberi semangat."},
                {"Hari yang datar", "Pagi kuliah, siang mengerjakan tugas, sore pulang. Tidak ada kejadian yang menonjol hari ini."},
                {"Macet dan kesal", "Terjebak macet dua jam dan aku kesal sekali. Ditambah rapat dibatalkan mendadak, rasanya marah dan jengkel."},
                {"Sore yang tenang", "Sore ini aku duduk santai dengan teh hangat. Suasananya tenang dan damai, aku merasa nyaman dan rileks."},
                {"Rindu rumah", "Malam ini kesepian dan sedih. Aku rindu keluarga di rumah dan kadang ingin menangis tanpa alasan jelas."},
                {"Akhir pekan menyenangkan", "Jalan-jalan bersama teman, tertawa seharian. Aku senang dan bahagia, rasanya penuh semangat lagi."},
        };
        for (int i = 0; i < samples.length; i++) {
            LocalDate day = today.minusDays((long) samples.length - 1 - i);
            var entry = local.create(demo.getId(), samples[i][0], samples[i][1], day);
            local.analyze(demo.getId(), entry.getId(), false);
        }
        LOG.info("Akun demo dibuat: {} / {} ({} jurnal contoh).", DEMO_USERNAME, DEMO_PASSWORD, samples.length);
    }
}
