import java.io.IOException;
import java.net.URI;
import java.net.URLDecoder;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.sql.*;
import java.util.*;

/**
 * Non-destructive H2 (read-only backup copy) to MySQL 8 migration utility for SMART ATTEND.
 *
 * Modes:
 *   --check    (default) Verifies H2 backup integrity/counts and tests Railway MySQL connectivity/schema read-only.
 *   --migrate  Transfers all 25 tables in FK topological order inside a MySQL transaction (requires empty tables).
 *
 * Optional flags:
 *   --h2-path=<path-without-mv-db>   Default: backend/migration-backup/smartattend-dev-readonly
 *   --apply-schema                   In --migrate mode only, runs CREATE TABLE IF NOT EXISTS from database/schema.sql first
 *                                    (skips CREATE DATABASE / USE when targeting an existing cloud database).
 */
public class H2ToMySqlMigrator {

    // Strict topological order across all 51 foreign-key constraints (Tier 0 -> Tier 5)
    private static final List<String> ORDERED_TABLES = List.of(
            // Tier 0
            "academic_years",
            "departments",
            "semesters",
            "users",
            "id_sequences",
            "system_settings",
            "contact_messages",
            // Tier 1
            "sections",
            "subjects",
            "faculty",
            "email_verifications",
            "password_resets",
            "login_history",
            "account_audit_logs",
            // Tier 2
            "students",
            "faculty_assignments",
            "notifications",
            // Tier 3
            "student_enrollments",
            "timetables",
            "class_sessions",
            // Tier 4
            "attendance",
            "qr_sessions",
            // Tier 5
            "qr_attendance_scans",
            "attendance_audit",
            "attendance_correction_requests"
    );

    private static final Set<String> AUTO_INCREMENT_TABLES = Set.of(
            "academic_years", "departments", "semesters", "users", "system_settings", "contact_messages",
            "sections", "subjects", "faculty", "email_verifications", "password_resets", "login_history", "account_audit_logs",
            "students", "faculty_assignments", "notifications",
            "student_enrollments", "timetables", "class_sessions",
            "attendance", "qr_sessions",
            "qr_attendance_scans", "attendance_audit", "attendance_correction_requests"
    );

    private record MySqlConfig(String jdbcUrl, String username, String password, String redactedTarget) {}

    public static void main(String[] args) {
        boolean executeMigrate = false;
        boolean applySchema = false;
        String h2BasePath = "backend/migration-backup/smartattend-dev-readonly";

        for (String arg : args) {
            if ("--migrate".equalsIgnoreCase(arg)) {
                executeMigrate = true;
            } else if ("--apply-schema".equalsIgnoreCase(arg)) {
                applySchema = true;
            } else if (arg.startsWith("--h2-path=")) {
                h2BasePath = arg.substring("--h2-path=".length());
            }
        }

        if ("backend/data/smartattend-dev".equals(h2BasePath.replace("\\", "/"))) {
            System.err.println("ERROR: Refusing to open live backend/data/smartattend-dev directly. Use the read-only backup copy.");
            System.exit(2);
        }

        Path h2File = Path.of(h2BasePath + ".mv.db").toAbsolutePath().normalize();
        if (!Files.exists(h2File)) {
            System.err.println("ERROR: H2 backup file not found: " + h2File);
            System.exit(2);
        }

        String h2JdbcUrl = "jdbc:h2:file:" + h2File.toString().replace("\\", "/").replaceAll("\\.mv\\.db$", "")
                + ";MODE=MySQL;DATABASE_TO_LOWER=TRUE;ACCESS_MODE_DATA=r;FILE_LOCK=NO;IFEXISTS=TRUE";

        Map<String, Integer> h2Counts = new LinkedHashMap<>();
        try (Connection h2Conn = DriverManager.getConnection(h2JdbcUrl, "sa", "")) {
            System.out.println("=== 1. H2 Read-Only Backup Inspection ===");
            System.out.println("Backup source: " + h2File.getFileName() + " (read-only mode)");
            int totalH2 = 0;
            for (String table : ORDERED_TABLES) {
                int count = countRows(h2Conn, table);
                h2Counts.put(table, count);
                totalH2 += count;
            }
            System.out.println("Verified " + h2Counts.size() + " tables, " + totalH2 + " total rows in H2 backup.");

            Optional<MySqlConfig> mysqlCfgOpt = resolveMySqlConfig();
            if (mysqlCfgOpt.isEmpty()) {
                System.err.println("=== 2. Railway MySQL Connection Check ===");
                System.err.println("STATUS: MISSING_CREDENTIALS — No DB_URL or Railway MYSQL* environment variables detected.");
                System.err.println("Set MYSQLHOST, MYSQLPORT, MYSQLDATABASE, MYSQLUSER, MYSQLPASSWORD (or MYSQL_PUBLIC_URL / DB_URL) in your environment and re-run.");
                System.exit(executeMigrate ? 2 : 3);
            }

            MySqlConfig cfg = mysqlCfgOpt.get();
            System.out.println("=== 2. Railway MySQL Connection Check ===");
            System.out.println("Target: " + cfg.redactedTarget());

            try (Connection mysqlConn = DriverManager.getConnection(cfg.jdbcUrl(), cfg.username(), cfg.password())) {
                printMySqlInfo(mysqlConn);

                if (executeMigrate && applySchema) {
                    applyCreateTablesIfMissing(mysqlConn, Path.of("database/schema.sql"));
                }

                Map<String, Integer> existingTables = inspectMySqlTables(mysqlConn);
                System.out.println("Existing matching tables in MySQL: " + existingTables.size() + " / " + ORDERED_TABLES.size());
                for (var entry : existingTables.entrySet()) {
                    if (entry.getValue() > 0) {
                        System.out.println("  - " + entry.getKey() + ": " + entry.getValue() + " existing rows");
                    }
                }

                if (!executeMigrate) {
                    System.out.println("=== Check Complete (Dry-Run Only; No Data Modified) ===");
                    return;
                }

                if (existingTables.size() < ORDERED_TABLES.size()) {
                    List<String> missing = ORDERED_TABLES.stream().filter(t -> !existingTables.containsKey(t)).toList();
                    System.err.println("ABORTED: Target MySQL is missing tables: " + missing);
                    System.err.println("Re-run with --apply-schema (safe CREATE TABLE IF NOT EXISTS only) or initialize tables first.");
                    System.exit(4);
                }

                List<String> nonEmpty = existingTables.entrySet().stream()
                        .filter(e -> e.getValue() > 0)
                        .map(e -> e.getKey() + "(" + e.getValue() + ")")
                        .toList();
                if (!nonEmpty.isEmpty()) {
                    System.err.println("ABORTED: Non-empty target tables detected: " + nonEmpty);
                    System.err.println("Migration refuses to truncate, overwrite, or duplicate existing Railway MySQL records.");
                    System.exit(5);
                }

                executeMigration(h2Conn, mysqlConn, h2Counts);
            }
        } catch (Exception ex) {
            System.err.println("ERROR (" + ex.getClass().getSimpleName() + "): " + sanitizeMessage(ex.getMessage()));
            System.exit(1);
        }
    }

    private static void executeMigration(Connection h2Conn, Connection mysqlConn, Map<String, Integer> h2Counts) throws SQLException {
        System.out.println("=== 3. Executing Safe Transactional Migration ===");
        boolean previousAutoCommit = mysqlConn.getAutoCommit();
        mysqlConn.setAutoCommit(false);
        int migratedTotal = 0;

        try {
            for (String table : ORDERED_TABLES) {
                int expected = h2Counts.getOrDefault(table, 0);
                if (expected == 0) {
                    continue;
                }
                int copied = copyTable(h2Conn, mysqlConn, table);
                if (copied != expected) {
                    throw new IllegalStateException("Row count mismatch on " + table + ": expected=" + expected + ", copied=" + copied);
                }
                migratedTotal += copied;
                System.out.println("  Copied " + table + ": " + copied + " rows");
            }
            mysqlConn.commit();
            System.out.println("Committed transaction: " + migratedTotal + " total rows migrated.");
        } catch (Exception ex) {
            try {
                mysqlConn.rollback();
                System.err.println("Rolled back MySQL transaction safely after error.");
            } catch (SQLException rollbackEx) {
                System.err.println("Rollback error: " + sanitizeMessage(rollbackEx.getMessage()));
            }
            throw ex;
        } finally {
            mysqlConn.setAutoCommit(previousAutoCommit);
        }

        // Advance AUTO_INCREMENT sequences safely past copied IDs
        for (String table : AUTO_INCREMENT_TABLES) {
            long maxId = queryMaxId(mysqlConn, table);
            if (maxId > 0) {
                try (Statement st = mysqlConn.createStatement()) {
                    st.execute("ALTER TABLE `" + table + "` AUTO_INCREMENT = " + (maxId + 1));
                }
            }
        }

        // Final parity verification
        System.out.println("=== 4. Post-Migration Row Count Verification ===");
        for (String table : ORDERED_TABLES) {
            int expected = h2Counts.getOrDefault(table, 0);
            int actual = countRows(mysqlConn, table);
            if (expected != actual) {
                throw new IllegalStateException("Verification mismatch for " + table + ": H2=" + expected + ", MySQL=" + actual);
            }
        }
        System.out.println("SUCCESS: All 25 tables verified (" + migratedTotal + " rows preserved with exact IDs, password hashes, and sequences).");
    }

    private static int copyTable(Connection h2Conn, Connection mysqlConn, String table) throws SQLException {
        String selectSql = "SELECT * FROM `" + table + "`";
        try (Statement selectSt = h2Conn.createStatement();
             ResultSet rs = selectSt.executeQuery(selectSql)) {
            ResultSetMetaData meta = rs.getMetaData();
            int colCount = meta.getColumnCount();
            List<String> cols = new ArrayList<>(colCount);
            List<Integer> types = new ArrayList<>(colCount);
            for (int i = 1; i <= colCount; i++) {
                cols.add(meta.getColumnName(i).toLowerCase(Locale.ROOT));
                types.add(meta.getColumnType(i));
            }

            String colList = cols.stream().map(c -> "`" + c + "`").reduce((a, b) -> a + ", " + b).orElseThrow();
            String placeholders = String.join(", ", Collections.nCopies(colCount, "?"));
            String insertSql = "INSERT INTO `" + table + "` (" + colList + ") VALUES (" + placeholders + ")";

            int count = 0;
            try (PreparedStatement insertPs = mysqlConn.prepareStatement(insertSql)) {
                while (rs.next()) {
                    for (int i = 1; i <= colCount; i++) {
                        Object val = rs.getObject(i);
                        if (val == null) {
                            insertPs.setNull(i, types.get(i - 1));
                        } else if (val instanceof Clob clob) {
                            insertPs.setString(i, clob.getSubString(1, (int) clob.length()));
                        } else {
                            insertPs.setObject(i, val);
                        }
                    }
                    insertPs.addBatch();
                    count++;
                }
                insertPs.executeBatch();
            }
            return count;
        }
    }

    private static void applyCreateTablesIfMissing(Connection mysqlConn, Path schemaPath) throws IOException, SQLException {
        if (!Files.exists(schemaPath)) {
            throw new IOException("Schema file not found: " + schemaPath.toAbsolutePath());
        }
        String raw = Files.readString(schemaPath, StandardCharsets.UTF_8);
        StringBuilder cleaned = new StringBuilder();
        for (String line : raw.split("\\R")) {
            String trimmed = line.trim();
            if (!trimmed.startsWith("--")) {
                cleaned.append(line).append('\n');
            }
        }
        System.out.println("Creating missing schema tables from database/schema.sql...");
        int appliedCount = 0;
        try (Statement st = mysqlConn.createStatement()) {
            for (String stmt : cleaned.toString().split(";")) {
                String sql = stmt.trim();
                if (sql.isEmpty()) continue;
                String upper = sql.toUpperCase(Locale.ROOT);
                // Only apply non-destructive CREATE TABLE IF NOT EXISTS DDL targeting the connected database
                if (upper.startsWith("CREATE TABLE IF NOT EXISTS")) {
                    st.execute(sql);
                    appliedCount++;
                }
            }
        }
        System.out.println("Applied " + appliedCount + " non-destructive CREATE TABLE IF NOT EXISTS definitions from database/schema.sql.");
    }

    private static Optional<MySqlConfig> resolveMySqlConfig() {
        Map<String, String> env = loadEnvWithDotEnvFallback();

        for (String key : List.of("DB_URL", "DB_USERNAME", "DB_PASSWORD", "MYSQL_PUBLIC_URL",
                "MYSQLHOST", "MYSQLPORT", "MYSQLDATABASE", "MYSQLUSER", "MYSQLPASSWORD",
                "RAILWAY_TCP_PROXY_DOMAIN", "RAILWAY_TCP_PROXY_PORT")) {
            String val = trimToNull(env.get(key));
            if (val != null && (val.contains("${") || val.contains("}"))) {
                throw new IllegalArgumentException(
                        "Unresolved Railway placeholder found in " + key
                        + ". Use the resolved public values (host, port, database, username, password) from Railway Networking/Connect, not ${...} template syntax."
                );
            }
        }

        String dbUrl = trimToNull(env.get("DB_URL"));
        String dbUser = firstNonBlank(env, "DB_USERNAME", "MYSQLUSER");
        String dbPass = firstNonBlank(env, "DB_PASSWORD", "MYSQLPASSWORD");
        if (dbUrl != null && dbUser != null && dbPass != null) {
            return Optional.of(new MySqlConfig(dbUrl, dbUser, dbPass, redactJdbcUrl(dbUrl)));
        }

        String database = trimToNull(env.get("MYSQLDATABASE"));
        String user = trimToNull(env.get("MYSQLUSER"));
        String pass = trimToNull(env.get("MYSQLPASSWORD"));

        String publicUrl = trimToNull(env.get("MYSQL_PUBLIC_URL"));
        if (publicUrl != null) {
            if (publicUrl.startsWith("jdbc:mysql://")) {
                return Optional.of(new MySqlConfig(publicUrl, user != null ? user : "", pass != null ? pass : "", redactJdbcUrl(publicUrl)));
            }
            URI uri = URI.create(publicUrl);
            String parsedHost = uri.getHost();
            int parsedPort = uri.getPort() > 0 ? uri.getPort() : 3306;
            String parsedDb = uri.getPath() != null ? uri.getPath().replaceFirst("^/", "") : "";
            String userInfo = uri.getRawUserInfo();
            String parsedUser = user;
            String parsedPass = pass;
            if (userInfo != null && userInfo.contains(":")) {
                String[] parts = userInfo.split(":", 2);
                parsedUser = URLDecoder.decode(parts[0], StandardCharsets.UTF_8);
                parsedPass = URLDecoder.decode(parts[1], StandardCharsets.UTF_8);
            }
            if (parsedHost != null && parsedHost.endsWith(".railway.internal")) {
                throw new IllegalArgumentException(
                        "MYSQL_PUBLIC_URL points to private Railway internal host, which is unreachable from your local PC."
                );
            }
            if (parsedHost != null && !parsedDb.isEmpty() && parsedUser != null && parsedPass != null) {
                String jdbc = buildRailwayJdbcUrl(parsedHost, String.valueOf(parsedPort), parsedDb);
                return Optional.of(new MySqlConfig(
                        jdbc,
                        parsedUser,
                        parsedPass,
                        "Railway MySQL Public URL (host=<redacted>, port=" + parsedPort + ", schema=" + parsedDb + ")"
                ));
            }
            throw new IllegalArgumentException(
                    "MYSQL_PUBLIC_URL could not be parsed. Expected mysql://user:password@public-host:port/database."
            );
        }

        String proxyHost = trimToNull(env.get("RAILWAY_TCP_PROXY_DOMAIN"));
        String proxyPort = trimToNull(env.get("RAILWAY_TCP_PROXY_PORT"));

        if (proxyHost != null) {
            if (proxyHost.endsWith(".railway.internal") || proxyHost.equalsIgnoreCase("localhost") || proxyHost.equals("127.0.0.1")) {
                throw new IllegalArgumentException(
                        "RAILWAY_TCP_PROXY_DOMAIN must be the Railway public proxy hostname, not a private/internal host."
                );
            }
            if (proxyPort == null || !proxyPort.matches("\\d{1,5}")) {
                throw new IllegalArgumentException(
                        "RAILWAY_TCP_PROXY_PORT must be a valid numeric public TCP proxy port."
                );
            }
            if (database == null || user == null || pass == null) {
                throw new IllegalArgumentException(
                        "Missing MYSQLDATABASE, MYSQLUSER, or MYSQLPASSWORD alongside RAILWAY_TCP_PROXY_DOMAIN/RAILWAY_TCP_PROXY_PORT."
                );
            }
            String jdbc = buildRailwayJdbcUrl(proxyHost, proxyPort, database);
            return Optional.of(new MySqlConfig(
                    jdbc,
                    user,
                    pass,
                    "Railway MySQL Public Proxy (host=<redacted>, port=" + proxyPort + ", schema=" + database + ")"
            ));
        }

        String host = trimToNull(env.get("MYSQLHOST"));
        String port = Optional.ofNullable(trimToNull(env.get("MYSQLPORT"))).orElse("3306");

        if (host != null && host.endsWith(".railway.internal")) {
            throw new IllegalArgumentException(
                    "MYSQLHOST points to private Railway internal host, which is unreachable from your local PC. "
                    + "Set MYSQL_PUBLIC_URL or RAILWAY_TCP_PROXY_DOMAIN + RAILWAY_TCP_PROXY_PORT instead."
            );
        }

        if (host != null && database != null && user != null && pass != null) {
            String jdbc = buildRailwayJdbcUrl(host, port, database);
            return Optional.of(new MySqlConfig(
                    jdbc,
                    user,
                    pass,
                    "Railway MySQL (host=<redacted>, port=" + port + ", schema=" + database + ")"
            ));
        }

        return Optional.empty();
    }

    private static String buildRailwayJdbcUrl(String host, String port, String database) {
        return "jdbc:mysql://" + host + ":" + port + "/" + database
                + "?sslMode=REQUIRED&allowPublicKeyRetrieval=true&serverTimezone=Asia/Kolkata&rewriteBatchedStatements=true"
                + "&connectTimeout=15000&socketTimeout=30000&tcpKeepAlive=true";
    }

    private static Map<String, String> loadEnvWithDotEnvFallback() {
        Map<String, String> merged = new HashMap<>(System.getenv());
        Path dotEnv = Path.of("backend/.env");
        if (Files.exists(dotEnv)) {
            try {
                for (String line : Files.readAllLines(dotEnv, StandardCharsets.UTF_8)) {
                    String trimmed = line.trim();
                    if (trimmed.isEmpty() || trimmed.startsWith("#")) continue;
                    int eq = trimmed.indexOf('=');
                    if (eq <= 0) continue;
                    String key = trimmed.substring(0, eq).trim();
                    String val = trimmed.substring(eq + 1).trim();
                    if ((val.startsWith("\"") && val.endsWith("\"")) || (val.startsWith("'") && val.endsWith("'"))) {
                        val = val.substring(1, val.length() - 1);
                    }
                    merged.putIfAbsent(key, val);
                }
            } catch (IOException ignored) {
                // Ignore unreadable .env fallback
            }
        }
        return merged;
    }

    private static void printMySqlInfo(Connection conn) throws SQLException {
        try (Statement st = conn.createStatement();
             ResultSet rs = st.executeQuery("SELECT VERSION(), DATABASE()")) {
            if (rs.next()) {
                System.out.println("Connected OK -> MySQL version=" + rs.getString(1) + ", schema=" + rs.getString(2));
            }
        }
        try (Statement st = conn.createStatement();
             ResultSet rs = st.executeQuery("SHOW SESSION STATUS LIKE 'Ssl_cipher'")) {
            if (rs.next()) {
                String cipher = rs.getString(2);
                System.out.println("TLS/SSL active: " + (cipher != null && !cipher.isBlank() ? "YES (" + cipher + ")" : "NO"));
            }
        } catch (SQLException ignored) {
            // Optional status check
        }
    }

    private static Map<String, Integer> inspectMySqlTables(Connection conn) throws SQLException {
        Map<String, Integer> result = new LinkedHashMap<>();
        Set<String> present = new HashSet<>();
        try (Statement st = conn.createStatement();
             ResultSet rs = st.executeQuery("SELECT TABLE_NAME FROM INFORMATION_SCHEMA.TABLES WHERE TABLE_SCHEMA = DATABASE()")) {
            while (rs.next()) {
                present.add(rs.getString(1).toLowerCase(Locale.ROOT));
            }
        }
        for (String table : ORDERED_TABLES) {
            if (present.contains(table)) {
                result.put(table, countRows(conn, table));
            }
        }
        return result;
    }

    private static int countRows(Connection conn, String table) throws SQLException {
        try (Statement st = conn.createStatement();
             ResultSet rs = st.executeQuery("SELECT COUNT(*) FROM `" + table + "`")) {
            return rs.next() ? rs.getInt(1) : 0;
        }
    }

    private static long queryMaxId(Connection conn, String table) throws SQLException {
        try (Statement st = conn.createStatement();
             ResultSet rs = st.executeQuery("SELECT COALESCE(MAX(id), 0) FROM `" + table + "`")) {
            return rs.next() ? rs.getLong(1) : 0L;
        }
    }

    private static String firstNonBlank(Map<String, String> env, String k1, String k2) {
        String v1 = trimToNull(env.get(k1));
        return v1 != null ? v1 : trimToNull(env.get(k2));
    }

    private static String trimToNull(String val) {
        return (val == null || val.isBlank()) ? null : val.trim();
    }

    private static String redactJdbcUrl(String jdbcUrl) {
        int queryIdx = jdbcUrl.indexOf('?');
        String base = queryIdx >= 0 ? jdbcUrl.substring(0, queryIdx) : jdbcUrl;
        return base.replaceAll("://[^/]+/", "://<redacted>/");
    }

    private static String sanitizeMessage(String msg) {
        if (msg == null) return "Unknown error";
        return msg.replaceAll("://[^/\\s]+", "://<redacted>");
    }
}
