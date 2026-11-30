package service;

import dao.GradeDAO;
import entity.GradeEntry;
import entity.SectionGradeSummary;
import util.DBUtil;

import java.math.BigDecimal;
import java.sql.Connection;
import java.sql.SQLException;
import java.util.List;

public class GradeService {
    private final GradeDAO gradeDAO = new GradeDAO();

    public int record(long enrollmentId, BigDecimal score) throws BusinessException {
        BigDecimal validScore = checkScore(score);
        Connection connection = null;
        try {
            connection = DBUtil.getConnection();
            connection.setAutoCommit(false);
            String status = gradeDAO.lockEnrollmentStatus(connection, enrollmentId);
            if (status == null) {
                throw new BusinessException("选课记录不存在，不能登分：" + enrollmentId);
            }
            if (!"已选".equals(status)) {
                throw new BusinessException("该选课不是已选状态，不能登分：" + enrollmentId);
            }
            if (gradeDAO.gradeExists(connection, enrollmentId)) {
                throw new BusinessException("成绩已录入，请使用修改：" + enrollmentId);
            }
            int rows = gradeDAO.insert(connection, enrollmentId, validScore);
            connection.commit();
            return rows;
        } catch (BusinessException ex) {
            rollback(connection);
            throw ex;
        } catch (SQLException ex) {
            rollback(connection);
            throw new BusinessException("录入成绩失败，已回滚：" + ex.getMessage());
        } finally {
            close(connection);
        }
    }

    public int update(long enrollmentId, BigDecimal score) throws BusinessException {
        BigDecimal validScore = checkScore(score);
        Connection connection = null;
        try {
            connection = DBUtil.getConnection();
            connection.setAutoCommit(false);
            if (!gradeDAO.gradeExists(connection, enrollmentId)) {
                throw new BusinessException("没有成绩记录，不能修改：" + enrollmentId);
            }
            int rows = gradeDAO.updateScore(connection, enrollmentId, validScore);
            if (rows == 0) {
                throw new BusinessException("没有成绩记录，不能修改：" + enrollmentId);
            }
            connection.commit();
            return rows;
        } catch (BusinessException ex) {
            rollback(connection);
            throw ex;
        } catch (SQLException ex) {
            rollback(connection);
            throw new BusinessException("修改成绩失败，已回滚：" + ex.getMessage());
        } finally {
            close(connection);
        }
    }

    public List<GradeEntry> findBySection(String sectionNo) throws BusinessException {
        String no = TeacherService.requireText(sectionNo, "教学班号");
        try {
            if (!gradeDAO.sectionExists(no)) {
                throw new BusinessException("教学班不存在：" + no);
            }
            return gradeDAO.findBySection(no);
        } catch (SQLException ex) {
            throw new BusinessException("查询成绩失败：" + ex.getMessage());
        }
    }

    public SectionGradeSummary summarize(String sectionNo) throws BusinessException {
        String no = TeacherService.requireText(sectionNo, "教学班号");
        try {
            if (!gradeDAO.sectionExists(no)) {
                throw new BusinessException("教学班不存在：" + no);
            }
            return gradeDAO.summarize(no);
        } catch (SQLException ex) {
            throw new BusinessException("统计成绩失败：" + ex.getMessage());
        }
    }

    /**
     * 在同一事务中先写入合法分数，再写入越界分数。检查约束使第二条语句失败，随后回滚，原分数保持不变。
     */
    public void rollbackOutOfRangeChange(long enrollmentId) throws BusinessException {
        Connection connection = null;
        try {
            connection = DBUtil.getConnection();
            connection.setAutoCommit(false);
            if (!gradeDAO.gradeExists(connection, enrollmentId)) {
                throw new BusinessException("没有成绩记录，不能演示回滚：" + enrollmentId);
            }
            gradeDAO.updateScore(connection, enrollmentId, new BigDecimal("90.00"));
            gradeDAO.updateScore(connection, enrollmentId, new BigDecimal("101.00"));
            connection.commit();
        } catch (BusinessException ex) {
            rollback(connection);
            throw ex;
        } catch (SQLException ex) {
            rollback(connection);
            throw new BusinessException("分数越界，事务已回滚：" + enrollmentId);
        } finally {
            close(connection);
        }
    }

    static BigDecimal checkScore(BigDecimal score) throws BusinessException {
        if (score == null || score.compareTo(BigDecimal.ZERO) < 0 || score.compareTo(new BigDecimal("100")) > 0) {
            throw new BusinessException("分数必须在 0 到 100 之间");
        }
        return score;
    }

    private void rollback(Connection connection) {
        if (connection == null) {
            return;
        }
        try {
            connection.rollback();
        } catch (SQLException ignored) {
        }
    }

    private void close(Connection connection) {
        if (connection == null) {
            return;
        }
        try {
            connection.setAutoCommit(true);
            connection.close();
        } catch (SQLException ignored) {
        }
    }
}
