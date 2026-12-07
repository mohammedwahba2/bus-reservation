package edu.busreservation.utils;

/**
 * A problem the user can understand and fix (invalid input, a broken business
 * rule...). The message is shown to the user as it is.
 */
public class AppException extends RuntimeException {

    public AppException(String message) {
        super(message);
    }
}
