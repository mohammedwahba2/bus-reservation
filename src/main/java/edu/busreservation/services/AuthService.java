package edu.busreservation.services;

import edu.busreservation.database.DatabaseConnection;
import edu.busreservation.utils.AppException;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.HexFormat;
import java.util.List;
import java.util.UUID;

/** Administrator sign-in. Passwords are never stored: only a salted SHA-256 hash. */
public class AuthService {

    public static final String DEFAULT_USERNAME = "admin";
    public static final String DEFAULT_PASSWORD = "admin123";

    private final DatabaseConnection db;

    public AuthService(DatabaseConnection db) {
        this.db = db;
    }

    /** Creates the default administrator the first time the application runs. */
    public void ensureDefaultAdmin() {
        if (db.queryLong("SELECT COUNT(*) FROM admins") == 0) {
            String salt = UUID.randomUUID().toString();
            db.update("INSERT INTO admins(username, full_name, salt, password_hash) VALUES (?,?,?,?)",
                    DEFAULT_USERNAME, "Transport Administrator", salt, hash(salt, DEFAULT_PASSWORD));
        }
    }

    /** Returns the administrator's full name, or throws when the credentials are wrong. */
    public String authenticate(String username, String password) {
        if (username == null || username.isBlank() || password == null || password.isEmpty()) {
            throw new AppException("Enter your username and password");
        }
        List<String[]> rows = db.query("SELECT full_name, salt, password_hash FROM admins WHERE username = ?",
                rs -> new String[]{rs.getString(1), rs.getString(2), rs.getString(3)}, username.trim());
        if (rows.isEmpty() || !rows.get(0)[2].equals(hash(rows.get(0)[1], password))) {
            throw new AppException("Wrong username or password");
        }
        return rows.get(0)[0];
    }

    private static String hash(String salt, String password) {
        try {
            MessageDigest digest = MessageDigest.getInstance("SHA-256");
            byte[] bytes = digest.digest((salt + password).getBytes(StandardCharsets.UTF_8));
            return HexFormat.of().formatHex(bytes);
        } catch (NoSuchAlgorithmException e) {
            throw new IllegalStateException("SHA-256 is not available", e);
        }
    }
}
