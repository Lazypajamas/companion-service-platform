package com.hzb.tutoring.dto;

import com.hzb.tutoring.domain.Enums;
import jakarta.validation.Valid;
import jakarta.validation.constraints.*;

import java.time.LocalDateTime;
import java.time.LocalDate;
import java.time.LocalTime;
import java.util.List;

public final class Requests {
    private Requests() {}

    public record Register(
            @NotBlank @Size(min = 4, max = 50) String username,
            @NotBlank @Size(min = 8, max = 72) String password,
            @NotBlank @Size(max = 50) String displayName,
            @NotNull Enums.Role role
    ) {}

    public record Login(
            @NotBlank String username,
            @NotBlank String password
    ) {}

    public record Child(
            @NotBlank @Size(max = 50) String name,
            @NotNull Enums.GradeBand gradeBand,
            @Size(max = 1000) String notes
    ) {}

    public record Capability(
            @NotNull Enums.ServiceType serviceType,
            @Size(max = 50) String subject,
            @NotNull Enums.GradeBand gradeBand,
            @NotNull Enums.LessonMode lessonMode
    ) {}

    public record TutorProfile(
            @NotBlank @Size(max = 200) String education,
            @NotBlank @Size(max = 1500) String bio,
            @NotEmpty List<@Valid Capability> capabilities
    ) {}

    public record CreateOrder(
            @NotNull Long childId,
            @NotNull Enums.ServiceType serviceType,
            @Size(max = 50) String subject,
            @NotNull Enums.GradeBand gradeBand,
            @NotNull Enums.LessonMode lessonMode,
            @NotBlank @Size(max = 1500) String goal,
            @Size(max = 1500) String currentSituation,
            @NotBlank @Size(max = 500) String scheduleText,
            @Size(max = 500) String address,
            @NotNull @Min(1) @Max(60) Integer totalSessions
    ) {}

    public record Apply(@NotBlank @Size(max = 1000) String message) {}

    public record Shortlist(@NotEmpty List<Long> applicationIds) {}

    public record SelectTutor(@NotNull Long applicationId) {}

    public record Appointment(
            @NotNull LocalDateTime startAt,
            @NotNull LocalDateTime endAt
    ) {}

    public record BatchAppointment(
            @NotNull LocalDate startDate,
            @NotNull LocalDate endDate,
            @NotNull LocalTime startTime,
            @NotNull LocalTime endTime,
            @NotEmpty List<@Min(1) @Max(7) Integer> weekdays
    ) {}

    public record Plan(
            @NotBlank @Size(max = 1200) String overallGoal,
            @NotBlank @Size(max = 3000) String phasePlan
    ) {}

    public record CompleteLesson(
            @NotBlank @Size(max = 1500) String studyCompletion,
            @Size(max = 1500) String homeworkCompletion,
            @Size(max = 1500) String focusHabit,
            @Size(max = 1500) String emotionState,
            @Size(max = 1500) String highlights,
            @Size(max = 1500) String problems,
            @Size(max = 1500) String nextPlan
    ) {}

    public record ParentFeedback(@NotBlank @Size(max = 1500) String feedback) {}

    public record Cancellation(
            @NotBlank @Size(max = 500) String reason
    ) {}

    public record ResolveCancellation(
            @NotBlank String action,
            @Size(max = 500) String note
    ) {}

    public record CancelOrder(
            @NotBlank @Size(max = 500) String reason
    ) {}

    public record ReviewTutor(
            @NotNull Enums.ApprovalStatus status,
            @Size(max = 500) String note
    ) {}
}

