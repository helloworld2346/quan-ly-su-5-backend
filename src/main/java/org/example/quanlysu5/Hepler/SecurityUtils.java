package org.example.quanlysu5.Hepler;

import jakarta.servlet.http.HttpServletRequest;
import lombok.RequiredArgsConstructor;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.stereotype.Component;
import org.springframework.web.context.request.RequestContextHolder;
import org.springframework.web.context.request.ServletRequestAttributes;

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
}
