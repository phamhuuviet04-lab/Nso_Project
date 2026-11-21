package Exe_Z.server;

import Exe_Z.util.Log;
import java.io.*;
import java.nio.charset.StandardCharsets;
import java.nio.file.*;
import java.security.SecureRandom;
import java.text.SimpleDateFormat;
import java.util.*;
import java.util.concurrent.TimeUnit;
import java.util.zip.GZIPInputStream;
import java.util.zip.GZIPOutputStream;
import javax.crypto.Cipher;
import javax.crypto.CipherInputStream;
import javax.crypto.CipherOutputStream;
import javax.crypto.SecretKeyFactory;
import javax.crypto.spec.GCMParameterSpec;
import javax.crypto.spec.PBEKeySpec;
import javax.crypto.spec.SecretKeySpec;

/**
 * Sao lưu database NSO lên GitHub, mã hoá AES-256-GCM (y hệt cơ chế bên NRO).
 * Bật bằng cách tạo file backup.key (1 dòng = mật khẩu mã hoá, không đưa lên git) cạnh Nso.jar.
 * Tự chạy sau bảo trì (Server.maintance / shutdown). Dòng lệnh:
 *   java -cp Nso.jar Exe_Z.server.SqlBackup export [push]   -> SQL/nsoz.sql.enc (+ git commit/push)
 *   java -cp Nso.jar Exe_Z.server.SqlBackup import          -> giải mã và nạp đè vào database
 */
public final class SqlBackup {

    public static final String FILE = "SQL/nsoz.sql.enc";
    private static final String KEY_FILE = "backup.key";
    private static final byte[] MAGIC = "NSOB1".getBytes(StandardCharsets.US_ASCII);
    private static final String SETTINGS = "backup.properties";
    private static final String PENDING = "SQL/import.pending";
    private static volatile boolean running;
    private static volatile String lastResult = "";
    private static volatile long lastTime;
    private static volatile String pushError = "";

    private SqlBackup() {
    }

    public static boolean enabled() {
        return new File(KEY_FILE).isFile();
    }

    private static Properties settings() {
        Properties p = new Properties();
        try (InputStream in = new FileInputStream(SETTINGS)) {
            p.load(new InputStreamReader(in, StandardCharsets.UTF_8));
        } catch (IOException ignored) {
        }
        return p;
    }

    private static String repo(Properties st) {
        return st.getProperty("repo", "phamhuuviet04-lab/Nso_Project").trim();
    }

    private static String branch(Properties st) {
        return st.getProperty("branch", "main").trim();
    }

    private static void result(String r) {
        lastResult = r;
        lastTime = System.currentTimeMillis();
        if (r.startsWith("Lỗi")) {
            Log.error(r);
        } else {
            Log.info(r);
        }
    }

    public static void importPendingAtBoot() {
        if (!new File(PENDING).isFile()) {
            return;
        }
        try {
            new File(PENDING).delete();
            Log.info("Nạp dữ liệu tải từ GitHub ...");
            importBackup();
        } catch (Exception e) {
            Log.error("Nạp dữ liệu GitHub lỗi: " + e.getMessage());
        }
    }

    public static void afterMaintenance() {
        if (!enabled() || "false".equals(settings().getProperty("auto"))) {
            return;
        }
        try {
            Log.info("Sao lưu database lên GitHub (mã hoá) ...");
            export();
            result(push() ? "Đã đẩy dữ liệu lên GitHub (sau bảo trì)" : "Lỗi: " + pushError + " (file vẫn lưu ở " + FILE + ")");
        } catch (Exception e) {
            result("Lỗi: sao lưu GitHub " + e.getMessage());
        }
    }

    private static Properties config() throws IOException {
        Properties p = new Properties();
        File f = new File("config.properties");
        if (!f.isFile()) {
            f = new File("config.properties.example");
        }
        try (InputStream in = new FileInputStream(f)) {
            p.load(new InputStreamReader(in, StandardCharsets.UTF_8));
        }
        return p;
    }

    private static char[] password() throws IOException {
        String pw = new String(Files.readAllBytes(Paths.get(KEY_FILE)), StandardCharsets.UTF_8).trim();
        if (pw.length() < 6) {
            throw new IOException(KEY_FILE + " phải có mật khẩu từ 6 ký tự");
        }
        return pw.toCharArray();
    }

    private static Cipher cipher(int mode, char[] pw, byte[] salt, byte[] iv) throws Exception {
        byte[] key = SecretKeyFactory.getInstance("PBKDF2WithHmacSHA256")
                .generateSecret(new PBEKeySpec(pw, salt, 200_000, 256)).getEncoded();
        Cipher c = Cipher.getInstance("AES/GCM/NoPadding");
        c.init(mode, new SecretKeySpec(key, "AES"), new GCMParameterSpec(128, iv));
        return c;
    }

    private static Process start(List<String> names, List<String> args, Properties cfg) throws IOException {
        List<String> tried = new ArrayList<>(names);
        String base = mysqlBaseDir(cfg);
        if (base != null) {
            for (String n : names) {
                tried.add(Paths.get(base, "bin", n).toString());
                tried.add(Paths.get(base, "bin", n + ".exe").toString());
            }
        }
        for (String n : names) {
            tried.add("C:\\xampp\\mysql\\bin\\" + n + ".exe");
        }
        IOException last = null;
        for (String exe : tried) {
            List<String> cmd = new ArrayList<>();
            cmd.add(exe);
            cmd.addAll(args);
            ProcessBuilder pb = new ProcessBuilder(cmd);
            pb.environment().put("MYSQL_PWD", cfg.getProperty("db.password", ""));
            try {
                return pb.start();
            } catch (IOException e) {
                last = e;
            }
        }
        throw new IOException("không tìm thấy " + names + (last != null ? " (" + last.getMessage() + ")" : ""));
    }

    private static String mysqlBaseDir(Properties cfg) {
        try {
            Class.forName(cfg.getProperty("db.driver", "com.mysql.cj.jdbc.Driver"));
        } catch (ClassNotFoundException ignored) {
        }
        try (java.sql.Connection c = java.sql.DriverManager.getConnection(
                "jdbc:mysql://" + cfg.getProperty("db.host", "127.0.0.1") + ":" + cfg.getProperty("db.port", "3306")
                + "/?useSSL=false&allowPublicKeyRetrieval=true", cfg.getProperty("db.user", "root"), cfg.getProperty("db.password", ""));
                java.sql.ResultSet rs = c.createStatement().executeQuery("select @@basedir")) {
            return rs.next() ? rs.getString(1) : null;
        } catch (Exception e) {
            return null;
        }
    }

    private static List<String> connArgs(Properties cfg) {
        return new ArrayList<>(List.of("-h", cfg.getProperty("db.host", "127.0.0.1"), "-P", cfg.getProperty("db.port", "3306"),
                "-u", cfg.getProperty("db.user", "root"), "--default-character-set=utf8mb4"));
    }

    private static String drain(InputStream in) throws IOException {
        String s = new String(in.readAllBytes(), StandardCharsets.UTF_8).trim();
        return s.length() > 400 ? s.substring(s.length() - 400) : s;
    }

    public static void export() throws Exception {
        Properties cfg = config();
        List<String> args = connArgs(cfg);
        args.addAll(List.of("--single-transaction", "--no-tablespaces", "--skip-dump-date", cfg.getProperty("db.dbname", "nsoz")));
        Process p = start(List.of("mariadb-dump", "mysqldump"), args, cfg);
        byte[] salt = new byte[16], iv = new byte[12];
        SecureRandom r = new SecureRandom();
        r.nextBytes(salt);
        r.nextBytes(iv);
        Path tmp = Paths.get(FILE + ".tmp");
        Files.createDirectories(tmp.getParent());
        StringBuilder err = new StringBuilder();
        Thread t = new Thread(() -> {
            try {
                err.append(drain(p.getErrorStream()));
            } catch (IOException ignored) {
            }
        });
        t.start();
        try (OutputStream file = Files.newOutputStream(tmp)) {
            file.write(MAGIC);
            file.write(salt);
            file.write(iv);
            try (OutputStream out = new GZIPOutputStream(new CipherOutputStream(file, cipher(Cipher.ENCRYPT_MODE, password(), salt, iv)), 1 << 16)) {
                p.getInputStream().transferTo(out);
            }
        }
        if (!p.waitFor(30, TimeUnit.MINUTES) || p.exitValue() != 0) {
            t.join(2000);
            Files.deleteIfExists(tmp);
            throw new IOException("xuất database lỗi: " + err);
        }
        Files.move(tmp, Paths.get(FILE), StandardCopyOption.REPLACE_EXISTING);
        Log.info("Đã xuất database mã hoá: " + FILE + " (" + Files.size(Paths.get(FILE)) / 1024 + " KB)");
    }

    private static boolean git(String... a) throws Exception {
        List<String> cmd = new ArrayList<>(List.of("git", "-c", "user.name=nso-server", "-c", "user.email=nso-server@localhost"));
        cmd.addAll(Arrays.asList(a));
        ProcessBuilder pb = new ProcessBuilder(cmd).redirectErrorStream(true);
        pb.environment().put("GIT_TERMINAL_PROMPT", "0");
        Process p = pb.start();
        String out = drain(p.getInputStream());
        boolean ok = p.waitFor(5, TimeUnit.MINUTES) && p.exitValue() == 0;
        if (!ok) {
            pushError = "git " + a[0] + ": " + out;
            Log.error("git " + String.join(" ", a) + ": " + out);
        }
        return ok;
    }

    public static boolean push() throws Exception {
        pushError = "xem log";
        if (!new File(".git").exists()) {
            pushError = "thư mục server không phải bản git clone";
            return false;
        }
        git("add", "-f", FILE);
        String msg = "Dữ liệu server NSO " + new SimpleDateFormat("dd/MM/yyyy HH:mm").format(new Date());
        git("commit", "-m", msg, "--", FILE);
        return git("push") || (git("pull", "--no-edit", "--no-rebase", "-X", "ours") && git("push"));
    }

    private static byte[] decrypt(InputStream raw) throws Exception {
        InputStream file = new BufferedInputStream(raw);
        byte[] head = new byte[MAGIC.length + 28];
        if (file.readNBytes(head, 0, head.length) != head.length || !Arrays.equals(Arrays.copyOf(head, MAGIC.length), MAGIC)) {
            throw new IOException(FILE + " không đúng định dạng");
        }
        byte[] salt = Arrays.copyOfRange(head, MAGIC.length, MAGIC.length + 16);
        byte[] iv = Arrays.copyOfRange(head, MAGIC.length + 16, head.length);
        try (InputStream in = new CipherInputStream(file, cipher(Cipher.DECRYPT_MODE, password(), salt, iv))) {
            return in.readAllBytes();
        } catch (IOException e) {
            throw new IOException("sai mật khẩu mã hoá hoặc file hỏng");
        }
    }

    public static void importBackup() throws Exception {
        Properties cfg = config();
        byte[] gz;
        try (InputStream file = Files.newInputStream(Paths.get(FILE))) {
            gz = decrypt(file);
        }
        String db = cfg.getProperty("db.dbname", "nsoz");
        List<String> args = connArgs(cfg);
        args.add(db);
        Process p = start(List.of("mariadb", "mysql"), args, cfg);
        try (OutputStream out = p.getOutputStream(); InputStream in = new GZIPInputStream(new ByteArrayInputStream(gz))) {
            in.transferTo(out);
        }
        String err = drain(p.getErrorStream());
        if (!p.waitFor(30, TimeUnit.MINUTES) || p.exitValue() != 0) {
            throw new IOException("nạp database lỗi: " + err);
        }
        Log.info("Đã nạp " + FILE + " vào database " + db);
    }

    public static void main(String[] a) {
        try {
            String cmd = a.length > 0 ? a[0] : "";
            if (cmd.equals("export")) {
                export();
                if (a.length > 1 && a[1].equals("push") && !push()) {
                    System.exit(2);
                }
            } else if (cmd.equals("import")) {
                importBackup();
            } else {
                System.out.println("Dùng: export [push] | import   (cần file " + KEY_FILE + ")");
                System.exit(1);
            }
        } catch (Exception e) {
            System.out.println("Lỗi: " + e.getMessage());
            System.exit(1);
        }
    }
}
