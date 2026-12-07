package edu.busreservation.database;

/** An unexpected database failure (not something the user can fix by changing input). */
public class DatabaseException extends RuntimeException {

    public DatabaseException(String message, Throwable cause) {
        super(message + ": " + cause.getMessage(), cause);
    }
}
