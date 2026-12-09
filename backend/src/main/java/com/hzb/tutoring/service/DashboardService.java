package com.hzb.tutoring.service;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.hzb.tutoring.domain.*;
import com.hzb.tutoring.dto.ViewModels;
import com.hzb.tutoring.mapper.*;
import org.springframework.stereotype.Service;

@Service
public class DashboardService {
    private final CompanionOrderMapper orderMapper;
    private final LessonAppointmentMapper appointmentMapper;
    private final TutorProfileMapper tutorMapper;

    public DashboardService(
            CompanionOrderMapper orderMapper,
            LessonAppointmentMapper appointmentMapper,
            TutorProfileMapper tutorMapper
    ) {
        this.orderMapper = orderMapper;
        this.appointmentMapper = appointmentMapper;
        this.tutorMapper = tutorMapper;
    }

    public ViewModels.Dashboard admin() {
        return new ViewModels.Dashboard(
                orderMapper.selectCount(null),
                orderMapper.selectCount(new LambdaQueryWrapper<CompanionOrder>()
                        .eq(CompanionOrder::getStatus, Enums.OrderStatus.RECRUITING)),
                orderMapper.selectCount(new LambdaQueryWrapper<CompanionOrder>()
                        .eq(CompanionOrder::getStatus, Enums.OrderStatus.ACTIVE)),
                appointmentMapper.selectCount(new LambdaQueryWrapper<LessonAppointment>()
                        .eq(LessonAppointment::getStatus, Enums.AppointmentStatus.COMPLETED)),
                tutorMapper.selectCount(new LambdaQueryWrapper<TutorProfile>()
                        .eq(TutorProfile::getApprovalStatus, Enums.ApprovalStatus.PENDING))
        );
    }

    public ViewModels.Dashboard parent(Long parentId) {
        var orders = orderMapper.selectList(new LambdaQueryWrapper<CompanionOrder>()
                .eq(CompanionOrder::getParentId, parentId));
        return new ViewModels.Dashboard(
                orders.size(),
                orders.stream().filter(o -> o.getStatus() == Enums.OrderStatus.RECRUITING
                        || o.getStatus() == Enums.OrderStatus.PARENT_SELECTING).count(),
                orders.stream().filter(o -> o.getStatus() == Enums.OrderStatus.ACTIVE).count(),
                orders.stream().mapToLong(o -> o.getCompletedSessions() == null ? 0 : o.getCompletedSessions()).sum(),
                0
        );
    }

    public ViewModels.Dashboard tutor(Long userId, Long tutorId) {
        var orders = orderMapper.selectList(new LambdaQueryWrapper<CompanionOrder>()
                .eq(CompanionOrder::getTutorId, tutorId));
        long completed = appointmentMapper.selectCount(new LambdaQueryWrapper<LessonAppointment>()
                .eq(LessonAppointment::getTutorId, tutorId)
                .eq(LessonAppointment::getStatus, Enums.AppointmentStatus.COMPLETED));
        long active = orders.stream().filter(o -> o.getStatus() == Enums.OrderStatus.ACTIVE).count();
        return new ViewModels.Dashboard(orders.size(), 0, active, completed, 0);
    }
}

