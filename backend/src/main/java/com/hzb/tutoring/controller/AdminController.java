package com.hzb.tutoring.controller;

import com.hzb.tutoring.common.ApiResponse;
import com.hzb.tutoring.domain.Enums;
import com.hzb.tutoring.dto.Requests;
import com.hzb.tutoring.dto.ViewModels;
import com.hzb.tutoring.security.AuthenticatedUser;
import com.hzb.tutoring.service.DashboardService;
import com.hzb.tutoring.service.LessonService;
import com.hzb.tutoring.service.OrderService;
import com.hzb.tutoring.service.ProfileService;
import jakarta.validation.Valid;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/api/admin")
@PreAuthorize("hasRole('ADMIN')")
public class AdminController {
    private final ProfileService profileService;
    private final OrderService orderService;
    private final LessonService lessonService;
    private final DashboardService dashboardService;

    public AdminController(
            ProfileService profileService,
            OrderService orderService,
            LessonService lessonService,
            DashboardService dashboardService
    ) {
        this.profileService = profileService;
        this.orderService = orderService;
        this.lessonService = lessonService;
        this.dashboardService = dashboardService;
    }

    @GetMapping("/dashboard")
    public ApiResponse<ViewModels.Dashboard> dashboard() {
        return ApiResponse.ok(dashboardService.admin());
    }

    @GetMapping("/tutors")
    public ApiResponse<List<ViewModels.TutorProfile>> tutors(
            @RequestParam(required = false) Enums.ApprovalStatus status
    ) {
        return ApiResponse.ok(profileService.tutorProfiles(status));
    }

    @GetMapping("/students")
    public ApiResponse<List<ViewModels.StudentListItem>> students() {
        return ApiResponse.ok(profileService.studentProfiles());
    }

    @GetMapping("/students/{id}")
    public ApiResponse<ViewModels.StudentDetail> student(@PathVariable Long id) {
        return ApiResponse.ok(profileService.studentDetail(id));
    }

    @PostMapping("/tutors/{id}/review")
    public ApiResponse<Void> review(
            @PathVariable Long id,
            @Valid @RequestBody Requests.ReviewTutor request
    ) {
        profileService.reviewTutor(id, request);
        return ApiResponse.ok();
    }

    @GetMapping("/orders")
    public ApiResponse<List<ViewModels.OrderSummary>> orders(
            @RequestParam(required = false) Enums.OrderStatus status
    ) {
        return ApiResponse.ok(orderService.adminOrders(status));
    }

    @GetMapping("/orders/{id}")
    public ApiResponse<ViewModels.OrderDetail> order(
            @AuthenticationPrincipal AuthenticatedUser user,
            @PathVariable Long id
    ) {
        return ApiResponse.ok(orderService.detail(id, Enums.Role.ADMIN, user.id()));
    }

    @PostMapping("/orders/{id}/publish")
    public ApiResponse<Void> publish(
            @AuthenticationPrincipal AuthenticatedUser user,
            @PathVariable Long id
    ) {
        orderService.publish(user.id(), id);
        return ApiResponse.ok();
    }

    @PostMapping("/orders/{id}/shortlist")
    public ApiResponse<Void> shortlist(
            @AuthenticationPrincipal AuthenticatedUser user,
            @PathVariable Long id,
            @Valid @RequestBody Requests.Shortlist request
    ) {
        orderService.shortlist(user.id(), id, request);
        return ApiResponse.ok();
    }

    @PostMapping("/orders/{id}/cancel")
    public ApiResponse<Void> cancelOrder(
            @AuthenticationPrincipal AuthenticatedUser user,
            @PathVariable Long id,
            @Valid @RequestBody Requests.CancelOrder request
    ) {
        orderService.cancelOrder(user.id(), Enums.Role.ADMIN, id, request);
        return ApiResponse.ok();
    }

    @PostMapping("/orders/{id}/appointments")
    public ApiResponse<ViewModels.Appointment> createAppointment(
            @AuthenticationPrincipal AuthenticatedUser user,
            @PathVariable Long id,
            @Valid @RequestBody Requests.Appointment request
    ) {
        return ApiResponse.ok(lessonService.createAppointment(user.id(), id, request));
    }

    @PostMapping("/orders/{id}/appointments/batch")
    public ApiResponse<ViewModels.BatchAppointmentResult> createAppointments(
            @AuthenticationPrincipal AuthenticatedUser user,
            @PathVariable Long id,
            @Valid @RequestBody Requests.BatchAppointment request
    ) {
        return ApiResponse.ok(lessonService.createAppointments(user.id(), id, request));
    }

    @PostMapping("/appointments/{id}/resolve-cancel")
    public ApiResponse<ViewModels.Appointment> resolveCancellation(
            @AuthenticationPrincipal AuthenticatedUser user,
            @PathVariable Long id,
            @Valid @RequestBody Requests.ResolveCancellation request
    ) {
        return ApiResponse.ok(lessonService.resolveCancellation(user.id(), id, request));
    }

    @PostMapping("/appointments/{id}/cancel")
    public ApiResponse<ViewModels.Appointment> cancelAppointment(
            @AuthenticationPrincipal AuthenticatedUser user,
            @PathVariable Long id,
            @Valid @RequestBody Requests.Cancellation request
    ) {
        return ApiResponse.ok(lessonService.adminCancelAppointment(user.id(), id, request));
    }

    @GetMapping("/cancel-reviews")
    public ApiResponse<List<ViewModels.CancelReview>> cancelReviews() {
        return ApiResponse.ok(lessonService.cancelReviews());
    }
}

