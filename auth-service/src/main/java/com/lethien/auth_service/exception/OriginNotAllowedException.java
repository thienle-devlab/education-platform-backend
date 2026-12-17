package com.lethien.auth_service.exception;

/**
 * Ném khi request refresh-token hoặc logout (xác thực bằng cookie) có header Origin
 * không nằm trong danh sách auth.allowed-origins. Trả 403 ORIGIN_NOT_ALLOWED.
 */
public class OriginNotAllowedException extends RuntimeException {
    public OriginNotAllowedException(String message) {
        super(message);
    }
}
