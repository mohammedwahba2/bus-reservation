package edu.busreservation.database;

import java.io.File;
import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.sql.Types;
import java.util.ArrayList;
import java.util.List;
import java.util.function.Supplier;

/**
 * One JDBC connection to SQLite plus small helpers (query, update, insert,
 * transactions) so the managers stay short. SQL errors are converted to the
 * unchecked DatabaseException.
 */
public class DatabaseConnection implements AutoCloseable {

    /** Turns the current row of a ResultSet into an object. */
    @FunctionalInterface
    public interface RowMapper<T> {
        T map(ResultSet rs) throws SQLException;
    }

    private final Connection connection;
    private boolean inTransaction;

    private DatabaseConnection(String url) {
        Connection opened;
        try {
            opened = DriverManager.getConnection(url);
            try (Statement st = opened.createStatement()) {
                st.execute("PRAGMA foreign_keys = ON");
            }
        } catch (SQLException e) {
            throw new DatabaseException("Could not open the database", e);
        }
        this.connection = opened;
    }

    /** Opens (and creates when missing) a database file. */
    public static DatabaseConnection openFile(String path) {
        File file = new File(path).getAbsoluteFile();
        File parent = file.getParentFile();
        if (parent != null) {
            parent.mkdirs();
        }
        return new DatabaseConnection("jdbc:sqlite:" + file.getPath());
    }

    /** A throw-away database that lives only in memory (used by the tests). */
    public static DatabaseConnection openMemory() {
        return new DatabaseConnection("jdbc:sqlite::memory:");
    }

    private static void bind(PreparedStatement ps, Object[] params) throws SQLException {
        for (int i = 0; i < params.length; i++) {
            if (params[i] == null) {
                ps.setNull(i + 1, Types.NULL);
            } else {
                ps.setObject(i + 1, params[i]);
            }
        }
    }

    /** Runs a statement without parameters (used for the schema). */
    public void execute(String sql) {
        try (Statement st = connection.createStatement()) {
            st.execute(sql);
        } catch (SQLException e) {
            throw new DatabaseException("SQL failed", e);
        }
    }

    public int update(String sql, Object... params) {
        try (PreparedStatement ps = connection.prepareStatement(sql)) {
            bind(ps, params);
            return ps.executeUpdate();
        } catch (SQLException e) {
            throw new DatabaseException("SQL failed", e);
        }
    }

    /** Runs an INSERT and returns the generated row id. */
    public long insert(String sql, Object... params) {
        try (PreparedStatement ps = connection.prepareStatement(sql)) {
            bind(ps, params);
            ps.executeUpdate();
        } catch (SQLException e) {
            throw new DatabaseException("SQL failed", e);
        }
        return queryLong("SELECT last_insert_rowid()");
    }

    public <T> List<T> query(String sql, RowMapper<T> mapper, Object... params) {
        List<T> rows = new ArrayList<>();
        try (PreparedStatement ps = connection.prepareStatement(sql)) {
            bind(ps, params);
            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) {
                    rows.add(mapper.map(rs));
                }
            }
        } catch (SQLException e) {
            throw new DatabaseException("SQL failed", e);
        }
        return rows;
    }

    /** First column of the first row as a long (0 when there is no row). */
    public long queryLong(String sql, Object... params) {
        try (PreparedStatement ps = connection.prepareStatement(sql)) {
            bind(ps, params);
            try (ResultSet rs = ps.executeQuery()) {
                return rs.next() ? rs.getLong(1) : 0L;
            }
        } catch (SQLException e) {
            throw new DatabaseException("SQL failed", e);
        }
    }

    /**
     * Runs the work inside one transaction: everything is saved together or, when
     * anything throws, everything is rolled back. Calling it inside another
     * transaction simply joins the outer one.
     */
    public <T> T inTransaction(Supplier<T> work) {
        if (inTransaction) {
            return work.get();
        }
        try {
            connection.setAutoCommit(false);
        } catch (SQLException e) {
            throw new DatabaseException("Could not start a transaction", e);
        }
        inTransaction = true;
        try {
            T result = work.get();
            connection.commit();
            return result;
        } catch (RuntimeException e) {
            rollbackQuietly();
            throw e;
        } catch (SQLException e) {
            rollbackQuietly();
            throw new DatabaseException("Could not save the changes", e);
        } finally {
            inTransaction = false;
            try {
                connection.setAutoCommit(true);
            } catch (SQLException ignored) {
                // nothing more can be done
            }
        }
    }

    /** Same as inTransaction but for work that returns nothing. */
    public void runInTransaction(Runnable work) {
        inTransaction(() -> {
            work.run();
            return Boolean.TRUE;
        });
    }

    private void rollbackQuietly() {
        try {
            connection.rollback();
        } catch (SQLException ignored) {
            // nothing more can be done
        }
    }

    @Override
    public void close() {
        try {
            connection.close();
        } catch (SQLException ignored) {
            // closing at exit
        }
    }
}
