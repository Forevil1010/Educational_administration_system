package edu.course.selection.dao;

import edu.course.selection.model.CourseSelectionView;
import edu.course.selection.model.Enrollment;
import edu.course.selection.model.GradeView;
import edu.course.selection.util.DBUtil;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.util.ArrayList;
import java.util.List;

public class EnrollmentDAO {

    public Integer lockTeachingSectionCapacity(Connection connection, String sectionNo) throws SQLException {
        String sql = "SELECT capacity FROM teaching_section WHERE section_no = ? FOR UPDATE";
        try (PreparedStatement statement = connection.prepareStatement(sql)) {
            statement.setString(1, sectionNo);
            try (ResultSet resultSet = statement.executeQuery()) {
                return resultSet.next() ? resultSet.getInt("capacity") : null;
            }
        }
    }

    public Enrollment findByStudentAndClassForUpdate(Connection connection, String studentId,
                                                     String sectionNo) throws SQLException {
        String sql = "SELECT enrollment_id, student_id, section_no, status "
                + "FROM enrollment WHERE student_id = ? AND section_no = ? FOR UPDATE";
        try (PreparedStatement statement = connection.prepareStatement(sql)) {
            statement.setString(1, studentId);
            statement.setString(2, sectionNo);
            try (ResultSet resultSet = statement.executeQuery()) {
                if (!resultSet.next()) {
                    return null;
                }
                return new Enrollment(
                        resultSet.getLong("enrollment_id"),
                        resultSet.getString("student_id"),
                        resultSet.getString("section_no"),
                        resultSet.getString("status")
                );
            }
        }
    }

    public int countActiveByTeachingClass(Connection connection, String sectionNo) throws SQLException {
        // 必须使用当前读：事务内先前的普通查询已经建立了可重复读快照，
        // 若这里用快照读，等待教学班行锁之后仍会看到加锁前的旧人数，导致并发超额。
        String sql = "SELECT COUNT(*) AS active_count FROM enrollment "
                + "WHERE section_no = ? AND status = ? FOR UPDATE";
        try (PreparedStatement statement = connection.prepareStatement(sql)) {
            statement.setString(1, sectionNo);
            statement.setString(2, Enrollment.STATUS_ENROLLED);
            try (ResultSet resultSet = statement.executeQuery()) {
                resultSet.next();
                return resultSet.getInt("active_count");
            }
        }
    }

    public long insert(Connection connection, String studentId, String sectionNo) throws SQLException {
        String sql = "INSERT INTO enrollment (student_id, section_no, status) VALUES (?, ?, ?)";
        try (PreparedStatement statement = connection.prepareStatement(sql, Statement.RETURN_GENERATED_KEYS)) {
            statement.setString(1, studentId);
            statement.setString(2, sectionNo);
            statement.setString(3, Enrollment.STATUS_ENROLLED);
            statement.executeUpdate();
            try (ResultSet keys = statement.getGeneratedKeys()) {
                if (keys.next()) {
                    return keys.getLong(1);
                }
            }
        }
        throw new SQLException("新增选课记录后未获得选课号");
    }

    public boolean updateStatus(Connection connection, long enrollmentId, String status) throws SQLException {
        String sql = "UPDATE enrollment SET status = ?, "
                + "enrolled_at = CASE WHEN ? = '已选' THEN CURRENT_TIMESTAMP ELSE enrolled_at END "
                + "WHERE enrollment_id = ?";
        try (PreparedStatement statement = connection.prepareStatement(sql)) {
            statement.setString(1, status);
            statement.setString(2, status);
            statement.setLong(3, enrollmentId);
            return statement.executeUpdate() == 1;
        }
    }

    public List<CourseSelectionView> findScheduleByStudent(String studentId) throws SQLException {
        String sql = "SELECT e.enrollment_id, e.section_no, c.course_name, "
                + "ts.semester, ts.class_time, ts.location, e.status, e.enrolled_at "
                + "FROM enrollment e "
                + "JOIN teaching_section ts ON e.section_no = ts.section_no "
                + "JOIN course c ON ts.course_no = c.course_no "
                + "WHERE e.student_id = ? AND e.status = ? "
                + "ORDER BY ts.semester, ts.class_time, e.enrollment_id";
        List<CourseSelectionView> selections = new ArrayList<>();
        try (Connection connection = DBUtil.getConnection();
             PreparedStatement statement = connection.prepareStatement(sql)) {
            statement.setString(1, studentId);
            statement.setString(2, Enrollment.STATUS_ENROLLED);
            try (ResultSet resultSet = statement.executeQuery()) {
                while (resultSet.next()) {
                    selections.add(new CourseSelectionView(
                            resultSet.getLong("enrollment_id"),
                            resultSet.getString("section_no"),
                            resultSet.getString("course_name"),
                            resultSet.getString("semester"),
                            resultSet.getString("class_time"),
                            resultSet.getString("location"),
                            resultSet.getString("status"),
                            resultSet.getTimestamp("enrolled_at")
                    ));
                }
            }
        }
        return selections;
    }

    public List<GradeView> findGradesByStudent(String studentId) throws SQLException {
        String sql = "SELECT e.enrollment_id, e.section_no, c.course_name, g.score, g.is_recorded "
                + "FROM enrollment e "
                + "JOIN teaching_section ts ON e.section_no = ts.section_no "
                + "JOIN course c ON ts.course_no = c.course_no "
                + "LEFT JOIN grade g ON e.enrollment_id = g.enrollment_id "
                + "WHERE e.student_id = ? AND e.status = ? ORDER BY e.enrollment_id";
        List<GradeView> grades = new ArrayList<>();
        try (Connection connection = DBUtil.getConnection();
             PreparedStatement statement = connection.prepareStatement(sql)) {
            statement.setString(1, studentId);
            statement.setString(2, Enrollment.STATUS_ENROLLED);
            try (ResultSet resultSet = statement.executeQuery()) {
                while (resultSet.next()) {
                    grades.add(new GradeView(
                            resultSet.getLong("enrollment_id"),
                            resultSet.getString("section_no"),
                            resultSet.getString("course_name"),
                            resultSet.getBigDecimal("score"),
                            resultSet.getBoolean("is_recorded")
                    ));
                }
            }
        }
        return grades;
    }
}
