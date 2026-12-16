-- ============================================================
-- P2b: courses.total_reviews (denormalized, do trigger cập nhật)
-- Chạy trên course_db. An toàn khi chạy lại (idempotent).
-- ============================================================
BEGIN;

-- 1) Cột mới. Ràng buộc nằm cùng mệnh đề ADD COLUMN IF NOT EXISTS nên cũng được bỏ qua khi chạy lại.
ALTER TABLE courses
    ADD COLUMN IF NOT EXISTS total_reviews INTEGER NOT NULL DEFAULT 0
        CONSTRAINT chk_courses_total_reviews CHECK (total_reviews >= 0);

COMMENT ON COLUMN courses.total_reviews IS
    'Denormalized — tự động cập nhật bởi trigger trigger_rating_update';

-- 2) Trigger function: cập nhật average_rating VÀ total_reviews trong cùng một lần quét course_reviews.
--    CREATE OR REPLACE giữ nguyên trigger trigger_rating_update đang gắn vào hàm này.
CREATE OR REPLACE FUNCTION update_course_average_rating()
RETURNS TRIGGER AS $$
DECLARE
    v_course_id UUID;
BEGIN
    IF TG_OP = 'DELETE' THEN
        v_course_id := OLD.course_id;
    ELSE
        v_course_id := NEW.course_id;
    END IF;

    UPDATE courses c
    SET average_rating = s.avg_rating,
        total_reviews  = s.review_count,
        updated_at     = CURRENT_TIMESTAMP
    FROM (
        SELECT ROUND(AVG(rating)::NUMERIC, 2) AS avg_rating,
               COUNT(*)::INTEGER              AS review_count
        FROM course_reviews
        WHERE course_id = v_course_id
    ) s
    WHERE c.id = v_course_id;

    RETURN NULL;
END;
$$ LANGUAGE plpgsql;

-- 3) Điền số liệu cho các khóa học đã có đánh giá từ trước.
--    (Trigger updated_at sẽ làm updated_at của các khóa này đổi sang thời điểm chạy. Vô hại.)
UPDATE courses c
SET total_reviews = s.cnt
FROM (
    SELECT course_id, COUNT(*)::INTEGER AS cnt
    FROM course_reviews
    GROUP BY course_id
) s
WHERE c.id = s.course_id
  AND c.total_reviews <> s.cnt;

COMMIT;

-- ============================================================
-- Kiểm tra (chạy riêng sau khi COMMIT). Kết quả mong đợi: 0 dòng.
-- ============================================================
-- SELECT c.id, c.total_reviews, COUNT(r.id) AS actual
-- FROM courses c
-- LEFT JOIN course_reviews r ON r.course_id = c.id
-- GROUP BY c.id, c.total_reviews
-- HAVING c.total_reviews <> COUNT(r.id);