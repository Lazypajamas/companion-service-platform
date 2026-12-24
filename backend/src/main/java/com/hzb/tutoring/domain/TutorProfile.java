package com.hzb.tutoring.domain;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.time.LocalDateTime;

@Data
@TableName("tutor_profile")
public class TutorProfile {
    @TableId(type = IdType.AUTO)
    private Long id;
    private Long userId;
    private String education;
    private String bio;
    private String avatarUrl;
    private Enums.ApprovalStatus approvalStatus;
    private String reviewNote;
    private LocalDateTime submittedAt;
    private LocalDateTime approvedAt;
}

