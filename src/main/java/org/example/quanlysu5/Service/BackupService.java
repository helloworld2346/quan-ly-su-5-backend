package org.example.quanlysu5.Service;

import org.springframework.stereotype.Service;

@Service

public interface BackupService {
    // trả về đường dẫn file .sql đã tạo
    String backupToSql();
}
