package com.hzb.tutoring.controller;

import com.hzb.tutoring.common.ApiResponse;
import com.hzb.tutoring.dto.ViewModels;
import com.hzb.tutoring.security.AuthenticatedUser;
import com.hzb.tutoring.service.NotificationService;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.Map;

@RestController
@RequestMapping("/api/notifications")
public class NotificationController {
    private final NotificationService notificationService;

    public NotificationController(NotificationService notificationService) {
        this.notificationService = notificationService;
    }

    @GetMapping
    public ApiResponse<List<ViewModels.Notification>> list(@AuthenticationPrincipal AuthenticatedUser user) {
        return ApiResponse.ok(notificationService.list(user.id()));
    }

    @GetMapping("/unread-count")
    public ApiResponse<Map<String, Long>> unread(@AuthenticationPrincipal AuthenticatedUser user) {
        return ApiResponse.ok(Map.of("count", notificationService.unreadCount(user.id())));
    }

    @PostMapping("/{id}/read")
    public ApiResponse<Void> read(
            @AuthenticationPrincipal AuthenticatedUser user,
            @PathVariable Long id
    ) {
        notificationService.markRead(user.id(), id);
        return ApiResponse.ok();
    }

    @PostMapping("/read-all")
    public ApiResponse<Void> readAll(@AuthenticationPrincipal AuthenticatedUser user) {
        notificationService.markAllRead(user.id());
        return ApiResponse.ok();
    }
}

