package com.hzb.tutoring.domain;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.time.LocalDateTime;

@Data
@TableName("growth_plan")
public class GrowthPlan {
    @TableId(type = IdType.AUTO)
    private Long id;
    private Long orderId;
    private Long tutorId;
    private String overallGoal;
    private String phasePlan;
    private LocalDateTime updatedAt;
}

