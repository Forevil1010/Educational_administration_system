# 成员 A 功能与事务测试记录

## 1. 测试环境与结论

- 测试日期：2026-11-30。
- 数据库：MySQL 8.4.0，InnoDB，`utf8mb4`，库名 `edu_admin`，端口 `3307`，账号 `root`。
- Java：JDK 17；A 模块用 Maven 编译，B 模块用 `javac` 编译。
- 数据准备：先完整执行 `sql/create_tables.sql` 和 `sql/insert_data.sql`。初始 `student` 10 条、`enrollment` 12 条（其中 2 条已退）、`grade` 10 条。
- 执行方式：A01—A17 通过调用 `StudentDAO`、`EnrollmentDAO`、`EnrollmentService` 的 JDBC 测试程序逐项断言；A02—A14、A16—A17 另用命令行菜单复核了用户可见提示；A15 用两个线程在同一时刻各持一个连接抢最后一个名额。
- 结论：A01—A17 共 17 项全部通过。A15 首次执行失败，发现并修复了容量检查的快照读缺陷，修复后复测通过，详见第 4 节。
- 每轮测试后可重新执行建表和初始化脚本恢复数据；A10、A15 临时修改的容量在用例内已恢复为 60。

## 2. 测试用例与结果记录

| 编号 | 测试场景 | 测试输入/准备 | 预期结果 | 实际结果 | 是否通过 |
|---|---|---|---|---|---|
| A01 | 初始化数据核对 | 分别统计 student、enrollment、grade，并检查选课外键 | student 10 条、enrollment 12 条、grade 10 条，无孤立 section_no | 统计为 10 / 12 / 10，孤立外键 0 条 | 通过 |
| A02 | 正常添加学生 | 添加不存在的 S2099001 | 添加成功，可按学号查询 | 提示“学生添加成功。”，按学号查得“测试学生” | 通过 |
| A03 | 重复学号添加 | 再次添加 S2099001 | 主键约束阻止并给出中文提示 | 提示“操作违反唯一性、外键或检查约束：Duplicate entry 'S2099001' for key 'student.PRIMARY'” | 通过 |
| A04 | 查询不存在的学生 | 查询 NOT_EXIST | 显示未找到，程序继续运行 | 提示“未找到该学生。”，后续菜单仍可操作 | 通过 |
| A05 | 修改学生信息 | 将 S2099001 专业改为计算机科学与技术、行政班改为计科2499 | 仅指定记录更新 | 提示“学生信息修改成功。”，查询结果两字段已更新 | 通过 |
| A06 | 删除无选课学生 | 删除 S2099001 | 删除成功，再次查询为空 | 提示“学生删除成功。”，再次查询提示未找到 | 通过 |
| A07 | 删除有关联学生 | 删除已有选课记录的 S2024001 | 外键阻止删除，学生及选课历史完整 | 提示外键约束 `fk_enrollment_student` 阻止删除，学生仍在、2 条选课记录未变 | 通过 |
| A08 | 正常选课 | S2024007 选择此前未选且有余量的 SEC2025005 | 提交事务并返回选课号，有效人数加 1 | 提示“选课成功，选课号：1013”，SEC2025005 有效人数由 1 变为 2 | 通过 |
| A09 | 重复选课 | A08 成功后再次选择 SEC2025005 | 提示不能重复选课，记录数和人数不变 | 提示“业务操作失败：不能重复选择同一教学班”，记录仍为 1 条 | 通过 |
| A10 | 名额已满选课 | 将 SEC2025001 容量临时改为当前有效人数 2，再让 S2024009 选课 | 提示名额已满，新增记录和人数均不变化 | 提示“业务操作失败：名额已满”，选课总记录数不变，测试后容量恢复 60 | 通过 |
| A11 | 选课异常回滚 | 创建 `BEFORE INSERT` 故障触发器，让此前未选 SEC2025006 的 S2024009 选课 | 报告数据库错误并回滚，不产生选课记录 | 报错 `SQLSTATE 45000`，SEC2025006 记录数前后一致，触发器已删除 | 通过 |
| A12 | 正常退课 | S2024001 退出 SEC2025001 | 状态改为“已退”，选课号保留，有效人数减 1 | 提示“退课成功。”，1001 状态为已退，SEC2025001 有效人数由 2 变为 1 | 通过 |
| A13 | 重复退课 | 对 A12 同一学生和教学班再次退课 | 提示没有可退记录，数据不变化 | 提示“业务操作失败：没有可退的有效选课记录”，1001 仍为已退 | 通过 |
| A14 | 退课后重新选课 | S2024001 重新选择 SEC2025001 | 原记录恢复“已选”，复用选课号 1001 | 提示“选课成功，选课号：1001”，1001 恢复已选且仅 1 条记录 | 通过 |
| A15 | 并发抢最后一个名额 | SEC2025010 已有 1 条已选（1011），容量临时设为 2；两个线程同时用 S2024009、S2024010 选课 | 仅一个事务成功，最终有效人数不超过容量 2 | 首次失败：2 人同时成功，有效人数 3；修复后复测：1 人成功、1 人被拒绝，有效人数 2 | 修复后通过 |
| A16 | 课表查询 | 查询 S2024001 的课表 | 返回课程名、学期、上课时间、地点，只含“已选”记录 | 返回 2 条：数据库系统（周一1-2节，教1-101）、微观经济学（周五3-4节，教6-601），无已退记录 | 通过 |
| A17 | 成绩查询 | 查询 S2024001 的成绩 | 1001 显示 85.00，1011 显示 67.00 | 返回“数据库系统 85.00”“微观经济学 67.00” | 通过 |

## 3. 同时核对的共用功能

- 成员 B 的开课测试 `test.IndependentFunctionTest`：29 项全部通过。
- 成员 B 的成绩测试 `test.GradeFunctionTest`：16 项全部通过。
- `sql/query.sql` 全部 14 条查询可执行；第 11 条学生成绩查询返回 1001=85.00、1011=67.00，第 12—14 条统计结果与 B 的测试记录一致。
- A 的修复未改动 B 的 Java 业务代码，B 的两套测试在修复后仍全部通过。

## 4. A15 失败原因与修复

### 4.1 失败现象

容量为 2、已有 1 条已选记录时，两个并发选课都成功，SEC2025010 最终有效人数为 3，超出容量。

### 4.2 原因

选课事务的第一句是“学生是否存在”的普通查询。InnoDB 默认 REPEATABLE READ 会在事务的第一次普通读时建立读视图。第二个事务在等待教学班行锁期间，读视图已经固定；等它拿到锁后，统计“已选”人数的普通查询仍然读取旧快照，只看到加锁前的 1 人，于是也判定有余量并插入。

也就是说，只加 `SELECT ... FOR UPDATE` 锁住教学班行还不够，容量统计本身必须看到最新已提交数据。

### 4.3 修复

将统计语句改为当前读：

```sql
SELECT COUNT(*) AS active_count
FROM enrollment
WHERE section_no = ? AND status = ? FOR UPDATE;
```

当前读不受事务早期快照影响，等待行锁结束后能读到前一个事务已提交的选课记录。修改位于 `EnrollmentDAO.countActiveByTeachingClass`，并在方法上注释了原因。

### 4.4 复测

重新建库并执行 A15：1 人成功、1 人被拒绝，有效人数 2，未超过容量。A01—A14、A16—A17 与 B 的 29+16 项测试在修复后全部复测通过。

## 5. A10 容量准备与恢复

```sql
USE edu_admin;

-- 先记录当前容量，测试后恢复。
SELECT section_no, capacity
FROM teaching_section
WHERE section_no = 'SEC2025001';

UPDATE teaching_section
SET capacity = (
    SELECT active_count
    FROM (
        SELECT COUNT(*) AS active_count
        FROM enrollment
        WHERE section_no = 'SEC2025001' AND status = '已选'
    ) AS counted
)
WHERE section_no = 'SEC2025001';

-- 测试结束后恢复初始容量。
UPDATE teaching_section SET capacity = 60 WHERE section_no = 'SEC2025001';
```

## 6. A11 故障注入与清理

```sql
USE edu_admin;

DELIMITER //
CREATE TRIGGER test_enrollment_insert_failure
BEFORE INSERT ON enrollment
FOR EACH ROW
BEGIN
    SIGNAL SQLSTATE '45000' SET MESSAGE_TEXT = '测试：模拟选课写入失败';
END//
DELIMITER ;
```

运行一次正常选课并核对失败后，立即清理：

```sql
DROP TRIGGER IF EXISTS test_enrollment_insert_failure;
```

回滚核对：

```sql
SELECT section_no, status, COUNT(*) AS record_count
FROM enrollment
WHERE section_no = 'SEC2025006'
GROUP BY section_no, status;
```

## 7. A15 并发结果核对与恢复

```sql
USE edu_admin;

-- SEC2025010 初始有 1 条已选（1011），容量设为 2，即只剩 1 个名额。
UPDATE teaching_section SET capacity = 2 WHERE section_no = 'SEC2025010';

-- 两个客户端（或两个线程）同时用 S2024009、S2024010 选课后执行：
SELECT ts.section_no, ts.capacity,
       COUNT(CASE WHEN e.status = '已选' THEN 1 END) AS active_count
FROM teaching_section AS ts
LEFT JOIN enrollment AS e ON ts.section_no = e.section_no
WHERE ts.section_no = 'SEC2025010'
GROUP BY ts.section_no, ts.capacity;

-- 必须满足 active_count <= capacity；测试后清理新增记录并恢复容量。
DELETE FROM enrollment
WHERE section_no = 'SEC2025010' AND student_id IN ('S2024009', 'S2024010');

UPDATE teaching_section SET capacity = 60 WHERE section_no = 'SEC2025010';
```

## 8. 截图建议

提交时补充以下截图即可覆盖 A 的证据：

1. A01 三张表的记录数统计。
2. A03 重复学号提示、A07 外键阻止删除提示。
3. A08 选课成功、A09 重复选课提示、A15 并发后“容量 2 / 已选 2”的统计结果。
4. A12 退课后状态与人数、A11 故障注入报错及回滚后的记录数。
5. A16 课表输出、A17 成绩输出。
