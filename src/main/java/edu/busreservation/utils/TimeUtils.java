package edu.busreservation.utils;

import java.time.LocalDateTime;
import java.time.LocalTime;
import java.time.format.DateTimeFormatter;
import java.util.Locale;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/** Parsing and formatting of trip times and timestamps. */
public final class TimeUtils {

    private static final DateTimeFormatter DISPLAY = DateTimeFormatter.ofPattern("h:mm a", Locale.ENGLISH);
    private static final DateTimeFormatter STORE = DateTimeFormatter.ofPattern("HH:mm", Locale.ENGLISH);
    private static final DateTimeFormatter STAMP = DateTimeFormatter.ofPattern("dd MMM yyyy, h:mm a", Locale.ENGLISH);
    private static final Pattern FLEXIBLE = Pattern.compile("^(\\d{1,2}):(\\d{2})(AM|PM)?$");

    private TimeUtils() {
    }

    /** "6:30 AM" */
    public static String display(LocalTime time) {
        return DISPLAY.format(time);
    }

    /** "06:30" - the format kept in the database. */
    public static String store(LocalTime time) {
        return STORE.format(time);
    }

    public static LocalTime fromStore(String text) {
        return LocalTime.parse(text, STORE);
    }

    public static String stamp(LocalDateTime dateTime) {
        return STAMP.format(dateTime);
    }

    /** Accepts "7:00 AM", "7:00am", "07:00" and "14:30". */
    public static LocalTime parseFlexible(String text) {
        if (text == null || text.isBlank()) {
            throw new AppException("Time is required");
        }
        String cleaned = text.trim().toUpperCase(Locale.ENGLISH).replace(" ", "");
        Matcher m = FLEXIBLE.matcher(cleaned);
        if (!m.matches()) {
            throw new AppException("Enter the time like 7:30 AM or 14:30");
        }
        int hour = Integer.parseInt(m.group(1));
        int minute = Integer.parseInt(m.group(2));
        String suffix = m.group(3);
        if (suffix != null) {
            if (hour < 1 || hour > 12) {
                throw new AppException("Hour must be between 1 and 12 when AM/PM is used");
            }
            if (hour == 12) {
                hour = 0;
            }
            if (suffix.equals("PM")) {
                hour += 12;
            }
        }
        if (hour > 23 || minute > 59) {
            throw new AppException("That is not a valid time");
        }
        return LocalTime.of(hour, minute);
    }
}
