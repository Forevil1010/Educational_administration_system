# 高校教学管理系统

本项目是成员 A（学生与选课）和成员 B（开课与成绩）的数据库课程作业合稿。当前已统一数据库名、教学班主键和 JDBC 接口；成员 A 的代码、SQL、设计及测试文档已按成员 B 现有表结构完成对齐。

## 1. 成员分工与当前进度

| 成员 | GitHub 账号 | 负责表 | 当前内容 |
|---|---|---|---|
| A | Azilea-zy | `student`、`enrollment` | 学生维护、选课与退课事务、课表查询、成绩查询接口、A 的设计与测试文档 |
| B | Forevil1010 | `teacher`、`course`、`teaching_section`、`grade` | 教师、课程、教学班维护，登分与修改事务，成绩查询和统计 |

A 不修改 B 的表结构和业务分工，B 不修改 A 的学生、选课表结构。根目录的 `sql/create_tables.sql` 是为了一次性初始化而合在一起的脚本，其中保留了 B 当前的教师、课程、教学班定义，并不表示表的所有权发生变化。

## 2. 统一技术环境

- JDK 17；A 的 Maven 编译目标为 Java 17，B 的命令行代码也可用 JDK 17 编译。
- Maven 3.9.x（仅 A 模块构建需要）。
- MySQL 8.4，InnoDB，`utf8mb4`。
- MySQL Connector/J 8.4.0。
- 程序形式：Java 命令行，无 Spring、无 Web 前端。
- 默认数据库：`edu_admin`；默认端口：`3307`。

A 的配置位于 `src/main/resources/db.properties`，B 的配置位于 `config/db.properties`。当前两边均为本地开发配置：用户 `root`、密码 `root`。A 还支持通过 `DB_URL`、`DB_USER`、`DB_PASSWORD` 环境变量覆盖配置。实际使用时应按本机情况修改，不要把真实环境凭据提交到公共仓库。

## 3. 目录说明

```text
src/main/java/edu/course/selection/   A：学生、选课 JDBC 与命令行入口
src/main/resources/db.properties     A：数据库配置
src/util/                            B：数据库工具
src/entity/                          B：教师、课程、教学班、成绩实体
src/dao/                             B：B 模块 DAO
src/service/                         B：B 模块业务逻辑
src/Main.java                        B：命令行入口
sql/create_tables.sql                合稿建库、建表脚本，含 grade
sql/insert_data.sql                  合稿初始化数据，含 10 条成绩
sql/query.sql                        双方查询、嵌套查询和成绩统计
config/db.properties                 B：数据库配置
docs/member-a-design.md              A：需求、概念、逻辑、3NF 与事务设计
docs/member-a-test-cases.md          A：功能、异常、回滚与并发测试记录
docs/member-b-design.md              B：需求、概念、逻辑、3NF 与成绩约束
docs/member-b-test-cases.md          B：登分、越界、回滚与统计测试记录
docs/member-b-ai.md                  B：成绩 SQL 的 Prompt、模型错误与修正
docs/ai-record.md                    A：Prompt、模型错误、修正与效果评价
docs/full-er.md                      双方完整 E-R 图与关系模式
docs/final-report.md                 合稿总结报告与测试汇总
pom.xml                              A：Maven 配置
```

## 4. 数据库初始化

> `create_tables.sql` 会删除并重建相关表，只能用于可清空的课程设计数据库。执行前应备份需要保留的数据。

1. 启动 MySQL 8.4，并确认连接端口与双方 `db.properties` 一致。
2. 在 MySQL 客户端中依次完整执行 `sql/create_tables.sql`、`sql/insert_data.sql`。脚本已包含 `CREATE DATABASE IF NOT EXISTS edu_admin` 和 `USE edu_admin`，不要只截取一段执行。
3. 初始化后，`teacher` 有 12 条、`course` 有 12 条、`teaching_section` 有 10 条、`student` 有 10 条、`enrollment` 有 12 条、`grade` 有 10 条数据。
4. 成绩只引用状态为「已选」的选课。`1007` 和 `1010` 是已退记录，没有成绩。`1011`、`1012` 是为了凑满 10 条可登分选课而追加的已选记录。

共同固定的主键与引用关系如下：

- `student.student_id VARCHAR(20)`：学号主键。
- `teaching_section.section_no VARCHAR(20)`：教学班号主键。
- `enrollment.enrollment_id BIGINT`：选课号主键，自增。
- `enrollment(student_id, section_no)` 唯一；选课引用学生和教学班。
- `grade.enrollment_id BIGINT`：既是成绩主键，也是引用选课号的外键。`score DECIMAL(5,2)` 位于 0–100；`is_recorded = 1` 时分数不能为空。

## 5. 编译与运行

### 5.1 成员 A：学生与选课

在项目根目录执行：

```powershell
mvn compile
mvn exec:java
```

也可以在 IntelliJ IDEA 中打开 `pom.xml`，等待依赖加载后运行 `edu.course.selection.Main`。

已实现：

- 学生新增、按学号查询、查询全部、修改和删除。
- 选课事务：检查学生与教学班、防重复、容量检查、退课后重新选课、失败回滚。
- 退课事务：检查有效记录、保留退课历史、失败回滚。
- 课表查询：返回课程名、学期、上课时间和地点。
- 成绩查询：按 B 最终提供的 `grade` 表显示分数或“未录入”。

选课和退课在同一事务内先锁定教学班行，再用当前读统计“已选”人数，避免等待行锁期间沿用过旧快照。`(student_id, section_no)` 唯一约束是并发情况下的最终防重复防线，不能只用 Java 预查询替代。

### 5.2 成员 B：开课与成绩

将 `mysql-connector-j-8.4.0.jar` 放到 `lib` 目录，在项目根目录执行：

```powershell
javac -encoding UTF-8 -cp lib/mysql-connector-j-8.4.0.jar -d out src/util/*.java src/entity/*.java src/dao/*.java src/service/*.java src/Main.java src/test/*.java
java "-Dfile.encoding=UTF-8" -cp "out;lib/mysql-connector-j-8.4.0.jar" Main
```

功能测试入口：

```powershell
java "-Dfile.encoding=UTF-8" -cp "out;lib/mysql-connector-j-8.4.0.jar" test.IndependentFunctionTest
```

当前已提供教师、课程、教学班的增加、查询、修改和删除，以及开设、调整教学班。新容量不能小于已选人数，已有选课的教学班不能删除。成绩管理可以录入、修改、按教学班查询和统计；未选课、重复登分和越界分数会被拒绝，失败事务会回滚。

Windows PowerShell 的 classpath 分隔符使用分号，`-Dfile.encoding=UTF-8` 需要按上述形式加引号。

## 6. 成绩表

```text
grade(
  enrollment_id BIGINT PRIMARY KEY,
  score DECIMAL(5,2) NULL,
  is_recorded BOOLEAN NOT NULL,
  FOREIGN KEY (enrollment_id) REFERENCES enrollment(enrollment_id)
)
```

`score` 为空或位于 0–100。`is_recorded = 0` 时分数必须为空，`is_recorded = 1` 时分数必须有值。登分只接受状态为「已选」的选课，修改只更新已有成绩行。A 通过 `enrollment_id` 连接成绩，并通过 `section_no`、`course_no` 获取课程名。

## 7. 查询与测试

`sql/query.sql` 包含学生选课查询、课表查询、嵌套查询、教学班统计和成绩统计。第 12–14 条是成绩分组、不及格学生嵌套查询，以及学生、选课、教学班、课程、成绩的连接查询。预期结果写在 SQL 注释和 `docs/member-b-design.md` 中。

截至 2026-11-30：

- 双方源码均已编译通过：A 用 `mvn compile`，B 用独立 `javac`。
- 已在 MySQL 8.4.0、`edu_admin`、端口 3307 上完成数据库测试。
- B 的模块：开课测试 29 项、成绩测试 16 项全部通过，记录见 `docs/member-b-test-cases.md`。
- A 的模块：A01—A17 共 17 项全部通过，记录见 `docs/member-a-test-cases.md`。其中 A15 并发用例首次执行暴露了容量检查的快照读缺陷，已改为当前读并复测通过。
- `sql/query.sql` 全部 14 条查询已执行，结果与双方测试记录一致。
- 修复 A 的容量统计后已重新执行 B 的 29+16 项测试，仍全部通过。
- 运行截图已整理到仓库根目录的 `运行截图.docx`，覆盖初始化数据、学生增删改查、选课与退课、故障回滚、并发抢名额、课表和成绩查询。
