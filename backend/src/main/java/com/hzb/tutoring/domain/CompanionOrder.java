package com.hzb.tutoring.domain;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.time.LocalDateTime;

@Data
@TableName("companion_order")
public class CompanionOrder {
    @TableId(type = IdType.AUTO)
    private Long id;
    private Long parentId;
    private Long childId;
    private Long tutorId;
    private Enums.ServiceType serviceType;
    private String subject;
    private Enums.GradeBand gradeBand;
    private Enums.LessonMode lessonMode;
    private String goal;
    private String currentSituation;
    private String scheduleText;
    private String address;
    private Enums.OrderStatus status;
    private Integer totalSessions;
    private Integer completedSessions;
    private String reviewNote;
    private LocalDateTime createdAt;
    private LocalDateTime publishedAt;
    private LocalDateTime selectedAt;
    private LocalDateTime updatedAt;
}

