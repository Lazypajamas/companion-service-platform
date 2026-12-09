package com.hzb.tutoring.domain;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

@Data
@TableName("tutor_capability")
public class TutorCapability {
    @TableId(type = IdType.AUTO)
    private Long id;
    private Long tutorId;
    private Enums.ServiceType serviceType;
    private String subject;
    private Enums.GradeBand gradeBand;
    private Enums.LessonMode lessonMode;
}

