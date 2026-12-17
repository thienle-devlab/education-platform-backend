package com.lethien.auth_service.service;

import com.lethien.auth_service.dto.LoginResponse;

import java.time.Duration;

/**
 * Kết quả đăng nhập hoặc refresh trả từ AuthService về controller.
 *
 * refreshToken KHÔNG nằm trong LoginResponse: controller quyết định đặt nó vào cookie
 * và/hoặc body (theo cờ auth.refresh-token-in-body).
 *
 * @param response     phần trả về trong body (chưa có refreshToken)
 * @param refreshToken giá trị refresh token mới
 * @param refreshTtl   thời hạn của refresh token (dùng làm Max-Age của cookie)
 * @param persistent   true = cookie có Max-Age (ghi nhớ đăng nhập); false = cookie phiên
 */
public record AuthResult (LoginResponse response,
                          String refreshToken,
                          Duration refreshTtl,
                          boolean persistent) {
}
