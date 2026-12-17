package com.lethien.user_service.dto;

import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import lombok.*;

import java.util.List;
import java.util.UUID;

/**
 * BatchUserIdsRequest — danh sách userId cần tra cứu tên (inter-service).
 *
 * Giới hạn 100 id mỗi lần gọi để một request không biến thành truy vấn khổng lồ.
 * Trang catalog tối đa 50 khóa học nên không bao giờ chạm tới giới hạn này.
 */
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class BatchUserIdsRequest {

    @NotNull(message = "userIds is required")
    @Size(max = 100, message = "At most 100 userIds per request")
    private List<@NotNull(message = "userIds must not contain null") UUID> userIds;
}
