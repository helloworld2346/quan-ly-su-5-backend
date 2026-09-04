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
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.List;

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
}