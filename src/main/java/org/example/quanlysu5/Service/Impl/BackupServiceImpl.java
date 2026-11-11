package org.example.quanlysu5.Service.Impl;

import lombok.extern.slf4j.Slf4j;
import org.example.quanlysu5.Service.BackupService;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;

import java.io.File;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.YearMonth;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.stream.Stream;

@Service
@Slf4j
public class BackupServiceImpl implements BackupService {

    @Value("${backup.dir}")
    private String backupDir;

    @Value("${backup.mysqldump-path}")
    private String mysqldumpPath;

    @Value("${backup.database}")
    private String database;

    @Value("${backup.username}")
    private String username;

    @Value("${backup.password}")
    private String password;

    @Value("${backup.host}")
    private String host;

    @Value("${backup.port}")
    private String port;

    @Override
    public String backupToSql() {
        try {
            // 1. Đảm bảo thư mục tồn tại
            Path dir = Paths.get(backupDir);
            Files.createDirectories(dir);

            // 2. Tên file có timestamp
            String timestamp = LocalDateTime.now()
                    .format(DateTimeFormatter.ofPattern("yyyyMMdd_HHmmss"));
            Path outFile = dir.resolve("backup_" + database + "_" + timestamp + ".sql");

            // 3. Lệnh mysqldump
            List<String> command = new ArrayList<>();
            command.add(mysqldumpPath);
            command.add("-h" + host);
            command.add("-P" + port);
            command.add("-u" + username);
            command.add("--databases");
            command.add(database);
            command.add("--result-file=" + outFile.toAbsolutePath());

            ProcessBuilder pb = new ProcessBuilder(command);
            // Truyền password qua biến môi trường MYSQL_PWD để không lộ trong process list
            pb.environment().put("MYSQL_PWD", password);
            pb.redirectErrorStream(true);

            Process process = pb.start();

            // Đọc log của mysqldump (nếu có lỗi)
            String output = new String(process.getInputStream().readAllBytes());

            int exitCode = process.waitFor();
            if (exitCode != 0) {
                log.error("Backup thất bại (exit={}). Output: {}", exitCode, output);
                throw new RuntimeException("mysqldump thất bại, exit code " + exitCode);
            }

            log.info("Backup thành công: {}", outFile.toAbsolutePath());
            return outFile.toAbsolutePath().toString();

        } catch (IOException | InterruptedException e) {
            if (e instanceof InterruptedException) {
                Thread.currentThread().interrupt();
            }
            log.error("Lỗi khi backup DB", e);
            throw new RuntimeException("Lỗi khi backup DB: " + e.getMessage(), e);
        }
    }

    @Value("${backup.schema-dir}")   private String schemaDir;
    @Value("${backup.data-dir}")     private String dataDir;
    @Value("${backup.data-tables}")  private String dataTablesCsv;

    private static final DateTimeFormatter TS =
            DateTimeFormatter.ofPattern("yyyyMMdd_HHmmss");

    // Chạy mysqldump với danh sách tham số truyền vào, ghi ra outFile
    private void runDump(List<String> extraArgs, Path outFile) throws IOException, InterruptedException {
        List<String> cmd = new ArrayList<>();
        cmd.add(mysqldumpPath);
        cmd.add("-h" + host);
        cmd.add("-P" + port);
        cmd.add("-u" + username);
        cmd.addAll(extraArgs);
        cmd.add("--result-file=" + outFile.toAbsolutePath());

        ProcessBuilder pb = new ProcessBuilder(cmd);
        pb.environment().put("MYSQL_PWD", password);   // không lộ password trong process list
        pb.redirectErrorStream(true);

        Process p = pb.start();
        String out = new String(p.getInputStream().readAllBytes());
        int exit = p.waitFor();
        if (exit != 0) {
            log.error("mysqldump thất bại (exit={}). Output: {}", exit, out);
            throw new RuntimeException("mysqldump thất bại, exit=" + exit);
        }
    }

    // ===== 1) BACKUP SCHEMA + bảng cấu hình =====
    @Override
    public String backupSchema() {
        try {
            Path dir = Paths.get(schemaDir);
            Files.createDirectories(dir);
            Path outFile = dir.resolve(
                    "schema_" + database + "_" + LocalDateTime.now().format(TS) + ".sql");

            // --databases: kèm CREATE DATABASE; --routines/--events cho stored proc/trigger
            List<String> args = new ArrayList<>(List.of(
                    "--databases", database,
                    "--add-drop-table", "--routines", "--events"));
            runDump(args, outFile);
            log.info("Backup SCHEMA thành công: {}", outFile.toAbsolutePath());
            return outFile.toAbsolutePath().toString();
        } catch (IOException | InterruptedException e) {
            if (e instanceof InterruptedException) Thread.currentThread().interrupt();
            throw new RuntimeException("Lỗi backup schema: " + e.getMessage(), e);
        }
    }

    // ===== 2) BACKUP DATA theo khoảng thời gian =====
    @Override
    public String backupDataRange(LocalDate from, LocalDate to, String label) {
        try {
            Path dir = Paths.get(dataDir);
            Files.createDirectories(dir);
            Path outFile = dir.resolve("data_" + label + ".sql");

            String[] tables = dataTablesCsv.split("\\s*,\\s*");
            // Lọc data theo created_at trong [from, to)
            String where = String.format(
                    "created_at >= '%s 00:00:00' AND created_at < '%s 00:00:00'",
                    from, to);

            List<String> args = new ArrayList<>();
            args.add("--no-create-info");   // CHỈ data, không tạo bảng (bảng đã có từ file schema)
            args.add("--skip-triggers");
            args.add("--where=" + where);
            args.add(database);
            args.addAll(Arrays.asList(tables));   // liệt kê từng bảng nghiệp vụ
            runDump(args, outFile);

            log.info("Backup DATA [{} -> {}] label={} thành công: {}", from, to, label, outFile);
            return outFile.toAbsolutePath().toString();
        } catch (IOException | InterruptedException e) {
            if (e instanceof InterruptedException) Thread.currentThread().interrupt();
            throw new RuntimeException("Lỗi backup data: " + e.getMessage(), e);
        }
    }

    // ===== 3) GỘP DATA THÁNG + xóa file tuần =====
    @Override
    public String backupMonthAndCleanup(YearMonth thang) {
        LocalDate from = thang.atDay(1);
        LocalDate to   = thang.plusMonths(1).atDay(1);   // đầu tháng sau (exclusive)
        String label = "thang_" + thang;                 // vd "thang_2026-07"

        // Dump lại toàn bộ data của tháng vào 1 file duy nhất
        String monthFile = backupDataRange(from, to, label);

        // Xóa các file tuần thuộc tháng này: data_tuan_YYYY-MM-DD.sql với ngày nằm trong tháng
        try (Stream<Path> files = Files.list(Paths.get(dataDir))) {
            files.filter(p -> {
                        String name = p.getFileName().toString();
                        if (!name.startsWith("data_tuan_") || !name.endsWith(".sql")) return false;
                        try {
                            LocalDate d = LocalDate.parse(
                                    name.substring("data_tuan_".length(), name.length() - 4));
                            return YearMonth.from(d).equals(thang);
                        } catch (Exception ex) { return false; }
                    })
                    .forEach(p -> {
                        try { Files.deleteIfExists(p); log.info("Đã xóa file tuần: {}", p); }
                        catch (IOException ex) { log.warn("Không xóa được {}: {}", p, ex.getMessage()); }
                    });
        } catch (IOException e) {
            log.warn("Không dọn được file tuần tháng {}: {}", thang, e.getMessage());
        }
        return monthFile;
    }
}