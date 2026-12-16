package com.lethien.course_service.repository;

import com.lethien.course_service.entity.*;
import jakarta.persistence.criteria.Predicate;
import jakarta.persistence.criteria.Root;
import jakarta.persistence.criteria.Subquery;
import org.springframework.data.jpa.domain.Specification;

import java.math.BigDecimal;
import java.util.Locale;

/**
 * Provides reusable specifications for filtering courses.
 * These specifications can be combined dynamically to build course queries.
 */
public class CourseSpecifications {

    private static final char LIKE_ESCAPE = '\\';

    /**
     * Filters courses that are currently published.
     *
     * @return a specification that matches courses with PUBLISHED status
     */
    public static Specification<Course> published() {
        return (root, query, criteriaBuilder) ->
                criteriaBuilder.equal(
                        root.get("status"),
                        CourseStatus.PUBLISHED
                );
    }

    /**
     * Filters courses by skill type when a skill type is provided.
     *
     * @param skillType the skill type to filter by, or null to skip this filter
     * @return a specification that matches the given skill type,
     *         or no additional restriction when skillType is null
     */
    public static Specification<Course> hasSkillType(SkillType skillType) {
        return (root, query, criteriaBuilder) ->
                skillType == null
                        ? null
                        : criteriaBuilder.equal(root.get("skillType"), skillType);
    }

    /**
     * Filters courses by difficulty level when a level is provided.
     *
     * @param level the course difficulty level to filter by,
     *              or null to skip this filter
     * @return a specification that matches the given level,
     *         or no additional restriction when level is null
     */
    public static Specification<Course> hasLevel(CourseLevel level) {
        return (root, query, criteriaBuilder) ->
                level == null
                        ? null
                        : criteriaBuilder.equal(root.get("level"), level);
    }

    /**
     * Filters courses whose price is less than or equal to the specified maximum price.
     *
     * @param maxPrice the maximum course price, or null to skip this filter
     * @return a specification that matches courses within the maximum price,
     *         or no additional restriction when maxPrice is null
     */
    public static Specification<Course> priceAtMost(BigDecimal maxPrice) {
        return (root, query, criteriaBuilder) ->
                maxPrice == null
                        ? null
                        : criteriaBuilder.lessThanOrEqualTo(
                                root.get("price"), maxPrice
                );
    }

    /**
     * Từ khóa: khớp tiêu đề, mô tả HOẶC một tag của khóa học, không phân biệt hoa thường.
     * Từ khóa null hoặc trống thì bỏ qua.
     *
     * Dùng EXISTS cho tag (thay vì JOIN) để một khóa học có nhiều tag khớp không bị lặp trong
     * kết quả phân trang. Ký tự % và _ trong từ khóa được coi là chữ thường, không phải ký tự đại diện.
     */
    public static Specification<Course> matchesKeyword(String keyword) {
        return (root, query, cb) -> {
            if (keyword == null || keyword.isBlank()) {
                return null;
            }
            String pattern = "%" + escapeLike(keyword.trim().toLowerCase(Locale.ROOT)) + "%";

            Predicate inTitle = cb.like(cb.lower(root.<String>get("title")), pattern, LIKE_ESCAPE);
            Predicate inDescription = cb.like(cb.lower(root.<String>get("description")), pattern, LIKE_ESCAPE);

            Subquery<Integer> tagMatch = query.subquery(Integer.class);
            Root<CourseTag> tag = tagMatch.from(CourseTag.class);
            tagMatch.select(cb.literal(1)).where(
                    cb.equal(tag.get("course"), root),
                    cb.like(cb.lower(tag.<String>get("tagName")), pattern, LIKE_ESCAPE)
            );

            return cb.or(inTitle, inDescription, cb.exists(tagMatch));
        };
    }

    /**
     * Sắp xếp. Đặt ORDER BY ngay trong Specification (thay vì Sort của Pageable) để xử lý được
     * COALESCE cho averageRating. Spring Data tự bỏ ORDER BY khỏi câu truy vấn đếm.
     *
     * Luôn thêm id làm khóa phụ: nhiều khóa học cùng giá trị sắp xếp (ví dụ cùng số học viên)
     * mà thiếu thứ tự phụ thì một khóa học có thể xuất hiện ở hai trang, hoặc biến mất.
     */
    public static Specification<Course> orderedBy(CourseSortOption sort, boolean ascending) {
        return (root, query, cb) -> {
            var expression = sort.expression(root, cb);
            query.orderBy(
                    ascending ? cb.asc(expression) : cb.desc(expression),
                    cb.asc(root.get("id"))
            );
            return null;
        };
    }

    private static String escapeLike(String s) {
        return s.replace("\\", "\\\\").replace("%", "\\%").replace("_", "\\_");
    }
}
