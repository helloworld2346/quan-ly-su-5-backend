//package org.example.quanlysu5.Service.Impl;
//
//import lombok.AccessLevel;
//import lombok.RequiredArgsConstructor;
//import lombok.experimental.FieldDefaults;
//import lombok.extern.slf4j.Slf4j;
//import org.example.quanlysu5.Dto.Request.UsbVerifyRequest;
//import org.example.quanlysu5.Dto.Response.AuthenticationResponse;
//import org.example.quanlysu5.Dto.Response.ChallengeResponse;
//import org.example.quanlysu5.Enum.DoiTuongNhatKy;
//import org.example.quanlysu5.Enum.HanhDongNhatKy;
//import org.example.quanlysu5.Enum.TrangThaiNhatKy;
//import org.example.quanlysu5.Exception.AppException;
//import org.example.quanlysu5.Exception.ErrorCode;
//import org.example.quanlysu5.Dto.Request.NhatKyRequest;
//import org.example.quanlysu5.Module.TaikhoanEntity;
//import org.example.quanlysu5.Module.UsbDeviceEntity;
//import org.example.quanlysu5.Repo.TaiKhoanRepo;
//import org.example.quanlysu5.Repo.UsbDeviceRepo;
//import org.example.quanlysu5.Service.NhatKyService;
//import org.springframework.stereotype.Service;
//
//import javax.crypto.Mac;
//import javax.crypto.spec.SecretKeySpec;
//import java.nio.charset.StandardCharsets;
//import java.security.MessageDigest;
//import java.security.SecureRandom;
//import java.util.Base64;
//
//@Service
//@RequiredArgsConstructor
//@Slf4j
//@FieldDefaults(level = AccessLevel.PRIVATE, makeFinal = true)
//public class UsbAuthService {
//
//    UsbDeviceRepo usbDeviceRepo;
//    TaiKhoanRepo taiKhoanRepo;
//    NonceStore nonceStore;
//    NhatKyService nhatKyService;
//    AuthenticationService authenticationService;
//
//    static SecureRandom SECURE_RANDOM = new SecureRandom();
//
//    /** GET /auth/challenge */
//    public ChallengeResponse challenge(String deviceId) {
//        UsbDeviceEntity device = usbDeviceRepo.findByDeviceId(deviceId)
//                .orElseThrow(() -> new AppException(ErrorCode.USB_NOT_FOUND));
//
//        if (!Boolean.TRUE.equals(device.getActive())) {
//            throw new AppException(ErrorCode.USB_INACTIVE);
//        }
//
//        byte[] raw = new byte[32];
//        SECURE_RANDOM.nextBytes(raw);
//        String nonce = Base64.getEncoder().encodeToString(raw);
//
//        nonceStore.save(deviceId, nonce);
//        return ChallengeResponse.builder().nonce(nonce).build();
//    }
//
//    /** POST /auth/verify */
//    public AuthenticationResponse verify(UsbVerifyRequest request) {
//        String deviceId = request.getDeviceId();
//
//        // 1. Lấy nonce one-time; hết hạn/không có -> 401
//        String nonce = nonceStore.consume(deviceId);
//        if (nonce == null) {
//            throw new AppException(ErrorCode.NONCE_INVALID);
//        }
//
//        // 2. Tra USB
//        UsbDeviceEntity device = usbDeviceRepo.findByDeviceId(deviceId)
//                .orElseThrow(() -> new AppException(ErrorCode.USB_NOT_FOUND));
//
//        if (!Boolean.TRUE.equals(device.getActive())) {
//            throw new AppException(ErrorCode.USB_INACTIVE);
//        }
//
//        // 3. So serial
//        if (!device.getHardwareSerial().equals(request.getHardwareSerial())) {
//            throw new AppException(ErrorCode.USB_SERIAL_MISMATCH);
//        }
//
//        // 4. Tính lại HMAC = Base64(HmacSHA256(secret, nonce + deviceId + serial))
//        String expected = hmacBase64(
//                device.getSecret(),
//                nonce + deviceId + request.getHardwareSerial()
//        );
//
//        // 5. So sánh constant-time
//        boolean ok = MessageDigest.isEqual(
//                expected.getBytes(StandardCharsets.UTF_8),
//                request.getHmac() == null
//                        ? new byte[0]
//                        : request.getHmac().getBytes(StandardCharsets.UTF_8)
//        );
//        if (!ok) {
//            throw new AppException(ErrorCode.USB_HMAC_INVALID);
//        }
//
//        // 6. Phát JWT bằng logic sẵn có
//        TaikhoanEntity account = taiKhoanRepo
//                .findByTenDangNhapIgnoreCaseAndIsDeleted(device.getTenDangNhap())
//                .orElseThrow(() -> new AppException(ErrorCode.ACCOUNT_NOT_FOUND));
//
//        if (Boolean.TRUE.equals(account.getKhoa())) {
//            throw new AppException(ErrorCode.ACCOUNT_LOCKED);
//        }
//
//        String token = authenticationService.issueToken(account);
//
//        nhatKyService.createNhatKy(NhatKyRequest.builder()
//                .doiTuong(DoiTuongNhatKy.TAI_KHOAN)
//                .hanhDong(HanhDongNhatKy.LOGIN)
//                .taiKhoan(account.getIdTaiKhoan())
//                .trangThai(TrangThaiNhatKy.THANH_CONG)
//                .moTa("Tài khoản " + account.getTenTaiKhoan()
//                        + " đăng nhập bằng USB (deviceId=" + deviceId + ")")
//                .build());
//
//        return AuthenticationResponse.builder().token(token).authenticated(true).build();
//    }
//
//    public static String hmacBase64(String secret, String message) {
//        try {
//            Mac mac = Mac.getInstance("HmacSHA256");
//            mac.init(new SecretKeySpec(secret.getBytes(StandardCharsets.UTF_8), "HmacSHA256"));
//            byte[] out = mac.doFinal(message.getBytes(StandardCharsets.UTF_8));
//            return Base64.getEncoder().encodeToString(out);
//        } catch (Exception e) {
//            throw new AppException(ErrorCode.USB_HMAC_INVALID);
//        }
//    }
//}