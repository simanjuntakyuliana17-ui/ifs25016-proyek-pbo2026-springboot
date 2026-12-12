package org.delcom.ifs25016springbootjournal.domain.model;

import org.delcom.ifs25016springbootjournal.domain.entity.JournalEntry;
import org.delcom.ifs25016springbootjournal.domain.entity.Mood;
import org.delcom.ifs25016springbootjournal.domain.entity.MoodSummary;
import org.delcom.ifs25016springbootjournal.domain.entity.User;

import java.time.LocalDate;
import java.util.List;
import java.util.Map;

/** Struktur data hasil use case yang siap ditampilkan (dashboard, daftar admin). */
public final class ViewModels {

    private ViewModels() {
    }

    /** Mood terakhir pada satu hari (untuk grafik). */
    public record DayMood(LocalDate date, Mood mood) {
    }

    public record DashboardData(long totalEntries,
                                long entriesThisWeek,
                                int streakDays,
                                Mood currentMood,
                                Mood dominantMood,
                                Map<Mood, Long> distribution,
                                List<DayMood> timeline,
                                List<JournalEntry> recent,
                                MoodSummary latestSummary) {
    }

    /** Ringkasan akun untuk halaman admin. Isi jurnal sengaja tidak disertakan (privasi). */
    public record UserOverview(User user, long entryCount, Mood dominantMood) {
    }
}
