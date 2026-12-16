package com.lethien.course_service.client;

import java.util.UUID;

/**
 * UserSummary — thông tin tối thiểu của một người dùng để hiển thị (tên, ảnh đại diện).
 * Mirror của InternalUserSummaryResponse bên User Service.
 */
public record UserSummary(UUID userId, String fullName, String avatarUrl) {
}
