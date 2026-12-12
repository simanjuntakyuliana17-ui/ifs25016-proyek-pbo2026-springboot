package org.delcom.ifs25016springbootjournal.usecase;

import org.delcom.ifs25016springbootjournal.domain.entity.JournalEntry;
import org.delcom.ifs25016springbootjournal.domain.exception.ValidationException;
import org.delcom.ifs25016springbootjournal.domain.model.Insights.ExportFile;
import org.delcom.ifs25016springbootjournal.domain.model.Insights.ExportFormat;
import org.delcom.ifs25016springbootjournal.domain.repository.IJournalEntryRepository;

import java.nio.charset.StandardCharsets;
import java.time.Clock;
import java.time.LocalDate;
import java.util.List;
import java.util.stream.Collectors;

/** Ekspor jurnal milik pengguna ke CSV, JSON, atau Markdown. */
public class ExportUseCase {

    private static final String BOM = "﻿";

    private final IJournalEntryRepository entries;
    private final Clock clock;

    public ExportUseCase(IJournalEntryRepository entries, Clock clock) {
        this.entries = entries;
        this.clock = clock;
    }

    /** @param from,to rentang tanggal inklusif; null berarti tanpa batas */
    public ExportFile export(int userId, ExportFormat format, LocalDate from, LocalDate to) {
        if (format == null) {
            throw new ValidationException("Pilih format ekspor.");
        }
        if (from != null && to != null && from.isAfter(to)) {
            throw new ValidationException("Tanggal awal tidak boleh setelah tanggal akhir.");
        }
        List<JournalEntry> list = entries.findByUserAndDateRange(userId,
                from == null ? IJournalEntryRepository.EARLIEST : from,
                to == null ? IJournalEntryRepository.LATEST : to);
        if (list.isEmpty()) {
            throw new ValidationException("Tidak ada jurnal pada rentang tersebut.");
        }
        String body = switch (format) {
            case CSV -> csv(list);
            case JSON -> json(list);
            case MARKDOWN -> markdown(list);
        };
        String name = "refleksiku-" + LocalDate.now(clock) + "." + format.extension();
        return new ExportFile(name, format.mime(), body.getBytes(StandardCharsets.UTF_8), list.size());
    }

    static String csv(List<JournalEntry> list) {
        StringBuilder sb = new StringBuilder(BOM);
        sb.append("tanggal,judul,mood,skor,kategori,tag,pemicu,isi,analisis,refleksi\n");
        for (JournalEntry e : list) {
            sb.append(cell(e.getEntryDate().toString())).append(',')
                    .append(cell(e.getTitle())).append(',')
                    .append(cell(e.isAnalyzed() ? e.getMood().name() : "")).append(',')
                    .append(cell(e.isAnalyzed() ? String.valueOf(e.scoreOrNull()) : "")).append(',')
                    .append(cell(e.getCategory() == null ? "" : e.getCategory().label())).append(',')
                    .append(cell(String.join("; ", e.tagList()))).append(',')
                    .append(cell(String.join("; ", e.allTriggers()))).append(',')
                    .append(cell(e.getContent())).append(',')
                    .append(cell(e.getMoodReason())).append(',')
                    .append(cell(e.getReflection())).append('\n');
        }
        return sb.toString();
    }

    /** Sel CSV aman: di-quote, dan diawali apostrof bila berawalan karakter rumus spreadsheet (CSV injection). */
    static String cell(String value) {
        String v = value == null ? "" : value;
        if (!v.isEmpty() && "=+-@\t\r".indexOf(v.charAt(0)) >= 0) {
            v = "'" + v;
        }
        return "\"" + v.replace("\"", "\"\"") + "\"";
    }

    static String json(List<JournalEntry> list) {
        String items = list.stream().map(e -> "  {"
                + "\"date\":" + q(e.getEntryDate().toString())
                + ",\"title\":" + q(e.getTitle())
                + ",\"content\":" + q(e.getContent())
                + ",\"mood\":" + (e.isAnalyzed() ? q(e.getMood().name()) : "null")
                + ",\"score\":" + (e.isAnalyzed() ? String.valueOf(e.scoreOrNull()) : "null")
                + ",\"category\":" + (e.getCategory() == null ? "null" : q(e.getCategory().name()))
                + ",\"tags\":" + arr(e.tagList())
                + ",\"triggers\":" + arr(e.allTriggers())
                + ",\"analysis\":" + q(e.getMoodReason())
                + ",\"reflection\":" + q(e.getReflection())
                + "}").collect(Collectors.joining(",\n"));
        return "[\n" + items + "\n]\n";
    }

    static String markdown(List<JournalEntry> list) {
        StringBuilder sb = new StringBuilder("# Jurnal RefleksiKu\n\n");
        for (JournalEntry e : list) {
            sb.append("## ").append(e.getEntryDate()).append(" - ").append(oneLine(e.getTitle())).append("\n\n");
            if (e.isAnalyzed()) {
                sb.append("**Mood:** ").append(e.getMood().name()).append(" (skor ").append(e.scoreOrNull()).append("/5)\n\n");
            }
            if (e.getCategory() != null) {
                sb.append("**Kategori:** ").append(e.getCategory().label()).append("\n\n");
            }
            if (!e.tagList().isEmpty()) {
                sb.append("**Tag:** ").append(e.tagList().stream().map(t -> "#" + t.replace(' ', '-')).collect(Collectors.joining(" "))).append("\n\n");
            }
            if (!e.allTriggers().isEmpty()) {
                sb.append("**Pemicu:** ").append(String.join(", ", e.allTriggers())).append("\n\n");
            }
            sb.append(e.getContent()).append("\n\n");
            if (e.getMoodReason() != null) {
                sb.append("> **Analisis AI:** ").append(oneLine(e.getMoodReason())).append("\n\n");
            }
            if (e.getReflection() != null) {
                sb.append("> **Refleksi:** ").append(oneLine(e.getReflection())).append("\n\n");
            }
            sb.append("---\n\n");
        }
        return sb.toString();
    }

    private static String oneLine(String s) {
        return s == null ? "" : s.replaceAll("\\s+", " ").trim();
    }

    private static String arr(List<String> items) {
        return items.stream().map(ExportUseCase::q).collect(Collectors.joining(",", "[", "]"));
    }

    private static String q(String s) {
        if (s == null) {
            return "null";
        }
        StringBuilder sb = new StringBuilder("\"");
        for (char c : s.toCharArray()) {
            switch (c) {
                case '"' -> sb.append("\\\"");
                case '\\' -> sb.append("\\\\");
                case '\n' -> sb.append("\\n");
                case '\r' -> sb.append("\\r");
                case '\t' -> sb.append("\\t");
                default -> {
                    if (c < 0x20) {
                        sb.append(String.format("\\u%04x", (int) c));
                    } else {
                        sb.append(c);
                    }
                }
            }
        }
        return sb.append('"').toString();
    }
}
