-- 成员 A、B 共用数据库。成绩表由成员 B 创建，并引用选课主键。
-- 重建时先删成绩，再删选课和学生，然后删除教学班、课程和教师。
CREATE DATABASE IF NOT EXISTS edu_admin
    DEFAULT CHARACTER SET utf8mb4
    COLLATE utf8mb4_0900_ai_ci;
USE edu_admin;

DROP TABLE IF EXISTS grade;
DROP TABLE IF EXISTS enrollment;
DROP TABLE IF EXISTS student;
DROP TABLE IF EXISTS teaching_section;
DROP TABLE IF EXISTS course;
DROP TABLE IF EXISTS teacher;

CREATE TABLE teacher (
    teacher_no   VARCHAR(20)  NOT NULL COMMENT '教师号',
    teacher_name VARCHAR(50)  NOT NULL COMMENT '姓名',
    title        VARCHAR(20)  NOT NULL COMMENT '职称',
    department   VARCHAR(50)  NOT NULL COMMENT '所属单位',
    PRIMARY KEY (teacher_no),
    CONSTRAINT chk_teacher_name CHECK (CHAR_LENGTH(TRIM(teacher_name)) > 0),
    CONSTRAINT chk_teacher_title CHECK (CHAR_LENGTH(TRIM(title)) > 0),
    CONSTRAINT chk_teacher_department CHECK (CHAR_LENGTH(TRIM(department)) > 0)
) ENGINE = InnoDB DEFAULT CHARSET = utf8mb4 COMMENT = '教师';

CREATE INDEX idx_teacher_name ON teacher (teacher_name);

CREATE TABLE course (
    course_no   VARCHAR(20)  NOT NULL COMMENT '课程号',
    course_name VARCHAR(50)  NOT NULL COMMENT '课程名',
    credit      DECIMAL(3,1) NOT NULL COMMENT '学分',
    class_hours INT          NOT NULL COMMENT '学时',
    PRIMARY KEY (course_no),
    CONSTRAINT chk_course_name CHECK (CHAR_LENGTH(TRIM(course_name)) > 0),
    CONSTRAINT chk_course_credit CHECK (credit > 0 AND credit <= 10),
    CONSTRAINT chk_course_hours CHECK (class_hours > 0 AND class_hours <= 200)
) ENGINE = InnoDB DEFAULT CHARSET = utf8mb4 COMMENT = '课程';

CREATE INDEX idx_course_name ON course (course_name);

CREATE TABLE teaching_section (
    section_no  VARCHAR(20) NOT NULL COMMENT '教学班号',
    course_no   VARCHAR(20) NOT NULL COMMENT '课程号',
    teacher_no  VARCHAR(20) NOT NULL COMMENT '教师号',
    semester    VARCHAR(20) NOT NULL COMMENT '学期',
    capacity    INT         NOT NULL COMMENT '容量',
    class_time  VARCHAR(50) NOT NULL COMMENT '上课时间',
    location    VARCHAR(50) NOT NULL COMMENT '上课地点',
    PRIMARY KEY (section_no),
    CONSTRAINT fk_section_course FOREIGN KEY (course_no) REFERENCES course (course_no),
    CONSTRAINT fk_section_teacher FOREIGN KEY (teacher_no) REFERENCES teacher (teacher_no),
    CONSTRAINT chk_section_semester CHECK (CHAR_LENGTH(TRIM(semester)) > 0),
    CONSTRAINT chk_section_capacity CHECK (capacity > 0 AND capacity <= 500),
    CONSTRAINT chk_section_time CHECK (CHAR_LENGTH(TRIM(class_time)) > 0),
    CONSTRAINT chk_section_location CHECK (CHAR_LENGTH(TRIM(location)) > 0)
) ENGINE = InnoDB DEFAULT CHARSET = utf8mb4 COMMENT = '教学班';

CREATE INDEX idx_section_semester ON teaching_section (semester);

-- 成员 A：学生、选课。选课直接引用 B 已定义的 teaching_section(section_no)。
CREATE TABLE student (
    student_id VARCHAR(20) NOT NULL COMMENT '学号',
    student_name VARCHAR(50) NOT NULL COMMENT '姓名',
    gender VARCHAR(10) NOT NULL DEFAULT '未知' COMMENT '性别',
    major VARCHAR(100) NOT NULL COMMENT '专业',
    class_name VARCHAR(50) NOT NULL COMMENT '行政班',
    PRIMARY KEY (student_id),
    CONSTRAINT chk_student_gender CHECK (gender IN ('男', '女', '未知'))
) ENGINE = InnoDB DEFAULT CHARSET = utf8mb4 COMMENT = '学生';

CREATE TABLE enrollment (
    enrollment_id BIGINT NOT NULL AUTO_INCREMENT COMMENT '选课号',
    student_id VARCHAR(20) NOT NULL COMMENT '学号',
    section_no VARCHAR(20) NOT NULL COMMENT '教学班号',
    status VARCHAR(10) NOT NULL DEFAULT '已选' COMMENT '选课状态',
    enrolled_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '最近选课时间',
    updated_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP
        ON UPDATE CURRENT_TIMESTAMP COMMENT '状态更新时间',
    PRIMARY KEY (enrollment_id),
    UNIQUE KEY uk_enrollment_student_section (student_id, section_no),
    KEY idx_enrollment_section_status (section_no, status),
    CONSTRAINT fk_enrollment_student
        FOREIGN KEY (student_id) REFERENCES student (student_id)
        ON DELETE RESTRICT ON UPDATE RESTRICT,
    CONSTRAINT fk_enrollment_section
        FOREIGN KEY (section_no) REFERENCES teaching_section (section_no)
        ON DELETE RESTRICT ON UPDATE RESTRICT,
    CONSTRAINT chk_enrollment_status CHECK (status IN ('已选', '已退'))
) ENGINE = InnoDB DEFAULT CHARSET = utf8mb4 COMMENT = '选课';

-- 成员 B：一条选课最多一条成绩。未录入不建行；已录入则分数必须在 0–100。
CREATE TABLE grade (
    enrollment_id BIGINT       NOT NULL COMMENT '选课号',
    score         DECIMAL(5,2) NULL COMMENT '分数，未录入时为空',
    is_recorded   BOOLEAN      NOT NULL DEFAULT 0 COMMENT '是否已录入',
    PRIMARY KEY (enrollment_id),
    CONSTRAINT fk_grade_enrollment
        FOREIGN KEY (enrollment_id) REFERENCES enrollment (enrollment_id)
        ON DELETE RESTRICT ON UPDATE RESTRICT,
    CONSTRAINT chk_grade_score CHECK (score IS NULL OR (score >= 0 AND score <= 100)),
    CONSTRAINT chk_grade_recorded CHECK (
        (is_recorded = 0 AND score IS NULL)
        OR (is_recorded = 1 AND score IS NOT NULL)
    )
) ENGINE = InnoDB DEFAULT CHARSET = utf8mb4 COMMENT = '成绩';
