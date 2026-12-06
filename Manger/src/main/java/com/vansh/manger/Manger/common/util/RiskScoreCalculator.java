package com.vansh.manger.Manger.common.util;

import com.vansh.manger.Manger.attendance.entity.Attendance;
import com.vansh.manger.Manger.attendance.entity.AttendanceStatus;
import com.vansh.manger.Manger.exam.entity.StudentSubjectMarks;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Objects;

/**
 * Shared utility for computing academic risk scores.
 */
public final class RiskScoreCalculator {

    private RiskScoreCalculator() {
    }

    public record RiskResult(
            int riskScore,
            String riskLevel,
            Double attendancePercentage,
            Double averagePercentage,
            String weakestSubject,
            List<String> reasons,
            String recommendedAction
    ) {}

    public static RiskResult computeRisk(List<Attendance> attendanceRecords,
                                         List<StudentSubjectMarks> marks) {
        Objects.requireNonNull(attendanceRecords, "attendanceRecords must not be null");
        Objects.requireNonNull(marks, "marks must not be null");

        if (attendanceRecords.isEmpty() && marks.isEmpty()) {
            return new RiskResult(
                    0,
                    "Insufficient Data",
                    null,
                    null,
                    null,
                    List.of("No attendance or assessment records are available yet."),
                    "Collect attendance and assessment data before assigning an academic risk level."
            );
        }

        double attendancePct = calculateAttendancePercentage(attendanceRecords);
        double averagePct = calculateAveragePercentage(marks);
        String weakest = findWeakestSubject(marks);

        long failedSubjects = marks.stream().filter(m -> toPercentage(m) < 40.0).count();
        long absences = attendanceRecords.stream()
                .filter(r -> r.getAttendanceStatus() == AttendanceStatus.ABSENT)
                .count();

        int riskScore = 0;
        List<String> reasons = new ArrayList<>();

        if (!attendanceRecords.isEmpty()) {
            if (attendancePct < 75) {
                riskScore += 40;
                reasons.add("critical attendance drop");
            } else if (attendancePct < 85) {
                riskScore += 20;
                reasons.add("attendance below target");
            }
        }

        if (!marks.isEmpty()) {
            if (averagePct < 40) {
                riskScore += 40;
                reasons.add("average below passing");
            } else if (averagePct < 55) {
                riskScore += 25;
                reasons.add("low exam average");
            }

            if (failedSubjects >= 2) {
                riskScore += 20;
                reasons.add("multiple weak subjects");
            } else if (failedSubjects == 1 && weakest != null) {
                riskScore += 10;
                reasons.add("needs support in " + weakest);
            }
        }

        if (absences >= 3) {
            riskScore += 10;
            reasons.add("frequent absence pattern");
        }

        String level = resolveRiskLevel(riskScore);
        String action = buildRecommendedAction(
                attendanceRecords.isEmpty() ? null : attendancePct,
                marks.isEmpty() ? null : averagePct,
                weakest
        );

        return new RiskResult(
                riskScore,
                level,
                attendanceRecords.isEmpty() ? null : roundTwo(attendancePct),
                marks.isEmpty() ? null : roundTwo(averagePct),
                weakest,
                List.copyOf(reasons),
                action
        );
    }

    public static double calculateAttendancePercentage(List<Attendance> records) {
        if (records.isEmpty()) return 100.0;
        long present = records.stream().filter(r -> r.getAttendanceStatus() == AttendanceStatus.PRESENT).count();
        return (present * 100.0) / records.size();
    }

    public static double calculateAveragePercentage(List<StudentSubjectMarks> marks) {
        if (marks.isEmpty()) return 100.0;
        return marks.stream().mapToDouble(RiskScoreCalculator::toPercentage).average().orElse(100.0);
    }

    public static String findWeakestSubject(List<StudentSubjectMarks> marks) {
        return marks.stream()
                .min(Comparator.comparingDouble(RiskScoreCalculator::toPercentage))
                .map(m -> m.getSubject().getName())
                .orElse(null);
    }

    public static String resolveRiskLevel(int riskScore) {
        if (riskScore >= 60) return "High";
        if (riskScore >= 35) return "Medium";
        if (riskScore >= 25) return "Watch";
        return "No Risk";
    }

    private static double toPercentage(StudentSubjectMarks mark) {
        if (mark.getMarksObtained() == null || mark.getTotalMarks() == null || mark.getTotalMarks() <= 0) {
            return 0.0;
        }
        return (mark.getMarksObtained() / mark.getTotalMarks()) * 100.0;
    }

    private static String buildRecommendedAction(Double attendancePct, Double averagePct, String weakest) {
        if (attendancePct != null && averagePct != null && attendancePct < 75 && averagePct < 40) {
            return "Call guardian this week and start a remedial follow-up plan.";
        }
        if (attendancePct != null && attendancePct < 75) {
            return "Check attendance barriers and contact home before the pattern deepens.";
        }
        if (weakest != null && averagePct != null && averagePct < 55) {
            return "Plan a short remedial revision in " + weakest + " and recheck next assessment.";
        }
        return "Keep this student on a watchlist and review progress in the next class test.";
    }

    private static double roundTwo(double value) {
        return Math.round(value * 100.0) / 100.0;
    }
}
