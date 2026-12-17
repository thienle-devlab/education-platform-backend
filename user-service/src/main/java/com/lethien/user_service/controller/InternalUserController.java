package com.lethien.user_service.controller;

import com.lethien.common_lib.dto.ApiResponse;
import com.lethien.user_service.dto.BatchUserIdsRequest;
import com.lethien.user_service.dto.InternalUserResponse;
import com.lethien.user_service.dto.InternalUserSummaryResponse;
import com.lethien.user_service.entity.User;
import com.lethien.user_service.exception.UserNotFoundException;
import com.lethien.user_service.repository.UserProfileRepository;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.ResponseEntity;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.bind.annotation.*;

import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;
import java.util.UUID;

/**
 * InternalUserController — inter-service endpoints cho User Service.
 *
 * Base path: /internal/users
 *
 * Bảo mật: InternalApiKeyFilter — chỉ cho phép request có
 * header X-Internal-Api-Key đúng giá trị. Không cần JWT.
 *
 * Hiện tại được gọi bởi:
 *   - Course Service (UserServiceClient)
 *     → GET /internal/users/account/{accountId}
 *       để map accountId → userId + roles
 *
 * KHÔNG expose ra public API gateway —
 * chỉ accessible trong Docker internal network.
 */
@RestController
@RequestMapping("/internal/users")
@RequiredArgsConstructor
@Slf4j
public class InternalUserController {

    private final UserProfileRepository userProfileRepository;

    // ============================================
    // GET /internal/account/{accountId}
    // ============================================

    /**
     * Map accountId (từ Auth Service JWT) → userId + roles.
     *
     * Called by: Course Service — UserServiceClient
     * Use cases:
     *   - Verify instructor ownership khi tạo/sửa/xóa course
     *   - Verify role trước khi thực hiện action
     *   - Lấy userId thật để lưu vào enrollments, submissions
     *
     * @param accountId accountId từ JWT claim
     */

    @GetMapping("/account/{accountId}")
    @Transactional(readOnly = true)
    public ResponseEntity<ApiResponse<InternalUserResponse>> getUserByAccountId(@PathVariable UUID accountId) {

        log.info("Internal: getUserByAccountId: accountId={}", accountId);

        User user = userProfileRepository.findByAccountId(accountId)
                .orElseThrow(() -> new UserNotFoundException("User not found for accountId: " + accountId));

        InternalUserResponse response = InternalUserResponse.from(user);

        return ResponseEntity.ok(
                ApiResponse.success("User retrieved successfully", response)
        );
    }

    // ============================================
    // GET /internal/{userId}
    // ============================================

    /**
     * Lấy thông tin user theo userId (PK trong user_db).
     *
     * Called by: Course Service — khi cần lấy thông tin instructor
     * để hiển thị trong CourseResponse.
     *
     * @param userId user PK trong user_db
     */
    @GetMapping("/{userId}")
    @Transactional(readOnly = true)
    public ResponseEntity<ApiResponse<InternalUserResponse>> getUserById(@PathVariable UUID userId) {

        log.info("Internal: getUserById: userId={}", userId);

        User user = userProfileRepository.findById(userId)
                .orElseThrow(() -> new UserNotFoundException(
                        "User not found: " + userId
                ));

        InternalUserResponse response = InternalUserResponse.from(user);

        return ResponseEntity.ok(
                ApiResponse.success("User retrieved successfully", response)
        );
    }

    // ============================================
    // POST /internal/users/batch
    // ============================================

    /**
     * Tra cứu tên và ảnh đại diện của nhiều user theo lô.
     *
     * Called by: Course Service — một lần cho cả trang catalog (tối đa 50 giảng viên),
     * thay vì một lần cho mỗi khóa học.
     *
     * Dùng POST (không phải GET) vì danh sách id nằm trong body: 100 UUID trên URL dài gần 4KB,
     * chạm giới hạn header của nhiều proxy. Đây vẫn là thao tác chỉ đọc.
     *
     * - id trùng được gộp, id không tồn tại bị bỏ qua (không báo lỗi)
     * - danh sách rỗng trả về danh sách rỗng, không chạm database
     * - chỉ trả userId, fullName, avatarUrl (không email, không roles)
     */
    @PostMapping("/batch")
    public ResponseEntity<ApiResponse<List<InternalUserSummaryResponse>>> getUsersByIds(
            @Valid @RequestBody BatchUserIdsRequest request) {

        Set<UUID> ids = new LinkedHashSet<>(request.getUserIds());
        log.info("Internal: getUsersByIds: count={}", ids.size());

        List<InternalUserSummaryResponse> users = ids.isEmpty()
                ? List.of()
                : userProfileRepository.findSummariesByIdIn(ids).stream()
                .map(InternalUserSummaryResponse::from)
                .toList();

        return ResponseEntity.ok(
                ApiResponse.success("Users retrieved successfully", users)
        );
    }

}
