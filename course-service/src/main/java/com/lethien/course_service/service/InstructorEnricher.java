package com.lethien.course_service.service;

import com.lethien.course_service.client.UserServiceClient;
import com.lethien.course_service.client.UserSummary;
import com.lethien.course_service.dto.CourseResponse;
import com.lethien.course_service.dto.CourseSummaryResponse;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

import java.util.*;
import java.util.stream.Collectors;

/**
 * InstructorEnricher — gắn tên và ảnh đại diện giảng viên vào response.
 *
 * Course Service chỉ lưu instructorId. Tên nằm ở User Service, nên sau khi đọc xong khóa học
 * ta gom các instructorId KHÁC NHAU của cả trang và hỏi User Service MỘT lần.
 *
 * QUAN TRỌNG: phải gọi từ controller, SAU KHI service đã trả về (transaction đã đóng).
 * Nếu gọi bên trong @Transactional, một lần gọi chậm sang User Service (tối đa 2 giây)
 * sẽ giữ nguyên một kết nối database trong suốt thời gian chờ.
 *
 * User Service lỗi thì các field instructorName/instructorAvatarUrl giữ nguyên null.
 */
@Component
@RequiredArgsConstructor
public class InstructorEnricher {

    private final UserServiceClient userServiceClient;

    /** Dùng cho danh sách (catalog, search): một lần gọi cho cả trang. */
    public void enrichSummaries(List<CourseSummaryResponse> courses) {
        if (courses == null || courses.isEmpty()) {
            return;
        }

        Set<UUID> instructorIds = courses.stream()
                .map(CourseSummaryResponse::getInstructorId)
                .filter(Objects::nonNull)
                .collect(Collectors.toSet());

        Map<UUID, UserSummary> byId = userServiceClient.getUserSummaries(instructorIds);
        if (byId.isEmpty()) {
            return;
        }

        for (CourseSummaryResponse course : courses) {
            UserSummary instructor = byId.get(course.getInstructorId());
            if (instructor != null) {
                course.setInstructorName(instructor.fullName());
                course.setInstructorAvatarUrl(instructor.avatarUrl());
            }
        }
    }

    /** Dùng cho trang chi tiết khóa học. */
    public void enrich(CourseResponse course) {
        if (course == null || course.getInstructorId() == null) {
            return;
        }

        UserSummary instructor = userServiceClient
                .getUserSummaries(List.of(course.getInstructorId()))
                .get(course.getInstructorId());

        if (instructor != null) {
            course.setInstructorName(instructor.fullName());
            course.setInstructorAvatarUrl(instructor.avatarUrl());
        }
    }
}
