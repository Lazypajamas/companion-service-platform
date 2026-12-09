package com.hzb.tutoring.domain;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.time.LocalDateTime;

@Data
@TableName("lesson_appointment")
public class LessonAppointment {
    @TableId(type = IdType.AUTO)
    private Long id;
    private Long orderId;
    private Long tutorId;
    private LocalDateTime startAt;
    private LocalDateTime endAt;
    private Enums.AppointmentStatus status;
    private LocalDateTime checkInAt;
    private LocalDateTime checkOutAt;
    private String parentFeedback;
    private String cancellationReason;
    private String adminResolution;
    private LocalDateTime createdAt;
}

