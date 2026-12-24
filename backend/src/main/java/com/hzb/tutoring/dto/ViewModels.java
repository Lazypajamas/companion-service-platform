package com.hzb.tutoring.dto;

import com.hzb.tutoring.domain.*;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;

public final class ViewModels {
    private ViewModels() {}

    public record User(Long id, String username, String displayName, Enums.Role role) {}
    public record Auth(String token, User user) {}
    public record Child(Long id, String name, Enums.GradeBand gradeBand, String notes) {}
    public record Capability(Long id, Enums.ServiceType serviceType, String subject,
                             Enums.GradeBand gradeBand, Enums.LessonMode lessonMode) {}
    public record TutorProfile(Long id, Long userId, String displayName, String education, String bio, String avatarUrl,
                               Enums.ApprovalStatus approvalStatus, String reviewNote,
                               List<Capability> capabilities, LocalDateTime submittedAt,
                               LocalDateTime approvedAt) {}
    public record Application(Long id, Long orderId, Long tutorId, String tutorName, String education, String tutorAvatarUrl,
                              String message, Enums.ApplicationStatus status, LocalDateTime appliedAt) {}
    public record Appointment(Long id, Long orderId, Long tutorId, String tutorName,
                              LocalDateTime startAt, LocalDateTime endAt, Enums.AppointmentStatus status,
                              LocalDateTime checkInAt, LocalDateTime checkOutAt, String parentFeedback,
                              String cancellationReason, String adminResolution, GrowthReport report) {}
    public record BatchAppointmentResult(int createdCount, List<Appointment> appointments) {}
    public record OrderSummary(Long id, String childName, String parentName, String tutorName,
                               Enums.ServiceType serviceType, String subject, Enums.GradeBand gradeBand,
                               Enums.LessonMode lessonMode, Enums.OrderStatus status,
                               Integer totalSessions, Integer completedSessions,
                               LocalDateTime createdAt, String scheduleText) {}
    public record OrderDetail(OrderSummary summary, String goal, String currentSituation, String address,
                              String reviewNote, List<Application> applications,
                              List<Appointment> appointments, GrowthPlan growthPlan) {}
    public record Notification(Long id, String title, String content, String refType, Long refId,
                               LocalDateTime readAt, LocalDateTime createdAt) {}
    public record CancelReview(Long appointmentId, Long orderId, String childName, String tutorName,
                               LocalDateTime startAt, LocalDateTime endAt, String reason) {}
    public record StudentListItem(Long id, String name, Enums.GradeBand gradeBand, String notes,
                                  Long parentId, String parentName, String parentUsername,
                                  long totalOrders, long activeOrders, long completedSessions) {}
    public record StudentOrder(Long id, Enums.ServiceType serviceType, String subject, String tutorName,
                               Enums.OrderStatus status, String scheduleText, Enums.LessonMode lessonMode,
                               Integer completedSessions, Integer totalSessions, LocalDateTime createdAt) {}
    public record StudentDetail(StudentListItem profile, List<StudentOrder> orders) {}
    public record CompletedService(Long appointmentId, Long orderId, String childName, String parentName,
                                   Enums.ServiceType serviceType, String subject, Enums.GradeBand gradeBand,
                                   Enums.LessonMode lessonMode, String address, LocalDateTime startAt,
                                   LocalDateTime endAt, LocalDateTime checkInAt, LocalDateTime checkOutAt,
                                   String studyCompletion, String parentFeedback) {}
    public record Dashboard(long totalOrders, long recruitingOrders, long activeOrders,
                            long completedSessions, long pendingTutors) {}
}

