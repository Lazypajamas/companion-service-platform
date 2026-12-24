package com.hzb.tutoring.controller;

import com.hzb.tutoring.common.ApiResponse;
import com.hzb.tutoring.domain.Enums;
import com.hzb.tutoring.domain.GrowthPlan;
import com.hzb.tutoring.dto.Requests;
import com.hzb.tutoring.dto.ViewModels;
import com.hzb.tutoring.security.AuthenticatedUser;
import com.hzb.tutoring.service.*;
import jakarta.validation.Valid;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/api/tutor")
@PreAuthorize("hasRole('TUTOR')")
public class TutorController {
    private final ProfileService profileService;
    private final OrderService orderService;
    private final LessonService lessonService;
    private final DashboardService dashboardService;
    private final ProfilePhotoService profilePhotoService;

    public TutorController(
            ProfileService profileService,
            OrderService orderService,
            LessonService lessonService,
            DashboardService dashboardService,
            ProfilePhotoService profilePhotoService
    ) {
        this.profileService = profileService;
        this.orderService = orderService;
        this.lessonService = lessonService;
        this.dashboardService = dashboardService;
        this.profilePhotoService = profilePhotoService;
    }

    @GetMapping("/dashboard")
    public ApiResponse<ViewModels.Dashboard> dashboard(@AuthenticationPrincipal AuthenticatedUser user) {
        var profile = profileService.requireTutorByUser(user.id());
        return ApiResponse.ok(dashboardService.tutor(user.id(), profile.getId()));
    }

    @GetMapping("/profile")
    public ApiResponse<ViewModels.TutorProfile> profile(@AuthenticationPrincipal AuthenticatedUser user) {
        return ApiResponse.ok(profileService.tutorProfileByUser(user.id()));
    }

    @PutMapping("/profile")
    public ApiResponse<ViewModels.TutorProfile> saveProfile(
            @AuthenticationPrincipal AuthenticatedUser user,
            @Valid @RequestBody Requests.TutorProfile request
    ) {
        return ApiResponse.ok(profileService.saveTutorProfile(user.id(), request));
    }

    @PostMapping(value = "/profile/photo", consumes = "multipart/form-data")
    public ApiResponse<ViewModels.TutorProfile> uploadPhoto(
            @AuthenticationPrincipal AuthenticatedUser user,
            @RequestPart("file") org.springframework.web.multipart.MultipartFile file
    ) {
        return ApiResponse.ok(profilePhotoService.upload(user.id(), file));
    }

    @GetMapping("/orders/available")
    public ApiResponse<List<ViewModels.OrderSummary>> available(@AuthenticationPrincipal AuthenticatedUser user) {
        return ApiResponse.ok(orderService.tutorAvailableOrders(user.id()));
    }

    @GetMapping("/applications")
    public ApiResponse<List<ViewModels.Application>> applications(@AuthenticationPrincipal AuthenticatedUser user) {
        return ApiResponse.ok(orderService.tutorApplications(user.id()));
    }

    @GetMapping("/orders")
    public ApiResponse<List<ViewModels.OrderSummary>> orders(@AuthenticationPrincipal AuthenticatedUser user) {
        return ApiResponse.ok(orderService.tutorActiveOrders(user.id()));
    }

    @GetMapping("/completed-services")
    public ApiResponse<List<ViewModels.CompletedService>> completedServices(
            @AuthenticationPrincipal AuthenticatedUser user
    ) {
        return ApiResponse.ok(lessonService.completedServices(user.id()));
    }

    @GetMapping("/orders/{id}")
    public ApiResponse<ViewModels.OrderDetail> order(
            @AuthenticationPrincipal AuthenticatedUser user,
            @PathVariable Long id
    ) {
        return ApiResponse.ok(orderService.detail(id, Enums.Role.TUTOR, user.id()));
    }

    @PostMapping("/orders/{id}/apply")
    public ApiResponse<Void> apply(
            @AuthenticationPrincipal AuthenticatedUser user,
            @PathVariable Long id,
            @Valid @RequestBody Requests.Apply request
    ) {
        orderService.apply(user.id(), id, request);
        return ApiResponse.ok();
    }

    @PutMapping("/orders/{id}/plan")
    public ApiResponse<GrowthPlan> plan(
            @AuthenticationPrincipal AuthenticatedUser user,
            @PathVariable Long id,
            @Valid @RequestBody Requests.Plan request
    ) {
        return ApiResponse.ok(lessonService.savePlan(user.id(), id, request));
    }

    @PostMapping("/appointments/{id}/check-in")
    public ApiResponse<ViewModels.Appointment> checkIn(
            @AuthenticationPrincipal AuthenticatedUser user,
            @PathVariable Long id
    ) {
        return ApiResponse.ok(lessonService.checkIn(user.id(), id));
    }

    @PostMapping("/appointments/{id}/complete")
    public ApiResponse<ViewModels.Appointment> complete(
            @AuthenticationPrincipal AuthenticatedUser user,
            @PathVariable Long id,
            @Valid @RequestBody Requests.CompleteLesson request
    ) {
        return ApiResponse.ok(lessonService.complete(user.id(), id, request));
    }

    @PostMapping("/appointments/{id}/cancel")
    public ApiResponse<ViewModels.Appointment> cancel(
            @AuthenticationPrincipal AuthenticatedUser user,
            @PathVariable Long id,
            @Valid @RequestBody Requests.Cancellation request
    ) {
        return ApiResponse.ok(lessonService.requestCancellation(user.id(), Enums.Role.TUTOR, id, request));
    }
}

