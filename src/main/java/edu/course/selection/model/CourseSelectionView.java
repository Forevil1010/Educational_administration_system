package edu.course.selection.model;

import java.sql.Timestamp;

public class CourseSelectionView {
    private final long enrollmentId;
    private final String sectionNo;
    private final String courseName;
    private final String semester;
    private final String classTime;
    private final String location;
    private final String status;
    private final Timestamp enrolledAt;

    public CourseSelectionView(long enrollmentId, String sectionNo, String courseName,
                               String semester, String classTime, String location,
                               String status, Timestamp enrolledAt) {
        this.enrollmentId = enrollmentId;
        this.sectionNo = sectionNo;
        this.courseName = courseName;
        this.semester = semester;
        this.classTime = classTime;
        this.location = location;
        this.status = status;
        this.enrolledAt = enrolledAt;
    }

    @Override
    public String toString() {
        return "选课号=" + enrollmentId
                + "，教学班号=" + sectionNo
                + "，课程=" + courseName
                + "，学期=" + semester
                + "，上课时间=" + classTime
                + "，上课地点=" + location
                + "，状态=" + status
                + "，选课时间=" + enrolledAt;
    }
}
