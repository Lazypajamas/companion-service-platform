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
@RequestMapping("/api/parent")
@PreAuthorize("hasRole('PARENT')")
public class ParentController {
    private final ProfileService profileService;
    private final OrderService orderService;
    private final LessonService lessonService;
    private final DashboardService dashboardService;

    public ParentController(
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
    public ApiResponse<ViewModels.Dashboard> dashboard(@AuthenticationPrincipal AuthenticatedUser user) {
        return ApiResponse.ok(dashboardService.parent(user.id()));
    }

    @GetMapping("/children")
    public ApiResponse<List<ViewModels.Child>> children(@AuthenticationPrincipal AuthenticatedUser user) {
        return ApiResponse.ok(profileService.children(user.id()));
    }

    @PostMapping("/children")
    public ApiResponse<ViewModels.Child> createChild(
            @AuthenticationPrincipal AuthenticatedUser user,
            @Valid @RequestBody Requests.Child request
    ) {
        return ApiResponse.ok(profileService.createChild(user.id(), request));
    }

    @PutMapping("/children/{id}")
    public ApiResponse<ViewModels.Child> updateChild(
            @AuthenticationPrincipal AuthenticatedUser user,
            @PathVariable Long id,
            @Valid @RequestBody Requests.Child request
    ) {
        return ApiResponse.ok(profileService.updateChild(user.id(), id, request));
    }

    @DeleteMapping("/children/{id}")
    public ApiResponse<Void> deleteChild(
            @AuthenticationPrincipal AuthenticatedUser user,
            @PathVariable Long id
    ) {
        profileService.deleteChild(user.id(), id);
        return ApiResponse.ok();
    }

    @GetMapping("/orders")
    public ApiResponse<List<ViewModels.OrderSummary>> orders(@AuthenticationPrincipal AuthenticatedUser user) {
        return ApiResponse.ok(orderService.parentOrders(user.id()));
    }

    @PostMapping("/orders")
    public ApiResponse<ViewModels.OrderDetail> createOrder(
            @AuthenticationPrincipal AuthenticatedUser user,
            @Valid @RequestBody Requests.CreateOrder request
    ) {
        return ApiResponse.ok(orderService.create(user.id(), request));
    }

    @GetMapping("/orders/{id}")
    public ApiResponse<ViewModels.OrderDetail> order(
            @AuthenticationPrincipal AuthenticatedUser user,
            @PathVariable Long id
    ) {
        return ApiResponse.ok(orderService.detail(id, Enums.Role.PARENT, user.id()));
    }

    @PostMapping("/orders/{id}/select-tutor")
    public ApiResponse<ViewModels.OrderDetail> selectTutor(
            @AuthenticationPrincipal AuthenticatedUser user,
            @PathVariable Long id,
            @Valid @RequestBody Requests.SelectTutor request
    ) {
        return ApiResponse.ok(orderService.selectTutor(user.id(), id, request));
    }

    @PostMapping("/orders/{id}/cancel")
    public ApiResponse<Void> cancelOrder(
            @AuthenticationPrincipal AuthenticatedUser user,
            @PathVariable Long id,
            @Valid @RequestBody Requests.CancelOrder request
    ) {
        orderService.cancelOrder(user.id(), Enums.Role.PARENT, id, request);
        return ApiResponse.ok();
    }

    @PostMapping("/appointments/{id}/feedback")
    public ApiResponse<Void> feedback(
            @AuthenticationPrincipal AuthenticatedUser user,
            @PathVariable Long id,
            @Valid @RequestBody Requests.ParentFeedback request
    ) {
        lessonService.parentFeedback(user.id(), id, request);
        return ApiResponse.ok();
    }

    @PostMapping("/appointments/{id}/cancel")
    public ApiResponse<ViewModels.Appointment> cancel(
            @AuthenticationPrincipal AuthenticatedUser user,
            @PathVariable Long id,
            @Valid @RequestBody Requests.Cancellation request
    ) {
        return ApiResponse.ok(lessonService.requestCancellation(user.id(), Enums.Role.PARENT, id, request));
    }
}

