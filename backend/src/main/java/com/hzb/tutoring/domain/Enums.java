package com.hzb.tutoring.domain;

public final class Enums {
    private Enums() {}

    public enum Role { PARENT, TUTOR, ADMIN }
    public enum UserStatus { ACTIVE, DISABLED }
    public enum ApprovalStatus { PENDING, APPROVED, REJECTED }
    public enum ServiceType { COMPANION, SUBJECT }
    public enum GradeBand { PRIMARY, JUNIOR, SENIOR }
    public enum LessonMode { ONLINE, OFFLINE }
    public enum OrderStatus {
        SUBMITTED, RECRUITING, PARENT_SELECTING, ACTIVE, COMPLETED, CANCELLED
    }
    public enum ApplicationStatus {
        APPLIED, SHORTLISTED, NOT_SHORTLISTED, SELECTED, REJECTED_BY_PARENT
    }
    public enum AppointmentStatus {
        SCHEDULED, IN_PROGRESS, COMPLETED, CANCEL_REVIEW, CANCELLED, MISSED
    }
}

