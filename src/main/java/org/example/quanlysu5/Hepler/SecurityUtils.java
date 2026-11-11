package org.example.quanlysu5.Hepler;

import jakarta.servlet.http.HttpServletRequest;
import lombok.RequiredArgsConstructor;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.stereotype.Component;
import org.springframework.web.context.request.RequestContextHolder;
import org.springframework.web.context.request.ServletRequestAttributes;

import java.io.BufferedReader;
import java.io.InputStreamReader;
import java.net.InetAddress;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

@Component
@RequiredArgsConstructor
public class SecurityUtils {

    public static Jwt getJwt() {
        Authentication authentication =
                SecurityContextHolder.getContext().getAuthentication();

        if (authentication == null || !(authentication.getPrincipal() instanceof Jwt jwt)) {
            return null;
        }

        return jwt;
    }

    public static String getUsername() {
        Jwt jwt = getJwt();
        return jwt == null ? null : jwt.getClaimAsString("userName");
    }

    public static String getToken() {
        Jwt jwt = getJwt();
        return jwt == null ? null : jwt.getTokenValue();
    }

    public static String getClaim(String claimName) {
        Jwt jwt = getJwt();
        return jwt == null ? null : jwt.getClaimAsString(claimName);
    }
    private static HttpServletRequest getCurrentRequest() {
        if (!(RequestContextHolder.getRequestAttributes()
                instanceof ServletRequestAttributes attrs)) {
            return null; // ví dụ: chạy trong scheduler, không có request
        }
        return attrs.getRequest();
    }

    public static String getCurrentHttpMethod() {
        HttpServletRequest req = getCurrentRequest();
        return req == null ? null : req.getMethod();
    }

    public static String getCurrentUri() {
        HttpServletRequest req = getCurrentRequest();
        return req == null ? null : req.getRequestURI();
    }

    public static String getCurrentIp() {
        HttpServletRequest req = getCurrentRequest();
        if (req == null) {
            return null;
        }
        String xff = req.getHeader("X-Forwarded-For");
        if (xff != null && !xff.isBlank()) {
            return xff.split(",")[0].trim(); // IP thật khi qua proxy/nginx
        }
        return req.getRemoteAddr();
    }
    public static String getCurrentMac() {
        String ip = getCurrentIp();
        if (ip == null || ip.isBlank()) {
            return null;
        }
        // Bỏ qua localhost / IPv6 loopback
        if (ip.equals("127.0.0.1") || ip.equals("0:0:0:0:0:0:0:1") || ip.equals("::1")) {
            return null;
        }
        try {
            // Kích hoạt tạo entry ARP (gửi gói tới IP) — có thể bị firewall chặn ICMP
            try {
                InetAddress.getByName(ip).isReachable(300);
            } catch (Exception ignore) {
                // vẫn thử đọc ARP dù ping thất bại
            }

            String os = System.getProperty("os.name").toLowerCase();
            ProcessBuilder pb;
            if (os.contains("win")) {
                pb = new ProcessBuilder("arp", "-a", ip);
            } else {
                // Linux: ip neigh chính xác hơn arp
                pb = new ProcessBuilder("ip", "neigh", "show", ip);
            }
            pb.redirectErrorStream(true);
            Process process = pb.start();

            // MAC dạng aa:bb:cc:dd:ee:ff hoặc aa-bb-cc-dd-ee-ff
            Pattern macPattern = Pattern.compile(
                    "([0-9a-fA-F]{2}[:-]){5}[0-9a-fA-F]{2}");

            try (BufferedReader reader = new BufferedReader(
                    new InputStreamReader(process.getInputStream()))) {
                String line;
                while ((line = reader.readLine()) != null) {
                    // với 'arp -a <ip>' Windows in mọi dòng chứa ip; lọc theo ip cho chắc
                    if (line.contains(ip)) {
                        Matcher m = macPattern.matcher(line);
                        if (m.find()) {
                            return m.group().replace('-', ':').toLowerCase();
                        }
                    }
                }
            }
            process.waitFor();
        } catch (Exception e) {
            return null;
        }
        return null;
    }
}
