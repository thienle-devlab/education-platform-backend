package com.lethien.course_service.repository;

import com.lethien.course_service.entity.Course;
import jakarta.persistence.criteria.CriteriaBuilder;
import jakarta.persistence.criteria.Expression;
import jakarta.persistence.criteria.Root;

import java.math.BigDecimal;
import java.util.Arrays;
import java.util.stream.Collectors;

/**
 * CourseSortOption — các trường được phép sắp xếp ở catalog công khai.
 *
 * Whitelist thay cho việc truyền thẳng sortBy vào Sort.by(): tên trường sai không còn gây 500,
 * và không ai sắp xếp được theo cột nội bộ không có index.
 */
public enum CourseSortOption {

    TOTAL_ENROLLMENTS("totalEnrollments"),
    PUBLISHED_AT("publishedAt"),
    AVERAGE_RATING("averageRating"),
    PRICE("price"),
    TITLE("title");

    private final String key;

    CourseSortOption(String key) {
        this.key = key;
    }

    public String getKey() {
        return key;
    }

    /** Tên trường sai → IllegalArgumentException → 400 INVALID_ARGUMENT. */
    public static CourseSortOption fromKey(String key) {
        for (CourseSortOption option : values()) {
            if (option.key.equals(key)) {
                return option;
            }
        }
        String allowed = Arrays.stream(values()).map(o -> o.key).collect(Collectors.joining(", "));
        throw new IllegalArgumentException("Invalid sortBy '" + key + "'. Allowed: " + allowed);
    }

    /**
     * Biểu thức dùng để ORDER BY.
     *
     * averageRating: khóa học chưa có đánh giá có average_rating = NULL. PostgreSQL xếp NULL
     * LÊN ĐẦU khi sắp xếp giảm dần, nên khóa chưa ai đánh giá sẽ đứng trước khóa 5 sao.
     * COALESCE(..., 0) đưa chúng xuống cuối.
     */
    public Expression<?> expression(Root<Course> root, CriteriaBuilder cb) {
        return switch (this) {
            case AVERAGE_RATING -> cb.coalesce(root.<BigDecimal>get("averageRating"), BigDecimal.ZERO);
            case TITLE -> cb.lower(root.<String>get("title"));
            default -> root.get(key);
        };
    }
}
