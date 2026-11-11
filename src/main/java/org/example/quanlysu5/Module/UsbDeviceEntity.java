package org.example.quanlysu5.Module;

import jakarta.persistence.*;
import lombok.*;
import lombok.experimental.FieldDefaults;

@Entity
@Table(name = "usb_device") // đổi thành tên bảng USB thật trong DB
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
@FieldDefaults(level = AccessLevel.PRIVATE)
public class UsbDeviceEntity {

    @Id
    @Column(name = "device_id")
    String deviceId;

    @Column(name = "hardware_serial", nullable = false)
    String hardwareSerial;

    @Column(name = "secret", nullable = false)
    String secret;

    // true = active, false = inactive (đổi kiểu/cột nếu DB dùng VARCHAR 'active'/'inactive')
    @Column(name = "active", nullable = false)
    Boolean active;

    // Tài khoản mà USB này phát token cho — CẦN CHỐT & thêm cột này nếu chưa có
    @Column(name = "ten_dang_nhap", nullable = false)
    String tenDangNhap;
}