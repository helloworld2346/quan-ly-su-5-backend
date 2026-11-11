package org.example.quanlysu5.Hepler;

import jakarta.annotation.PostConstruct;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;
import org.springframework.web.multipart.MultipartFile;

import java.io.FilterInputStream;
import java.io.IOException;
import java.io.InputStream;
import java.nio.file.*;
import java.util.UUID;

@Component
@RequiredArgsConstructor
@Slf4j
public class LocalStorage {

    @Value("${storage.location}")
    private String location;

    private Path root;

    @PostConstruct
    public void init() throws IOException {
        root = Paths.get(location).toAbsolutePath().normalize();
        Files.createDirectories(root);
        log.info("Storage root: {}", root);
    }

    private Path resolve(String objectName) {
        Path target = root.resolve(objectName).normalize();
        if (!target.startsWith(root)) {              // chống path traversal
            throw new IllegalArgumentException("Invalid object name: " + objectName);
        }
        return target;
    }

    public String store(MultipartFile file) {
        if (file == null || file.isEmpty()) {
            return null;
        }
        try {
            String original = Paths.get(
                    file.getOriginalFilename() == null ? "file" : file.getOriginalFilename()
            ).getFileName().toString();

            // tên duy nhất để tránh ghi đè
            String objectName = UUID.randomUUID() + "_" + original;

            Path target = root.resolve(objectName).normalize();
            // chặn path traversal
            if (!target.startsWith(root)) {
                throw new IOException("Đường dẫn file không hợp lệ");
            }

            try (var in = file.getInputStream()) {
                Files.copy(in, target, StandardCopyOption.REPLACE_EXISTING);
            }
            return objectName;
        } catch (IOException e) {
            throw new RuntimeException("Lưu file thất bại: " + e.getMessage(), e);
        }
    }

    public InputStream load(String objectName) throws IOException {
        return Files.newInputStream(resolve(objectName), StandardOpenOption.READ);
    }

    public long size(String objectName) throws IOException {
        return Files.size(resolve(objectName));
    }

    public boolean exists(String objectName) {
        return Files.exists(resolve(objectName));
    }

    public void delete(String objectName) throws IOException {
        Files.deleteIfExists(resolve(objectName));
    }

    /** Đọc 1 khoảng [start, start+length) để hỗ trợ Range (video/audio). */
    public InputStream loadRange(String objectName, long start, long length) throws IOException {
        InputStream in = Files.newInputStream(resolve(objectName));
        long skipped = 0;
        while (skipped < start) {
            long s = in.skip(start - skipped);
            if (s <= 0) break;
            skipped += s;
        }
        return new LimitedInputStream(in, length);
    }

    /** InputStream chỉ đọc tối đa `limit` byte. */
    private static class LimitedInputStream extends FilterInputStream {
        private long remaining;
        LimitedInputStream(InputStream in, long limit) { super(in); this.remaining = limit; }
        @Override public int read() throws IOException {
            if (remaining <= 0) return -1;
            int b = super.read();
            if (b >= 0) remaining--;
            return b;
        }
        @Override public int read(byte[] b, int off, int len) throws IOException {
            if (remaining <= 0) return -1;
            int toRead = (int) Math.min(len, remaining);
            int n = super.read(b, off, toRead);
            if (n > 0) remaining -= n;
            return n;
        }
    }
    /** Đường dẫn tuyệt đối tới file (để lưu DB hoặc trả về). */
    public String absolutePath(String objectName) {
        return root.resolve(objectName).normalize().toString();
    }

    /** Đọc file để tải về. */

}