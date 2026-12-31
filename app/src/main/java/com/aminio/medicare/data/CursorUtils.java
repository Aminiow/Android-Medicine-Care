package com.aminio.medicare.data;

import android.database.Cursor;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.time.OffsetDateTime;
import java.time.ZoneOffset;
import java.time.format.DateTimeFormatter;

/** Null-safe cursor readers and format helpers shared by repositories. */
public final class CursorUtils {
    private CursorUtils() {}

    public static final DateTimeFormatter ISO_DATE = DateTimeFormatter.ISO_LOCAL_DATE;
    public static final DateTimeFormatter HHMM = DateTimeFormatter.ofPattern("HH:mm");

    public static boolean hasCol(Cursor c, String name) {
        return c.getColumnIndex(name) >= 0;
    }

    public static Long getLong(Cursor c, String name) {
        int i = c.getColumnIndex(name);
        if (i < 0 || c.isNull(i)) return null;
        return c.getLong(i);
    }

    public static Integer getInt(Cursor c, String name) {
        int i = c.getColumnIndex(name);
        if (i < 0 || c.isNull(i)) return null;
        return c.getInt(i);
    }

    public static String getString(Cursor c, String name) {
        int i = c.getColumnIndex(name);
        if (i < 0 || c.isNull(i)) return null;
        return c.getString(i);
    }

    public static boolean getBool(Cursor c, String name) {
        int i = c.getColumnIndex(name);
        return i >= 0 && !c.isNull(i) && c.getInt(i) != 0;
    }

    public static BigDecimal getDecimal(Cursor c, String name) {
        String s = getString(c, name);
        if (s == null || s.isEmpty()) return null;
        try { return new BigDecimal(s); } catch (NumberFormatException e) { return null; }
    }

    public static LocalDate getDate(Cursor c, String name) {
        String s = getString(c, name);
        if (s == null || s.isEmpty()) return null;
        return LocalDate.parse(s, ISO_DATE);
    }

    public static LocalTime getLocalTime(Cursor c, String name) {
        String s = getString(c, name);
        if (s == null || s.isEmpty()) return null;
        return LocalTime.parse(s, HHMM);
    }

    // ---- formatting for writes ----
    public static String fmtDate(LocalDate d) { return d == null ? null : d.format(ISO_DATE); }
    public static String fmtTime(LocalTime t) { return t == null ? null : t.format(HHMM); }
    public static String fmtDecimal(BigDecimal b) { return b == null ? null : b.toPlainString(); }

    /** Instant (epoch millis UTC) -> OffsetDateTime in UTC. */
    public static OffsetDateTime toUtc(long epochMillis) {
        return OffsetDateTime.ofInstant(java.time.Instant.ofEpochMilli(epochMillis), ZoneOffset.UTC);
    }
}
