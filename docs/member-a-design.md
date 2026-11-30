# 成员 A 设计说明：学生与选课

## 1. 业务需求与边界

### 1.1 业务范围

成员 A 负责学生基本资料维护、选课与退课、课表查询和学生成绩查询。教师、课程、教学班维护以及成绩录入、修改和统计由成员 B 负责。A 只创建和维护 `student`、`enrollment`，对 B 的教学班、课程数据只读，对成绩模块仅保留查询接口。

### 1.2 用户角色与操作

学生角色可以查询本人课表、已选课程和成绩，选择有余量的教学班以及退出本人已选教学班。系统管理人员可通过命令行程序新增、查询、修改和删除学生资料。成绩尚未录入时，查询结果应显示“未录入”，不能显示为 0 分。

### 1.3 核心流程

选课时先确认学生和教学班存在，再检查是否重复及教学班剩余容量。检查通过后新增选课记录；若该学生此前已退课，则将原记录恢复为“已选”，复用原选课号。任一步骤失败均回滚。

退课时锁定相关教学班和选课记录，只允许把“已选”改为“已退”。重复退课或选课记录不存在时不修改数据。保留退课记录可以支持历史追踪，也使 `(student_id, section_no)` 唯一约束在重新选课时仍然成立。

### 1.4 明确需求、隐含需求与待确认需求

- 明确需求：学号、选课号分别为主键；选课引用学生和 B 的教学班；禁止重复选课；有效选课人数不得超过容量；选课、退课失败时回滚。
- 隐含需求：有选课历史的学生不能直接删除；退课保留记录而不是物理删除；并发选课不能超额；同一学生退课后再次选课不能违反唯一约束。
- 本版业务约定：允许退课后重新选课；`class_name` 只作为学生描述属性，不用它反推专业；性别取“男”“女”“未知”。
- 待确认需求：是否需要按上课周次和具体时间片阻止时间冲突。本版 `class_time` 是文本，暂不实现时间片重叠判断，不能声称已有时间冲突约束。

## 2. 概念结构设计

学生与教学班在业务上是多对多联系：一名学生可选择多个教学班，一个教学班可有多名学生。选课是该联系的关联实体，保存选课号、状态和时间等联系属性。

```mermaid
erDiagram
    STUDENT ||--o{ ENROLLMENT : "提交"
    TEACHING_SECTION ||--o{ ENROLLMENT : "被选择"

    STUDENT {
        VARCHAR student_id PK
        VARCHAR student_name
        VARCHAR gender
        VARCHAR major
        VARCHAR class_name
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

    ENROLLMENT {
        BIGINT enrollment_id PK
        VARCHAR student_id FK
        VARCHAR section_no FK
        VARCHAR status
        TIMESTAMP enrolled_at
        TIMESTAMP updated_at
    }
```

候选键如下：

- `STUDENT` 的候选键为 `student_id`。
- `ENROLLMENT` 的候选键为 `enrollment_id`。
- 由于禁止重复选课且两列均非空，`(student_id, section_no)` 也是 `ENROLLMENT` 的候选键。

`TEACHING_SECTION` 属于成员 B，此处只画出 A 理解选课联系所需的完整属性，不表示 A 可以修改其结构。

## 3. 逻辑结构设计

### 3.1 STUDENT

关系模式：

`STUDENT(student_id PK, student_name, gender, major, class_name)`

| 属性 | 类型 | 约束与含义 |
|---|---|---|
| student_id | VARCHAR(20) | 主键，学号 |
| student_name | VARCHAR(50) | 非空，姓名 |
| gender | VARCHAR(10) | 非空，默认“未知”，只能为男、女、未知 |
| major | VARCHAR(100) | 非空，专业 |
| class_name | VARCHAR(50) | 非空，行政班 |

### 3.2 ENROLLMENT

关系模式：

`ENROLLMENT(enrollment_id PK, student_id FK, section_no FK, status, enrolled_at, updated_at)`

| 属性 | 类型 | 约束与含义 |
|---|---|---|
| enrollment_id | BIGINT | 自增主键，选课号 |
| student_id | VARCHAR(20) | 非空外键，引用 `STUDENT(student_id)` |
| section_no | VARCHAR(20) | 非空外键，引用 B 的 `TEACHING_SECTION(section_no)` |
| status | VARCHAR(10) | 非空，默认“已选”，只能为“已选”或“已退” |
| enrolled_at | TIMESTAMP | 非空，默认当前时间，最近选课时间 |
| updated_at | TIMESTAMP | 非空，记录更新时自动刷新 |

替代键为 `(student_id, section_no)`。两个外键均使用 `ON DELETE RESTRICT ON UPDATE RESTRICT`，避免删除或改号后形成孤立选课记录。

## 4. 函数依赖与 3NF 分析

### 4.1 STUDENT

主要函数依赖：

`student_id → student_name, gender, major, class_name`

- 1NF：姓名、性别、专业、行政班均为原子值，不保存多值列表。
- 2NF：候选键只有一个属性，不存在非主属性对复合候选键的部分依赖。
- 3NF：决定因素 `student_id` 是候选键。按本模块明确的数据语义，`class_name` 不决定 `major`，专业和行政班均直接描述学生，不存在需要拆表的非主属性传递依赖。
- 结论：满足 3NF，无需分解。新增学生必须填写必要资料属于实体完整性要求，不是插入异常。

若后续业务规定“行政班唯一确定专业”，则会增加 `class_name → major`，届时应把行政班单独建表；当前不作未经验证的假设。

### 4.2 ENROLLMENT

主要函数依赖：

- `enrollment_id → student_id, section_no, status, enrolled_at, updated_at`
- `(student_id, section_no) → enrollment_id, status, enrolled_at, updated_at`

第二组依赖成立是因为业务禁止同一学生对同一教学班产生多条记录，并由唯一约束落实。

- 1NF：每条记录只描述一次选课，状态和时间均为单值。
- 2NF：两个候选键都能决定全部非主属性，不存在只依赖复合候选键一部分的非主属性。
- 3NF：所有非平凡依赖的决定因素都是候选键。课程名、容量、学期等属于 B 的课程或教学班，不冗余存入选课表，因此不存在这些属性造成的传递依赖。
- 结论：满足 3NF，无需分解。

### 4.3 更新异常与分解检查

若把课程名、容量或教师姓名重复存入 `enrollment`，同一教学班的信息会出现多份副本：修改容量时需要更新多行，会产生更新异常；只选过课但尚未产生有效记录时难以独立维护教学班，会产生插入异常；删除最后一条选课时可能连带丢失教学班资料，会产生删除异常。当前按实体分开保存，消除了这些由冗余引起的异常。

两张 A 表均直接满足 3NF，没有执行关系分解，所以不会引入有损连接，也不会丢失函数依赖。`enrollment` 的外键和唯一约束完整保留学生—教学班多对多联系的语义；通过外键等值连接可还原每次选课对应的学生和教学班，不会产生无来源的选课事实。

## 5. 完整性、事务与异常处理

1. 学号、选课号、教学班号由主键保证唯一且非空。
2. 外键保证选课必须引用已存在的学生和教学班。
3. 唯一键 `uk_enrollment_student_section(student_id, section_no)` 从数据库层阻止重复记录。
4. `CHECK` 限制性别和选课状态的取值。
5. 选课事务使用 `SELECT capacity ... FOR UPDATE` 锁定教学班行，再用 `SELECT COUNT(*) ... FOR UPDATE` 以当前读统计 `status = '已选'` 的人数。只锁定教学班行而用普通查询统计，会在等待行锁期间沿用过旧快照，导致并发超额；当前读保证看到前一个事务已提交的选课。对同一教学班的并发选课按相同锁顺序串行完成容量检查与写入。
6. 重新选课恢复原“已退”记录，避免插入第二条相同 `(student_id, section_no)` 记录。
7. 选退课均关闭自动提交，成功时 `commit`，SQL 异常或业务异常时 `rollback`；回滚异常作为 suppressed exception 保留，避免覆盖原始错误。
8. 重复选课、名额已满、无有效选课可退等情况给出中文业务提示；数据库约束作为最终防线，而不是只依赖预先查询。

容量属于跨行、跨表业务规则，不能由 `enrollment` 的单表 `CHECK` 代替事务检查。时间冲突因排课数据粒度不足暂未实现。

## 6. 物理设计与索引依据

- `uk_enrollment_student_section(student_id, section_no)`：承担防重复约束，并支持按学生查询选课、按学生和教学班定位记录。
- `idx_enrollment_section_status(section_no, status)`：选课时按教学班统计“已选”人数，减少扫描其他教学班及其他状态的记录。
- `student` 以主键支持按学号精确查询，不为低选择性或当前无查询需求的列盲目增加索引。
- 两表使用 InnoDB，保证外键、行锁、事务提交和回滚可用；字符集使用 `utf8mb4`，支持中文姓名和状态。

## 7. 与成员 B 的只读接口

| 表 | A 使用的字段 | 用途 |
|---|---|---|
| teaching_section | section_no VARCHAR(20)、course_no、semester、capacity、class_time、location | 选课外键、容量检查和课表查询 |
| course | course_no、course_name | 课表和成绩查询显示课程名 |
| grade | enrollment_id BIGINT、score DECIMAL(5,2)、is_recorded BOOLEAN | 学生成绩查询 |

A 当前不读取或修改教师数据。B 的 `grade.enrollment_id` 必须引用 A 的 `enrollment.enrollment_id`。如果 B 调整上述字段名、类型或约束，双方必须同步修改连接查询、测试数据和文档，不能单方面变更。

双方合稿的六实体完整 E-R 图见 `docs/full-er.md`；实际功能、回滚和并发验证步骤见 `docs/member-a-test-cases.md`。
