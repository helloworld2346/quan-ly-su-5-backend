package org.example.quanlysu5.Service.Impl;

import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.util.StringUtils;
import org.springframework.web.multipart.MultipartFile;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.nio.file.StandardCopyOption;
import java.util.UUID;

@Service
@Slf4j
public class FileStorageService {

    private final Path uploadDir;

    public FileStorageService(@Value("${upload.dir:./uploads}") String dir) throws IOException {
        this.uploadDir = Paths.get(dir).toAbsolutePath().normalize();
        Files.createDirectories(this.uploadDir);
    }

    /** Lưu file lên server, trả về đường dẫn file đã lưu. */
    public String store(MultipartFile file) {
        if (file == null || file.isEmpty()) {
            return null;
        }
        String goc = StringUtils.cleanPath(file.getOriginalFilename() == null
                ? "file" : file.getOriginalFilename());
        // tên file lưu = UUID_ten gốc để tránh trùng
        String tenLuu = UUID.randomUUID() + "_" + goc;
        try {
            Path target = uploadDir.resolve(tenLuu);
            // chặn path traversal
            if (!target.getParent().equals(uploadDir)) {
                throw new RuntimeException("Tên file không hợp lệ: " + goc);
            }
            Files.copy(file.getInputStream(), target, StandardCopyOption.REPLACE_EXISTING);
            return target.toString();
        } catch (IOException e) {
            log.error("Lưu file thất bại: {}", e.getMessage(), e);
            throw new RuntimeException("Không lưu được file: " + e.getMessage());
        }
    }
}
