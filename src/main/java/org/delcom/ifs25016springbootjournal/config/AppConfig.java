package org.delcom.ifs25016springbootjournal.config;

import org.delcom.ifs25016springbootjournal.adapter.ai.LexiconJournalAiService;
import org.delcom.ifs25016springbootjournal.adapter.ai.OpenAiJournalAiService;
import org.delcom.ifs25016springbootjournal.adapter.repository.jdbc.JdbcComfortItemRepository;
import org.delcom.ifs25016springbootjournal.adapter.repository.jdbc.JdbcJournalEntryRepository;
import org.delcom.ifs25016springbootjournal.adapter.repository.jdbc.JdbcMoodSummaryRepository;
import org.delcom.ifs25016springbootjournal.adapter.repository.jdbc.JdbcUserRepository;
import org.delcom.ifs25016springbootjournal.adapter.repository.jdbc.SchemaInitializer;
import org.delcom.ifs25016springbootjournal.adapter.storage.LocalFileStorage;
import org.delcom.ifs25016springbootjournal.domain.port.IFileStorage;
import org.delcom.ifs25016springbootjournal.domain.port.IJournalAiService;
import org.delcom.ifs25016springbootjournal.domain.port.IPasswordHasher;
import org.delcom.ifs25016springbootjournal.domain.repository.IComfortItemRepository;
import org.delcom.ifs25016springbootjournal.domain.repository.IJournalEntryRepository;
import org.delcom.ifs25016springbootjournal.domain.repository.IMoodSummaryRepository;
import org.delcom.ifs25016springbootjournal.domain.repository.IUserRepository;
import org.delcom.ifs25016springbootjournal.framework.auth.BcryptPasswordHasher;
import org.delcom.ifs25016springbootjournal.usecase.AdminUseCase;
import org.delcom.ifs25016springbootjournal.usecase.AuthUseCase;
import org.delcom.ifs25016springbootjournal.usecase.ComfortBoxUseCase;
import org.delcom.ifs25016springbootjournal.usecase.ExportUseCase;
import org.delcom.ifs25016springbootjournal.usecase.InsightsUseCase;
import org.delcom.ifs25016springbootjournal.usecase.DashboardUseCase;
import org.delcom.ifs25016springbootjournal.usecase.JournalUseCase;
import org.delcom.ifs25016springbootjournal.usecase.ProfileUseCase;
import org.delcom.ifs25016springbootjournal.usecase.WeeklySummaryUseCase;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.context.annotation.DependsOn;

import javax.sql.DataSource;
import java.nio.file.Path;
import java.time.Clock;
import java.time.DateTimeException;
import java.time.Duration;
import java.time.ZoneId;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

/**
 * Composition root: satu-satunya tempat yang tahu implementasi konkret tiap port.
 * Layer domain dan usecase tidak mengenal Spring, JDBC, maupun HTTP.
 */
@Configuration
public class AppConfig {

    private static final Logger LOG = LoggerFactory.getLogger(AppConfig.class);
    private static final long MAX_UPLOAD_BYTES = 2L * 1024 * 1024;

    @Bean
    public Clock clock(@Value("${app.timezone:Asia/Jakarta}") String timezone) {
        try {
            return Clock.system(ZoneId.of(timezone.trim()));
        } catch (DateTimeException e) {
            throw new IllegalStateException("APP_TIMEZONE tidak valid: '" + timezone
                    + "'. Contoh yang benar: Asia/Jakarta", e);
        }
    }

    @Bean
    public IPasswordHasher passwordHasher() {
        return new BcryptPasswordHasher();
    }

    @Bean
    public IFileStorage fileStorage(@Value("${app.upload-dir:uploads}") String uploadDir) {
        return new LocalFileStorage(Path.of(uploadDir), MAX_UPLOAD_BYTES);
    }

    // ---------------- database ----------------

    @Bean(initMethod = "initialize")
    public SchemaInitializer schemaInitializer(DataSource dataSource) {
        return new SchemaInitializer(dataSource);
    }

    @Bean
    @DependsOn("schemaInitializer")
    public IUserRepository userRepository(DataSource dataSource) {
        return new JdbcUserRepository(dataSource);
    }

    @Bean
    @DependsOn("schemaInitializer")
    public IJournalEntryRepository journalEntryRepository(DataSource dataSource) {
        return new JdbcJournalEntryRepository(dataSource);
    }

    @Bean
    @DependsOn("schemaInitializer")
    public IMoodSummaryRepository moodSummaryRepository(DataSource dataSource) {
        return new JdbcMoodSummaryRepository(dataSource);
    }

    @Bean
    @DependsOn("schemaInitializer")
    public IComfortItemRepository comfortItemRepository(DataSource dataSource) {
        return new JdbcComfortItemRepository(dataSource);
    }

    // ---------------- AI ----------------

    /**
     * Memakai API kompatibel OpenAI bila OPENAI_KEY terisi; bila kosong, memakai analisis lokal
     * berbasis kata kunci sehingga semua fitur tetap berfungsi tanpa internet.
     */
    @Bean
    public IJournalAiService journalAiService(
            @Value("${app.ai.endpoint:}") String endpoint,
            @Value("${app.ai.key:}") String key,
            @Value("${app.ai.model:gpt-4o-mini}") String model,
            @Value("${app.ai.timeout-seconds:45}") long timeoutSeconds) {
        if (key == null || key.isBlank()) {
            LOG.warn("OPENAI_KEY kosong: memakai analisis lokal berbasis kata kunci (tanpa AI eksternal).");
            return new LexiconJournalAiService();
        }
        LOG.info("Integrasi AI aktif. Model: {}", model);
        return new OpenAiJournalAiService(endpoint, key, model, Duration.ofSeconds(Math.max(5, timeoutSeconds)));
    }

    /** Thread terbatas untuk panggilan AI agar UI tidak terblokir dan beban tetap terkendali. */
    @Bean(destroyMethod = "shutdown")
    public ExecutorService aiExecutor() {
        return Executors.newFixedThreadPool(4, runnable -> {
            Thread t = new Thread(runnable, "ai-worker");
            t.setDaemon(true);
            return t;
        });
    }

    // ---------------- use case ----------------

    @Bean
    public AuthUseCase authUseCase(IUserRepository users, IPasswordHasher hasher, Clock clock) {
        return new AuthUseCase(users, hasher, clock);
    }

    @Bean
    public ProfileUseCase profileUseCase(IUserRepository users, IPasswordHasher hasher, IFileStorage storage) {
        return new ProfileUseCase(users, hasher, storage);
    }

    @Bean
    public JournalUseCase journalUseCase(IJournalEntryRepository entries, IJournalAiService ai, Clock clock) {
        return new JournalUseCase(entries, ai, clock);
    }

    @Bean
    public WeeklySummaryUseCase weeklySummaryUseCase(IJournalEntryRepository entries,
                                                     IMoodSummaryRepository summaries,
                                                     JournalUseCase journals, IJournalAiService ai, Clock clock) {
        return new WeeklySummaryUseCase(entries, summaries, journals, ai, clock);
    }

    @Bean
    public DashboardUseCase dashboardUseCase(IJournalEntryRepository entries, IMoodSummaryRepository summaries,
                                             Clock clock) {
        return new DashboardUseCase(entries, summaries, clock);
    }

    @Bean
    public AdminUseCase adminUseCase(IUserRepository users, IJournalEntryRepository entries,
                                     IMoodSummaryRepository summaries, IFileStorage storage) {
        return new AdminUseCase(users, entries, summaries, storage);
    }

    @Bean
    public InsightsUseCase insightsUseCase(IJournalEntryRepository entries, Clock clock) {
        return new InsightsUseCase(entries, clock);
    }

    @Bean
    public ExportUseCase exportUseCase(IJournalEntryRepository entries, Clock clock) {
        return new ExportUseCase(entries, clock);
    }

    @Bean
    public ComfortBoxUseCase comfortBoxUseCase(IComfortItemRepository items, IJournalEntryRepository entries,
                                               IJournalAiService ai, Clock clock) {
        return new ComfortBoxUseCase(items, entries, ai, clock);
    }
}
