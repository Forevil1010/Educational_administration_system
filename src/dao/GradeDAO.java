package dao;

import entity.GradeEntry;
import entity.SectionGradeSummary;
import util.DBUtil;

import java.math.BigDecimal;
import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.util.ArrayList;
import java.util.List;

public class GradeDAO {
    public String lockEnrollmentStatus(Connection connection, long enrollmentId) throws SQLException {
        String sql = "SELECT status FROM enrollment WHERE enrollment_id = ? FOR UPDATE";
        try (PreparedStatement statement = connection.prepareStatement(sql)) {
            statement.setLong(1, enrollmentId);
            try (ResultSet resultSet = statement.executeQuery()) {
                if (!resultSet.next()) {
                    return null;
                }
                return resultSet.getString("status");
            }
        }
    }

    public boolean gradeExists(Connection connection, long enrollmentId) throws SQLException {
        String sql = "SELECT enrollment_id FROM grade WHERE enrollment_id = ? FOR UPDATE";
        try (PreparedStatement statement = connection.prepareStatement(sql)) {
            statement.setLong(1, enrollmentId);
            try (ResultSet resultSet = statement.executeQuery()) {
                return resultSet.next();
            }
        }
    }

    public int insert(Connection connection, long enrollmentId, BigDecimal score) throws SQLException {
        String sql = "INSERT INTO grade (enrollment_id, score, is_recorded) VALUES (?, ?, 1)";
        try (PreparedStatement statement = connection.prepareStatement(sql)) {
            statement.setLong(1, enrollmentId);
            statement.setBigDecimal(2, score);
            return statement.executeUpdate();
        }
    }

    public int updateScore(Connection connection, long enrollmentId, BigDecimal score) throws SQLException {
        String sql = "UPDATE grade SET score = ?, is_recorded = 1 WHERE enrollment_id = ?";
        try (PreparedStatement statement = connection.prepareStatement(sql)) {
            statement.setBigDecimal(1, score);
            statement.setLong(2, enrollmentId);
            return statement.executeUpdate();
        }
    }

    public BigDecimal findScore(long enrollmentId) throws SQLException {
        String sql = "SELECT score FROM grade WHERE enrollment_id = ?";
        try (Connection connection = DBUtil.getConnection();
             PreparedStatement statement = connection.prepareStatement(sql)) {
            statement.setLong(1, enrollmentId);
            try (ResultSet resultSet = statement.executeQuery()) {
                if (!resultSet.next()) {
                    return null;
                }
                return resultSet.getBigDecimal("score");
            }
        }
    }

    public List<GradeEntry> findBySection(String sectionNo) throws SQLException {
        String sql = "SELECT e.enrollment_id, s.student_id, s.student_name, e.section_no, "
                + "c.course_name, g.score, g.is_recorded "
                + "FROM enrollment e "
                + "JOIN student s ON e.student_id = s.student_id "
                + "JOIN teaching_section ts ON e.section_no = ts.section_no "
                + "JOIN course c ON ts.course_no = c.course_no "
                + "LEFT JOIN grade g ON e.enrollment_id = g.enrollment_id "
                + "WHERE e.section_no = ? AND e.status = '已选' "
                + "ORDER BY s.student_id, e.enrollment_id";
        try (Connection connection = DBUtil.getConnection();
             PreparedStatement statement = connection.prepareStatement(sql)) {
            statement.setString(1, sectionNo);
            try (ResultSet resultSet = statement.executeQuery()) {
                List<GradeEntry> entries = new ArrayList<GradeEntry>();
                while (resultSet.next()) {
                    entries.add(mapEntry(resultSet));
                }
                return entries;
            }
        }
    }

    public SectionGradeSummary summarize(String sectionNo) throws SQLException {
        String sql = "SELECT COUNT(*) AS enrolled_count, "
                + "SUM(CASE WHEN g.is_recorded = 1 THEN 1 ELSE 0 END) AS recorded_count, "
                + "AVG(CASE WHEN g.is_recorded = 1 THEN g.score END) AS average_score, "
                + "SUM(CASE WHEN g.is_recorded = 1 AND g.score < 60 THEN 1 ELSE 0 END) AS fail_count "
                + "FROM enrollment e "
                + "LEFT JOIN grade g ON e.enrollment_id = g.enrollment_id "
                + "WHERE e.section_no = ? AND e.status = '已选'";
        SectionGradeSummary summary = new SectionGradeSummary();
        summary.setSectionNo(sectionNo);
        try (Connection connection = DBUtil.getConnection();
             PreparedStatement statement = connection.prepareStatement(sql)) {
            statement.setString(1, sectionNo);
            try (ResultSet resultSet = statement.executeQuery()) {
                resultSet.next();
                summary.setEnrolledCount(resultSet.getInt("enrolled_count"));
                summary.setRecordedCount(resultSet.getInt("recorded_count"));
                summary.setAverageScore(resultSet.getBigDecimal("average_score"));
                summary.setFailCount(resultSet.getInt("fail_count"));
            }
        }
        summary.getFailures().addAll(findFailures(sectionNo));
        return summary;
    }

    public List<GradeEntry> findFailures(String sectionNo) throws SQLException {
        String sql = "SELECT e.enrollment_id, s.student_id, s.student_name, e.section_no, "
                + "c.course_name, g.score, g.is_recorded "
                + "FROM enrollment e "
                + "JOIN student s ON e.student_id = s.student_id "
                + "JOIN teaching_section ts ON e.section_no = ts.section_no "
                + "JOIN course c ON ts.course_no = c.course_no "
                + "JOIN grade g ON e.enrollment_id = g.enrollment_id "
                + "WHERE e.section_no = ? AND e.status = '已选' AND g.is_recorded = 1 AND g.score < 60 "
                + "ORDER BY s.student_id";
        try (Connection connection = DBUtil.getConnection();
             PreparedStatement statement = connection.prepareStatement(sql)) {
            statement.setString(1, sectionNo);
            try (ResultSet resultSet = statement.executeQuery()) {
                List<GradeEntry> entries = new ArrayList<GradeEntry>();
                while (resultSet.next()) {
                    entries.add(mapEntry(resultSet));
                }
                return entries;
            }
        }
    }

    public boolean sectionExists(String sectionNo) throws SQLException {
        String sql = "SELECT section_no FROM teaching_section WHERE section_no = ?";
        try (Connection connection = DBUtil.getConnection();
             PreparedStatement statement = connection.prepareStatement(sql)) {
            statement.setString(1, sectionNo);
            try (ResultSet resultSet = statement.executeQuery()) {
                return resultSet.next();
            }
        }
    }

    private GradeEntry mapEntry(ResultSet resultSet) throws SQLException {
        GradeEntry entry = new GradeEntry();
        entry.setEnrollmentId(resultSet.getLong("enrollment_id"));
        entry.setStudentId(resultSet.getString("student_id"));
        entry.setStudentName(resultSet.getString("student_name"));
        entry.setSectionNo(resultSet.getString("section_no"));
        entry.setCourseName(resultSet.getString("course_name"));
        entry.setScore(resultSet.getBigDecimal("score"));
        boolean recorded = resultSet.getBoolean("is_recorded");
        if (resultSet.wasNull()) {
            recorded = false;
        }
        entry.setRecorded(recorded);
        return entry;
    }
}
