# 成员 A 功能与事务测试记录

## 1. 测试前提与当前验证状态

- 数据库使用 `edu_admin`，先执行 `create_tables.sql` 和 `insert_data.sql`。
- 成绩查询用例依赖成员 B 已创建的 `grade(enrollment_id, score, is_recorded)`。B 的初始化数据已插入 10 条已选成绩。
- 每次容量测试前记录教学班的 `capacity` 和当前“已选”人数；测试后恢复容量并清理新增测试数据。
- 触发器和并发测试只能在隔离测试数据库执行，不能用于生产数据。
- 2026-11-28：A 模块已执行 `mvn compile`，9 个源文件编译通过；B 的独立 `javac` 编译也通过。
- 2026-11-28：A、B 命令行入口均已完成启动—显示菜单—退出检查，未出现运行期异常。
- 2026-11-28：当时 3306、3307 端口未监听，下表各项不能标记为通过。
- 2026-11-30：MySQL 8.4 已可在 3307 端口使用，B 的成绩和开课测试已通过。下表仍是 A 的待实测记录。初始化后选课为 12 条、成绩为 10 条，A01 不能再按「选课 10 条」判定。

## 2. 测试用例与结果记录

| 编号 | 测试场景 | 测试输入/准备 | 预期结果 | 实际结果 | 是否通过 | 问题修复记录 |
|---|---|---|---|---|---|---|
| A01 | 初始化数据核对 | 分别统计 student、enrollment | 两表各 10 条，section_no 外键均有效 | 未执行：MySQL 未启动 | 待实测 | 无 |
| A02 | 正常添加学生 | 添加不存在的 S2099001，其他字段合法 | 添加成功，可按学号查询 | 未执行：MySQL 未启动 | 待实测 | 无 |
| A03 | 重复学号添加 | 再次添加 S2099001 | 主键约束阻止，程序给出中文错误提示 | 未执行：MySQL 未启动 | 待实测 | 无 |
| A04 | 查询不存在的学生 | 查询 NOT_EXIST | 显示“未找到该学生”，程序继续运行 | 未执行：MySQL 未启动 | 待实测 | 无 |
| A05 | 修改学生信息 | 修改 S2099001 的专业和行政班 | 仅指定记录更新 | 未执行：MySQL 未启动 | 待实测 | 无 |
| A06 | 删除无选课学生 | 删除 S2099001 | 删除成功，再次查询为空 | 未执行：MySQL 未启动 | 待实测 | 无 |
| A07 | 删除有关联学生 | 删除已有选课记录的 S2024001 | 外键阻止删除，学生及选课历史完整 | 未执行：MySQL 未启动 | 待实测 | 无 |
| A08 | 正常选课 | S2024007 选择此前未选且有余量的 SEC2025005 | 提交事务并返回选课号，有效人数加 1 | 未执行：MySQL 未启动 | 待实测 | 无 |
| A09 | 重复选课 | A08 成功后再次选择 SEC2025005 | 提示不能重复选课，记录数和人数不变 | 未执行：MySQL 未启动 | 待实测 | 无 |
| A10 | 名额已满选课 | 将 SEC2025001 的容量临时调为当前有效人数，再让未选学生选课 | 提示名额已满，新增记录和人数均不变化 | 未执行：MySQL 未启动 | 待实测 | 无 |
| A11 | 选课异常回滚 | 创建下方故障触发器后，让此前未选 SEC2025006 的 S2024009 选择该班 | 报告数据库错误并 rollback，不产生选课记录 | 未执行：MySQL 未启动 | 待实测 | 无 |
| A12 | 正常退课 | S2024001 退出 SEC2025001 | 状态改为“已退”，选课号保留，有效人数减 1 | 未执行：MySQL 未启动 | 待实测 | 无 |
| A13 | 重复退课 | 对 A12 同一学生和教学班再次退课 | 提示没有可退记录，数据不变化 | 未执行：MySQL 未启动 | 待实测 | 无 |
| A14 | 退课后重新选课 | S2024001 重新选择 SEC2025001 | 原记录恢复“已选”，复用选课号 1001 | 未执行：MySQL 未启动 | 待实测 | 无 |
| A15 | 并发抢最后一个名额 | SEC2025010 容量临时设为 1，两个客户端分别用 S2024009、S2024010 同时选课 | 仅一个事务成功，最终有效人数不超过 1 | 未执行：MySQL 未启动 | 待实测 | 无 |
| A16 | 课表查询 | 查询 S2024001 的课表 | 返回课程名、学期、上课时间、地点，只含“已选”记录 | 未执行：MySQL 未启动 | 待实测 | 无 |
| A17 | 成绩查询 | 查询 S2024001 | 1001 显示 85.00，1011 显示 67.00 | 待 A 在本机菜单实测 | 待实测 | grade 与数据已由 B 提供 |

> 测试执行后必须把“未执行”替换为真实输出、查询结果或截图编号；失败时记录原因、修复内容和复测结果。

## 3. A10 容量准备与恢复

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

## 4. A11 故障注入与清理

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

## 5. A15 并发结果核对与恢复

```sql
USE edu_admin;

UPDATE teaching_section SET capacity = 1 WHERE section_no = 'SEC2025010';

-- 两个客户端同时选课后执行：
SELECT ts.section_no, ts.capacity,
       COUNT(CASE WHEN e.status = '已选' THEN 1 END) AS active_count
FROM teaching_section AS ts
LEFT JOIN enrollment AS e ON ts.section_no = e.section_no
WHERE ts.section_no = 'SEC2025010'
GROUP BY ts.section_no, ts.capacity;

-- 必须满足 active_count <= capacity；测试后恢复。
UPDATE teaching_section SET capacity = 60 WHERE section_no = 'SEC2025010';
```

## 6. 测试证据清单

最终报告应附初始化记录数、A08—A15 的数据库输出、并发两个客户端输出、课表与成绩查询结果，以及失败修复前后的对比。代码截图不能替代实际运行证据。
