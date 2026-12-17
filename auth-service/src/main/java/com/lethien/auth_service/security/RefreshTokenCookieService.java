package com.lethien.auth_service.security;

import com.lethien.auth_service.dto.RefreshTokenRequest;
import com.lethien.auth_service.exception.OriginNotAllowedException;
import com.lethien.auth_service.service.AuthResult;
import jakarta.servlet.http.Cookie;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import lombok.Getter;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpHeaders;
import org.springframework.http.ResponseCookie;
import org.springframework.stereotype.Component;
import org.springframework.util.StringUtils;
import org.springframework.web.util.WebUtils;

import java.util.List;
import java.util.Locale;

/**
 * RefreshTokenCookieService — MỘT chỗ duy nhất quyết định refresh token đi vào/ra qua cookie.
 *
 * Cookie: HttpOnly (JavaScript không đọc được), SameSite=Lax, Path=/api/auth
 * (trình duyệt chỉ gửi tới /api/auth/*), Secure theo cấu hình (bật ở production, HTTPS).
 *
 * Thứ tự lấy token ở request refresh-token và logout:
 *   1. Token trong body, nếu client gửi rõ ràng (Postman, mobile, script)
 *   2. Nếu không có, token trong cookie (trình duyệt)
 * Body được ưu tiên vì cookie là thứ ngầm định: Postman dùng chung một cookie jar cho mọi
 * user, nếu ưu tiên cookie thì refresh của user A sẽ lấy nhầm token của user B vừa login sau.
 */
@Component
@Slf4j
public class RefreshTokenCookieService {

    private final String cookieName;
    private final String path;
    private final String sameSite;
    private final boolean secure;
    /**
     * -- GETTER --
     * true = giai đoạn chuyển tiếp: vẫn trả refreshToken trong body.
     */
    @Getter
    private final boolean refreshTokenInBody;
    private final List<String> allowedOrigins;

    public RefreshTokenCookieService(
            @Value("${auth.refresh-cookie.name:refresh_token}") String cookieName,
            @Value("${auth.refresh-cookie.path:/api/auth}") String path,
            @Value("${auth.refresh-cookie.same-site:Lax}") String sameSite,
            @Value("${auth.refresh-cookie.secure:false}") boolean secure,
            @Value("${auth.refresh-token-in-body:true}") boolean refreshTokenInBody,
            @Value("${auth.allowed-origins:http://localhost:3000}") List<String> allowedOrigins) {

        this.cookieName = cookieName;
        this.path = path;
        this.sameSite = sameSite;
        this.secure = secure;
        this.refreshTokenInBody = refreshTokenInBody;
        this.allowedOrigins = allowedOrigins.stream()
                .map(RefreshTokenCookieService::normalizeOrigin)
                .filter(StringUtils::hasText)
                .toList();

        log.info("Refresh cookie: name={}, path={}, sameSite={}, secure={}, refreshTokenInBody={}, allowedOrigins={}",
                cookieName, path, sameSite, secure, refreshTokenInBody, this.allowedOrigins);
    }

    /** Lấy refresh token: body trước, cookie sau. Trả null nếu không có cả hai. */
    public String resolveToken(RefreshTokenRequest body, HttpServletRequest request) {
        if (body != null && StringUtils.hasText(body.getRefreshToken())) {
            return body.getRefreshToken();
        }
        Cookie cookie = WebUtils.getCookie(request, cookieName);
        return cookie != null && StringUtils.hasText(cookie.getValue()) ? cookie.getValue() : null;
    }

    /** Ghi cookie refresh token. persistent=false thì không đặt Max-Age (cookie phiên). */
    public void addCookie(HttpServletResponse response, AuthResult result) {
        ResponseCookie.ResponseCookieBuilder builder = base(result.refreshToken());
        if (result.persistent()) {
            builder.maxAge(result.refreshTtl());
        }
        response.addHeader(HttpHeaders.SET_COOKIE, builder.build().toString());
    }

    /** Xóa cookie: cùng name, path, attribute nhưng Max-Age=0. */
    public void clearCookie(HttpServletResponse response) {
        response.addHeader(HttpHeaders.SET_COOKIE, base("").maxAge(0).build().toString());
    }

    /**
     * Chống request giả mạo từ trang khác (lớp phụ cho SameSite).
     * Không có header Origin (Postman, server-to-server) thì cho qua: các client đó không phải
     * trình duyệt nên không bị lợi dụng cookie của người dùng.
     */
    public void verifyOrigin(HttpServletRequest request) {
        String origin = request.getHeader(HttpHeaders.ORIGIN);
        if (!StringUtils.hasText(origin)) {
            return;
        }
        if (!allowedOrigins.contains(normalizeOrigin(origin))) {
            log.warn("Rejected request with disallowed Origin: {}", origin);
            throw new OriginNotAllowedException("Origin is not allowed");
        }
    }

    private ResponseCookie.ResponseCookieBuilder base(String value) {
        return ResponseCookie.from(cookieName, value)
                .httpOnly(true)
                .secure(secure)
                .sameSite(sameSite)
                .path(path);
    }

    private static String normalizeOrigin(String origin) {
        String s = origin == null ? "" : origin.trim().toLowerCase(Locale.ROOT);
        return s.endsWith("/") ? s.substring(0, s.length() - 1) : s;
    }
}