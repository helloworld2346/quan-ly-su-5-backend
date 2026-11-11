package org.example.quanlysu5.Config;

import org.example.quanlysu5.Enum.DoiTuongNhatKy;
import org.example.quanlysu5.Enum.HanhDongNhatKy;

import java.lang.annotation.*;

@Target(ElementType.METHOD)
@Retention(RetentionPolicy.RUNTIME)
public @interface AuditLog {
    DoiTuongNhatKy doiTuong();
    HanhDongNhatKy hanhDong();
    String moTa() default "";
}