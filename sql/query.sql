-- 成员 A、B 共用 edu_admin。除最后的成绩查询外，其余查询不依赖 grade 表。
USE edu_admin;

-- 成员 B：教师、课程、教学班查询。
-- 1. 单表条件查询：计算机学院教师，按教师号排序。
SELECT teacher_no, teacher_name, title, department
FROM teacher
WHERE department = '计算机学院'
ORDER BY teacher_no;

-- 2. 单表条件查询：学分不低于 3 的课程，按学分降序、课程号升序。
SELECT course_no, course_name, credit, class_hours
FROM course
WHERE credit >= 3
ORDER BY credit DESC, course_no;

-- 3. 多表内连接：教学班及其课程、授课教师。
SELECT s.section_no, s.semester, c.course_no, c.course_name,
       t.teacher_no, t.teacher_name, s.capacity, s.class_time, s.location
FROM teaching_section s
INNER JOIN course c ON s.course_no = c.course_no
INNER JOIN teacher t ON s.teacher_no = t.teacher_no
ORDER BY s.section_no;

-- 4. 左连接：尚未开设教学班的课程。
SELECT c.course_no, c.course_name, s.section_no
FROM course c
LEFT JOIN teaching_section s ON c.course_no = s.course_no
WHERE s.section_no IS NULL
ORDER BY c.course_no;

-- 5. 分组统计：每位已开课教师的教学班数量。
SELECT t.teacher_no, t.teacher_name, COUNT(s.section_no) AS section_count
FROM teacher t
INNER JOIN teaching_section s ON t.teacher_no = s.teacher_no
GROUP BY t.teacher_no, t.teacher_name
HAVING COUNT(s.section_no) >= 1
ORDER BY section_count DESC, t.teacher_no;

-- 成员 A：学生和选课查询。
-- 6. 单表条件查询：按专业查询学生并排序。
SELECT student_id, student_name, gender, major, class_name
FROM student
WHERE major = '计算机科学与技术'
ORDER BY student_id;

-- 7. 多表查询：查询指定学生的全部选课记录（包括已退记录）。
SELECT s.student_id, s.student_name, e.enrollment_id,
       e.section_no, e.status, e.enrolled_at
FROM student AS s
LEFT JOIN enrollment AS e ON s.student_id = e.student_id
WHERE s.student_id = 'S2024001'
ORDER BY e.enrollment_id;

-- 8. 学生课表与已选课程：显示课程、学期、上课时间和地点。
SELECT e.enrollment_id, e.section_no, c.course_name,
       ts.semester, ts.class_time, ts.location,
       e.status, e.enrolled_at
FROM enrollment AS e
JOIN teaching_section AS ts ON e.section_no = ts.section_no
JOIN course AS c ON ts.course_no = c.course_no
WHERE e.student_id = 'S2024001' AND e.status = '已选'
ORDER BY ts.semester, ts.class_time, e.enrollment_id;

-- 9. 嵌套查询（NOT EXISTS）：没有任何有效选课记录的学生。
SELECT s.student_id, s.student_name, s.major, s.class_name
FROM student AS s
WHERE NOT EXISTS (
    SELECT 1
    FROM enrollment AS e
    WHERE e.student_id = s.student_id AND e.status = '已选'
)
ORDER BY s.student_id;

-- 10. 嵌套查询（IN）：已选择“数据库系统”课程的学生。
SELECT s.student_id, s.student_name, s.major, s.class_name
FROM student AS s
WHERE s.student_id IN (
    SELECT e.student_id
    FROM enrollment AS e
    JOIN teaching_section AS ts ON e.section_no = ts.section_no
    JOIN course AS c ON ts.course_no = c.course_no
    WHERE c.course_name = '数据库系统' AND e.status = '已选'
)
ORDER BY s.student_id;

-- 11. 学生成绩：需成员 B 创建 grade 表后执行；不创建或修改该表。
SELECT e.enrollment_id, e.section_no, c.course_name,
       g.score, g.is_recorded
FROM enrollment AS e
JOIN teaching_section AS ts ON e.section_no = ts.section_no
JOIN course AS c ON ts.course_no = c.course_no
LEFT JOIN grade AS g ON e.enrollment_id = g.enrollment_id
WHERE e.student_id = 'S2024001' AND e.status = '已选'
ORDER BY e.enrollment_id;
