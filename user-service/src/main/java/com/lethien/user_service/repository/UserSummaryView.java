package com.lethien.user_service.repository;

import java.util.UUID;

/**
 * UserSummaryView — projection chỉ gồm 3 cột cần cho việc hiển thị tên.
 *
 * Dùng projection thay vì nạp cả entity User: không kéo theo userRoles và userSetting,
 * và câu SQL chỉ SELECT 3 cột.
 */
public interface UserSummaryView {
    UUID getId();
    String getFullName();
    String getAvatarUrl();
}
