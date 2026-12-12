package org.delcom.ifs25016springbootjournal.usecase;

import org.delcom.ifs25016springbootjournal.domain.entity.StreakBadge;
import org.delcom.ifs25016springbootjournal.domain.model.InsightModels.BadgeStatus;
import org.delcom.ifs25016springbootjournal.domain.model.InsightModels.Reminder;
import org.delcom.ifs25016springbootjournal.domain.model.InsightModels.StreakStats;
import org.delcom.ifs25016springbootjournal.domain.model.StreakCalculator;
import org.delcom.ifs25016springbootjournal.domain.repository.IJournalEntryRepository;

import java.time.Clock;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;

/** Streak menulis, lencana pencapaian, dan pengingat di beranda. */
public class StreakUseCase {

    private final IJournalEntryRepository entries;
    private final Clock clock;

    public StreakUseCase(IJournalEntryRepository entries, Clock clock) {
        this.entries = entries;
        this.clock = clock;
    }

    public StreakStats load(int userId) {
        LocalDate today = LocalDate.now(clock);
        List<LocalDate> dates = entries.findEntryDates(userId, IJournalEntryRepository.EARLIEST);

        int current = StreakCalculator.current(dates, today);
        int longest = StreakCalculator.longest(dates);
        boolean writtenToday = dates.contains(today);
        LocalDate last = dates.stream().max(LocalDate::compareTo).orElse(null);

        List<BadgeStatus> badges = new ArrayList<>();
        for (StreakBadge badge : StreakBadge.values()) {
            badges.add(new BadgeStatus(badge, longest >= badge.days()));
        }
        StreakBadge next = StreakBadge.nextAfter(current).orElse(null);
        int daysToNext = next == null ? 0 : next.days() - current;

        return new StreakStats(current, longest, writtenToday, last, next, daysToNext, badges,
                reminder(writtenToday, current, last));
    }

    private static Reminder reminder(boolean writtenToday, int current, LocalDate last) {
        if (writtenToday) {
            return Reminder.NONE;
        }
        if (current > 0) {
            return Reminder.KEEP_STREAK;
        }
        return last != null ? Reminder.RESTART : Reminder.WELCOME;
    }
}
