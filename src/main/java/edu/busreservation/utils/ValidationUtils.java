package edu.busreservation.utils;

import java.util.regex.Pattern;

/** Input validation shared by the managers. Every failure is an AppException with a clear message. */
public final class ValidationUtils {

    private static final Pattern STUDENT_ID = Pattern.compile("^\\d{6,12}$");
    private static final Pattern PHONE = Pattern.compile("^\\+?\\d{9,15}$");

    private ValidationUtils() {
    }

    /** Trims the text and rejects empty or too long values. */
    public static String requireText(String label, String value, int maxLength) {
        if (value == null || value.trim().isEmpty()) {
            throw new AppException(label + " is required");
        }
        String trimmed = value.trim();
        if (trimmed.length() > maxLength) {
            throw new AppException(label + " must be at most " + maxLength + " characters");
        }
        return trimmed;
    }

    public static String requireStudentId(String value) {
        String id = requireText("Student ID", value, 12);
        if (!STUDENT_ID.matcher(id).matches()) {
            throw new AppException("Student ID must be 6 to 12 digits");
        }
        return id;
    }

    public static String requirePhone(String value) {
        String raw = requireText("Phone number", value, 20);
        String phone = raw.replace(" ", "").replace("-", "");
        if (!PHONE.matcher(phone).matches()) {
            throw new AppException("Phone number must contain 9 to 15 digits (an optional leading +)");
        }
        return phone;
    }

    public static int requireInt(String label, String value, int min, int max) {
        String text = requireText(label, value, 6);
        int number;
        try {
            number = Integer.parseInt(text);
        } catch (NumberFormatException e) {
            throw new AppException(label + " must be a whole number");
        }
        if (number < min || number > max) {
            throw new AppException(label + " must be between " + min + " and " + max);
        }
        return number;
    }

    public static <T> T requireSelection(String label, T value) {
        if (value == null) {
            throw new AppException("Please select " + label);
        }
        return value;
    }
}
