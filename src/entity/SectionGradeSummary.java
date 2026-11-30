package entity;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.List;

public class SectionGradeSummary {
    private String sectionNo;
    private int enrolledCount;
    private int recordedCount;
    private BigDecimal averageScore;
    private int failCount;
    private final List<GradeEntry> failures = new ArrayList<GradeEntry>();

    public String getSectionNo() {
        return sectionNo;
    }

    public void setSectionNo(String sectionNo) {
        this.sectionNo = sectionNo;
    }

    public int getEnrolledCount() {
        return enrolledCount;
    }

    public void setEnrolledCount(int enrolledCount) {
        this.enrolledCount = enrolledCount;
    }

    public int getRecordedCount() {
        return recordedCount;
    }

    public void setRecordedCount(int recordedCount) {
        this.recordedCount = recordedCount;
    }

    public BigDecimal getAverageScore() {
        return averageScore;
    }

    public void setAverageScore(BigDecimal averageScore) {
        this.averageScore = averageScore;
    }

    public int getFailCount() {
        return failCount;
    }

    public void setFailCount(int failCount) {
        this.failCount = failCount;
    }

    public List<GradeEntry> getFailures() {
        return failures;
    }
}
