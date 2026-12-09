package com.hzb.tutoring.controller;

import com.hzb.tutoring.common.ApiResponse;
import com.hzb.tutoring.domain.Enums;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.Map;

@RestController
@RequestMapping("/api/public")
public class PublicController {
    @GetMapping("/meta")
    public ApiResponse<Map<String, Object>> meta() {
        return ApiResponse.ok(Map.of(
                "serviceTypes", Enums.ServiceType.values(),
                "gradeBands", Enums.GradeBand.values(),
                "lessonModes", Enums.LessonMode.values(),
                "roles", new Enums.Role[]{Enums.Role.PARENT, Enums.Role.TUTOR}
        ));
    }
}

