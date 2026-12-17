package com.lethien.user_service.dto;

import com.lethien.user_service.repository.UserSummaryView;
import lombok.*;

import java.util.UUID;

/**
 * InternalUserSummaryResponse — thông tin tối thiểu để hiển thị một người dùng trong
 * response của service khác (ví dụ tên giảng viên trên thẻ khóa học).
 *
 * CỐ Ý không có email, số điện thoại, roles: endpoint tra cứu theo lô chỉ phục vụ việc hiển thị.
 * Dùng InternalUserResponse (GET /internal/users/{id}) khi cần dữ liệu đầy đủ hơn.
 */
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class InternalUserSummaryResponse {

    private UUID userId;
    private String fullName;
    private String avatarUrl;

    public static InternalUserSummaryResponse from(UserSummaryView view) {
        return InternalUserSummaryResponse.builder()
                .userId(view.getId())
                .fullName(view.getFullName())
                .avatarUrl(view.getAvatarUrl())
                .build();
    }
}
