package com.hzb.tutoring.domain;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.time.LocalDateTime;

@Data
@TableName("growth_report")
public class GrowthReport {
    @TableId(type = IdType.AUTO)
    private Long id;
    private Long appointmentId;
    private String studyCompletion;
    private String homeworkCompletion;
    private String focusHabit;
    private String emotionState;
    private String highlights;
    private String problems;
    private String nextPlan;
    private LocalDateTime createdAt;
}

