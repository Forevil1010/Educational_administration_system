package test;

import entity.GradeEntry;
import entity.SectionGradeSummary;
import service.BusinessException;
import service.GradeService;
import service.TeachingSectionService;

import java.math.BigDecimal;
import java.util.List;

public class GradeFunctionTest {
    private static int passed;
    private static int failed;
    private static final GradeService GRADE_SERVICE = new GradeService();
    private static final TeachingSectionService SECTION_SERVICE = new TeachingSectionService();

    public static void main(String[] args) {
        try {
            checkSummary();
            checkRejectedRecording();
            checkUpdateAndRollback();
            checkSectionRules();
        } catch (RuntimeException ex) {
            check("测试中断：" + ex.getMessage(), false);
        }
        System.out.println();
        System.out.println("通过 " + passed + "，失败 " + failed);
        if (failed > 0) {
            System.exit(1);
        }
    }

    private static void checkSummary() {
        try {
            SectionGradeSummary summary = GRADE_SERVICE.summarize("SEC2025001");
            check("SEC2025001 已选 2 人且都已录入",
                    summary.getEnrolledCount() == 2 && summary.getRecordedCount() == 2);
            check("SEC2025001 平均分为 71.5",
                    summary.getAverageScore() != null
                            && summary.getAverageScore().compareTo(new BigDecimal("71.5")) == 0);
            check("SEC2025001 不及格 1 人且为李华",
                    summary.getFailCount() == 1
                            && summary.getFailures().size() == 1
                            && "李华".equals(summary.getFailures().get(0).getStudentName()));
            List<GradeEntry> entries = GRADE_SERVICE.findBySection("SEC2025001");
            check("按教学班查询返回陈明 85 分和李华 58 分",
                    entries.size() == 2
                            && "陈明".equals(entries.get(0).getStudentName())
                            && entries.get(0).getScore().compareTo(new BigDecimal("85.00")) == 0
                            && entries.get(1).getScore().compareTo(new BigDecimal("58.00")) == 0);
            SectionGradeSummary second = GRADE_SERVICE.summarize("SEC2025003");
            check("SEC2025003 平均分为 67.75 且不及格 1 人",
                    second.getEnrolledCount() == 2
                            && second.getAverageScore().compareTo(new BigDecimal("67.75")) == 0
                            && second.getFailCount() == 1);
        } catch (BusinessException ex) {
            check("成绩统计：" + ex.getMessage(), false);
        }
    }

    private static void checkRejectedRecording() {
        expectFail(new Action() {
            public void run() throws BusinessException {
                GRADE_SERVICE.record(1007L, new BigDecimal("80"));
            }
        }, "已退课记录不能登分");
        expectFail(new Action() {
            public void run() throws BusinessException {
                GRADE_SERVICE.record(9999L, new BigDecimal("80"));
            }
        }, "不存在的选课不能登分");
        expectFail(new Action() {
            public void run() throws BusinessException {
                GRADE_SERVICE.record(1001L, new BigDecimal("90"));
            }
        }, "重复登分被拒绝");
        expectFail(new Action() {
            public void run() throws BusinessException {
                GRADE_SERVICE.record(1003L, new BigDecimal("101"));
            }
        }, "超过 100 分被拒绝");
        expectFail(new Action() {
            public void run() throws BusinessException {
                GRADE_SERVICE.update(1001L, new BigDecimal("-1"));
            }
        }, "低于 0 分的修改被拒绝");
        expectFail(new Action() {
            public void run() throws BusinessException {
                GRADE_SERVICE.update(9999L, new BigDecimal("60"));
            }
        }, "修改不存在的成绩被拒绝");
    }

    private static void checkUpdateAndRollback() {
        try {
            int rows = GRADE_SERVICE.update(1001L, new BigDecimal("86"));
            List<GradeEntry> entries = GRADE_SERVICE.findBySection("SEC2025001");
            check("修改已录入成绩", rows == 1
                    && entries.get(0).getScore().compareTo(new BigDecimal("86.00")) == 0);
            GRADE_SERVICE.update(1001L, new BigDecimal("85.00"));
            try {
                GRADE_SERVICE.rollbackOutOfRangeChange(1001L);
                check("越界写入触发回滚", false);
            } catch (BusinessException ex) {
                check("越界写入触发回滚（" + ex.getMessage() + "）",
                        ex.getMessage().contains("已回滚"));
            }
            entries = GRADE_SERVICE.findBySection("SEC2025001");
            check("回滚后 SEC2025001 第一名成绩仍为 85",
                    entries.get(0).getScore().compareTo(new BigDecimal("85.00")) == 0);
        } catch (BusinessException ex) {
            check("修改或回滚：" + ex.getMessage(), false);
            try {
                GRADE_SERVICE.update(1001L, new BigDecimal("85.00"));
            } catch (BusinessException ignored) {
            }
        }
    }

    private static void checkSectionRules() {
        expectFail(new Action() {
            public void run() throws BusinessException {
                SECTION_SERVICE.adjust("SEC2025001", "T2023001", 1, "周一1-2节", "教1-101");
            }
        }, "容量小于已选人数时拒绝调整");
        expectFail(new Action() {
            public void run() throws BusinessException {
                SECTION_SERVICE.delete("SEC2025001");
            }
        }, "已有选课的教学班不能删除");
    }

    private static void expectFail(Action action, String name) {
        try {
            action.run();
            check(name, false);
        } catch (BusinessException ex) {
            check(name + "（" + ex.getMessage() + "）", true);
        }
    }

    private static void check(String name, boolean success) {
        if (success) {
            passed++;
            System.out.println("[通过] " + name);
        } else {
            failed++;
            System.out.println("[失败] " + name);
        }
    }

    private interface Action {
        void run() throws BusinessException;
    }
}
