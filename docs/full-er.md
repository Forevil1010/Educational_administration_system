# 教学管理系统完整 E-R 设计

## 1. 实体与联系图

本图统一成员 A、B 的六实体模型。`teacher`、`course`、`teaching_section`、`grade` 由成员 B 创建；`student`、`enrollment` 由成员 A 创建。成绩表已经写入共用建表脚本。

```mermaid
erDiagram
    TEACHER ||--o{ TEACHING_SECTION : "授课"
    COURSE ||--o{ TEACHING_SECTION : "开设"
    STUDENT ||--o{ ENROLLMENT : "提交"
    TEACHING_SECTION ||--o{ ENROLLMENT : "被选择"
    ENROLLMENT ||--o| GRADE : "产生"

    TEACHER {
        VARCHAR teacher_no PK
        VARCHAR teacher_name
        VARCHAR title
        VARCHAR department
    }

    COURSE {
        VARCHAR course_no PK
        VARCHAR course_name
        DECIMAL credit
        INT class_hours
    }

    TEACHING_SECTION {
        VARCHAR section_no PK
        VARCHAR course_no FK
        VARCHAR teacher_no FK
        VARCHAR semester
        INT capacity
        VARCHAR class_time
        VARCHAR location
    }

    STUDENT {
        VARCHAR student_id PK
        VARCHAR student_name
        VARCHAR gender
        VARCHAR major
        VARCHAR class_name
    }

    ENROLLMENT {
        BIGINT enrollment_id PK
        VARCHAR student_id FK
        VARCHAR section_no FK
        VARCHAR status
        TIMESTAMP enrolled_at
        TIMESTAMP updated_at
    }

    GRADE {
        BIGINT enrollment_id PK, FK
        DECIMAL score
        BOOLEAN is_recorded
    }
```

## 2. 联系、基数与参与约束

| 联系 | 基数 | 参与约束与含义 |
|---|---|---|
| 教师—教学班 | 1:N | 一名教师可暂不授课或承担多个教学班；每个教学班必须且只能对应一名当前授课教师 |
| 课程—教学班 | 1:N | 一门课程可暂不开班或开设多个教学班；每个教学班必须且只能对应一门课程 |
| 学生—教学班 | M:N | 一名学生可选择多个教学班，一个教学班可被多名学生选择；由选课实体分解为两个 1:N 联系 |
| 学生—选课 | 1:N | 学生可以没有选课记录；每条选课必须且只能属于一名学生 |
| 教学班—选课 | 1:N | 教学班可以没有被选记录；每条选课必须且只能对应一个教学班 |
| 选课—成绩 | 1:0..1 | 一条选课最多产生一条成绩；成绩不能脱离已存在的选课单独出现 |

“选课—成绩”联系已由 `grade.enrollment_id` 主键兼外键落实：未选课不能登分，一条选课最多一条成绩。

## 3. 关系模式与责任边界

以下为统一后的关系模式，下划线语义以 `PK` 表示，外键以 `FK` 表示：

- `TEACHER(teacher_no PK, teacher_name, title, department)`——成员 B。
- `COURSE(course_no PK, course_name, credit, class_hours)`——成员 B。
- `TEACHING_SECTION(section_no PK, course_no FK, teacher_no FK, semester, capacity, class_time, location)`——成员 B。
- `STUDENT(student_id PK, student_name, gender, major, class_name)`——成员 A。
- `ENROLLMENT(enrollment_id PK, student_id FK, section_no FK, status, enrolled_at, updated_at)`——成员 A。
- `GRADE(enrollment_id PK/FK, score, is_recorded)`——成员 B。`score` 为 `DECIMAL(5,2)`，取值 0–100 或为空；`is_recorded = 1` 时分数必须有值。

外键对应关系：

1. `TEACHING_SECTION.course_no → COURSE.course_no`。
2. `TEACHING_SECTION.teacher_no → TEACHER.teacher_no`。
3. `ENROLLMENT.student_id → STUDENT.student_id`。
4. `ENROLLMENT.section_no → TEACHING_SECTION.section_no`。
5. `GRADE.enrollment_id → ENROLLMENT.enrollment_id`。

共同固定、不再各自改名的三组标识为：学号 `student_id VARCHAR(20)`、教学班号 `section_no VARCHAR(20)`、选课号 `enrollment_id BIGINT`。其中选课号在 A 的表中自增，B 的成绩表应使用相同的 `BIGINT` 类型并同时将其设为成绩主键和选课外键。

## 4. 关键业务约束在图中的落点

- 选课上的 `(student_id, section_no)` 唯一约束防止重复记录；`status` 区分“已选”和“已退”，退课不物理删除联系。
- 教学班容量保存在 `TEACHING_SECTION`，有效人数由 `ENROLLMENT` 中“已选”记录统计。A 的选课事务锁定教学班行后检查容量，避免并发超额。
- 成绩只挂在状态为「已选」的选课上。分数必须位于 0–100；未录入不建成绩行。`is_recorded = 0` 时分数为空，`is_recorded = 1` 时分数不能为空。
- 课程名、教师姓名、容量和成绩均不重复存入 `ENROLLMENT`，避免多份副本造成更新、插入和删除异常。

A 的两张表及其 3NF、依赖保持和事务分析见 `docs/member-a-design.md`。B 四张表的 3NF、成绩约束及统计设计见 `docs/member-b-design.md`。
