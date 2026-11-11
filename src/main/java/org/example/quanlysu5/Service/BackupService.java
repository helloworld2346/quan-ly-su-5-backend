package org.example.quanlysu5.Service;

import org.springframework.stereotype.Service;

import java.time.LocalDate;
import java.time.YearMonth;

@Service

public interface BackupService {
    String backupToSql();                         // giữ nguyên (backup toàn bộ)

    // Backup cấu trúc DB + data các bảng cấu hình (dùng để dựng lại DB)
    String backupSchema();

    // Backup data các bảng nghiệp vụ trong [from, to), đặt tên theo label (vd "tuan_2026-07-20")
    String backupDataRange(LocalDate from, LocalDate to, String label);

    // Gộp data cả tháng thành 1 file, xóa các file tuần của tháng đó
    String backupMonthAndCleanup(YearMonth thang);
}
