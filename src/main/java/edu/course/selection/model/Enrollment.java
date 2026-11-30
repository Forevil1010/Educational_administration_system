package edu.course.selection.model;

public class Enrollment {
    public static final String STATUS_ENROLLED = "已选";
    public static final String STATUS_DROPPED = "已退";

    private long enrollmentId;
    private String studentId;
    private String sectionNo;
    private String status;

    public Enrollment(long enrollmentId, String studentId, String sectionNo, String status) {
        this.enrollmentId = enrollmentId;
        this.studentId = studentId;
        this.sectionNo = sectionNo;
        this.status = status;
    }

    public long getEnrollmentId() {
        return enrollmentId;
    }

    public String getStudentId() {
        return studentId;
    }

    public String getSectionNo() {
        return sectionNo;
    }

    public String getStatus() {
        return status;
    }
}
