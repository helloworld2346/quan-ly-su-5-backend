package org.example.quanlysu5.Config;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.aspectj.lang.ProceedingJoinPoint;
import org.aspectj.lang.annotation.Around;
import org.aspectj.lang.annotation.Aspect;
import org.aspectj.lang.reflect.MethodSignature;
import org.example.quanlysu5.Dto.Request.NhatKyRequest;
import org.example.quanlysu5.Enum.TrangThaiNhatKy;
import org.example.quanlysu5.Hepler.SecurityUtils;
import org.example.quanlysu5.Repo.TaiKhoanRepo;
import org.example.quanlysu5.Service.NhatKyService;
import org.springframework.stereotype.Component;

import java.lang.reflect.Method;

@Aspect
@Component
@RequiredArgsConstructor
@Slf4j
public class AuditLogAspect {

    private final NhatKyService nhatKyService;
    private final TaiKhoanRepo taiKhoanRepo;

    @Around("@annotation(org.example.quanlysu5.Config.AuditLog)")
    public Object ghiNhatKy(ProceedingJoinPoint joinPoint) throws Throwable {

        MethodSignature signature = (MethodSignature) joinPoint.getSignature();
        Method method = signature.getMethod();
        AuditLog auditLog = method.getAnnotation(AuditLog.class);

        String username = SecurityUtils.getUsername();
        String taiKhoan = resolveTaiKhoanId(username);

        try {
            Object result = joinPoint.proceed();

            ghiNhatKyAnToan(NhatKyRequest.builder()
                    .doiTuong(auditLog.doiTuong())
                    .hanhDong(auditLog.hanhDong())
                    .taiKhoan(taiKhoan)
                    .trangThai(TrangThaiNhatKy.THANH_CONG)
                    .moTa("Tài khoản " + username + " "
                            + (auditLog.moTa().isBlank()
                            ? method.getName() + " thành công"
                            : auditLog.moTa()))
                    .build());

            return result;

        } catch (Throwable ex) {
            ghiNhatKyAnToan(NhatKyRequest.builder()
                    .doiTuong(auditLog.doiTuong())
                    .hanhDong(auditLog.hanhDong())
                    .taiKhoan(taiKhoan)
                    .trangThai(TrangThaiNhatKy.THAT_BAI)
                    .moTa("Tài khoản " + username + " thất bại: " + ex.getMessage())
                    .thongBaoLoi(ex.getMessage())
                    .build());
            throw ex;
        }
    }

    /** Ưu tiên id từ claim "sub"; nếu null thì tra theo tên đăng nhập. */
    private String resolveTaiKhoanId(String username) {
        String id = SecurityUtils.getClaim("sub");
        if (id != null) {
            return id;
        }
        if (username == null || username.isBlank()) {
            return null;
        }
        return taiKhoanRepo
                .findByTenDangNhapIgnoreCaseAndIsDeleted(username, false)
                .map(tk -> tk.getIdTaiKhoan())
                .orElse(null);
    }

    /** Không để việc ghi nhật ký làm hỏng luồng chính. */
    private void ghiNhatKyAnToan(NhatKyRequest request) {
        if (request.getTaiKhoan() == null) {
            log.warn("Bỏ qua ghi nhật ký vì không xác định được tài khoản");
            return;
        }
        try {
            nhatKyService.createNhatKy(request);
        } catch (Exception e) {
            log.error("Ghi nhật ký thất bại: {}", e.getMessage());
        }
    }
}