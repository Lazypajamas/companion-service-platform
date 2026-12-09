package com.hzb.tutoring.service;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.conditions.update.LambdaUpdateWrapper;
import com.hzb.tutoring.common.BusinessException;
import com.hzb.tutoring.domain.*;
import com.hzb.tutoring.dto.Requests;
import com.hzb.tutoring.dto.ViewModels;
import com.hzb.tutoring.mapper.*;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Objects;

@Service
public class LessonService {
    private final CompanionOrderMapper orderMapper;
    private final LessonAppointmentMapper appointmentMapper;
    private final GrowthPlanMapper planMapper;
    private final GrowthReportMapper reportMapper;
    private final TutorProfileMapper tutorMapper;
    private final AppUserMapper userMapper;
    private final ProfileService profileService;
    private final NotificationService notificationService;

    public LessonService(
            CompanionOrderMapper orderMapper,
            LessonAppointmentMapper appointmentMapper,
            GrowthPlanMapper planMapper,
            GrowthReportMapper reportMapper,
            TutorProfileMapper tutorMapper,
            AppUserMapper userMapper,
            ProfileService profileService,
            NotificationService notificationService
    ) {
        this.orderMapper = orderMapper;
        this.appointmentMapper = appointmentMapper;
        this.planMapper = planMapper;
        this.reportMapper = reportMapper;
        this.tutorMapper = tutorMapper;
        this.userMapper = userMapper;
        this.profileService = profileService;
        this.notificationService = notificationService;
    }

    public ViewModels.Appointment createAppointment(Long adminId, Long orderId, Requests.Appointment request) {
        CompanionOrder order = requireOrder(orderId);
        if (order.getStatus() != Enums.OrderStatus.ACTIVE) {
            throw BusinessException.conflict("只有进行中的订单可以安排服务");
        }
        if (request.startAt() == null || request.endAt() == null || !request.endAt().isAfter(request.startAt())) {
            throw BusinessException.badRequest("结束时间必须晚于开始时间");
        }
        long planned = appointmentMapper.selectCount(new LambdaQueryWrapper<LessonAppointment>()
                .eq(LessonAppointment::getOrderId, orderId)
                .in(LessonAppointment::getStatus,
                        Enums.AppointmentStatus.SCHEDULED, Enums.AppointmentStatus.IN_PROGRESS));
        if (order.getCompletedSessions() + planned >= order.getTotalSessions()) {
            throw BusinessException.conflict("该订单剩余可安排次数不足");
        }
        long conflicts = appointmentMapper.selectCount(new LambdaQueryWrapper<LessonAppointment>()
                .eq(LessonAppointment::getTutorId, order.getTutorId())
                .in(LessonAppointment::getStatus,
                        Enums.AppointmentStatus.SCHEDULED, Enums.AppointmentStatus.IN_PROGRESS)
                .lt(LessonAppointment::getStartAt, request.endAt())
                .gt(LessonAppointment::getEndAt, request.startAt()));
        if (conflicts > 0) throw BusinessException.conflict("陪伴师在该时段已有服务");

        LessonAppointment appointment = new LessonAppointment();
        appointment.setOrderId(orderId);
        appointment.setTutorId(order.getTutorId());
        appointment.setStartAt(request.startAt());
        appointment.setEndAt(request.endAt());
        appointment.setStatus(Enums.AppointmentStatus.SCHEDULED);
        appointment.setCreatedAt(LocalDateTime.now());
        appointmentMapper.insert(appointment);

        TutorProfile tutor = tutorMapper.selectById(order.getTutorId());
        if (tutor != null) {
            notificationService.send(tutor.getUserId(), "新的陪伴服务安排",
                    "订单 #" + orderId + " 已安排一次服务，请按时查看并打卡。", "ORDER", orderId);
        }
        notificationService.send(order.getParentId(), "服务时间已安排",
                "订单 #" + orderId + " 已新增一次服务安排。", "ORDER", orderId);
        return view(appointment);
    }

    @Transactional
    public ViewModels.Appointment checkIn(Long userId, Long appointmentId) {
        TutorProfile tutor = profileService.requireApprovedTutorByUser(userId);
        LessonAppointment appointment = requireTutorAppointment(tutor.getId(), appointmentId);
        if (appointment.getStatus() != Enums.AppointmentStatus.SCHEDULED) {
            throw BusinessException.conflict("当前服务不能开始打卡");
        }
        int updated = appointmentMapper.update(null, new LambdaUpdateWrapper<LessonAppointment>()
                .eq(LessonAppointment::getId, appointmentId)
                .eq(LessonAppointment::getStatus, Enums.AppointmentStatus.SCHEDULED)
                .set(LessonAppointment::getStatus, Enums.AppointmentStatus.IN_PROGRESS)
                .set(LessonAppointment::getCheckInAt, LocalDateTime.now()));
        if (updated == 0) throw BusinessException.conflict("打卡状态已发生变化，请刷新");
        appointment = appointmentMapper.selectById(appointmentId);
        CompanionOrder order = requireOrder(appointment.getOrderId());
        notificationService.send(order.getParentId(), "陪伴师已开始服务",
                "订单 #" + order.getId() + " 的陪伴师已完成开始打卡。", "ORDER", order.getId());
        return view(appointment);
    }

    @Transactional
    public ViewModels.Appointment complete(
            Long userId,
            Long appointmentId,
            Requests.CompleteLesson request
    ) {
        TutorProfile tutor = profileService.requireApprovedTutorByUser(userId);
        LessonAppointment appointment = requireTutorAppointment(tutor.getId(), appointmentId);
        if (appointment.getStatus() != Enums.AppointmentStatus.IN_PROGRESS) {
            throw BusinessException.conflict("请先完成开始打卡");
        }
        LocalDateTime now = LocalDateTime.now();
        int updated = appointmentMapper.update(null, new LambdaUpdateWrapper<LessonAppointment>()
                .eq(LessonAppointment::getId, appointmentId)
                .eq(LessonAppointment::getStatus, Enums.AppointmentStatus.IN_PROGRESS)
                .set(LessonAppointment::getStatus, Enums.AppointmentStatus.COMPLETED)
                .set(LessonAppointment::getCheckOutAt, now));
        if (updated == 0) throw BusinessException.conflict("服务已完成，请勿重复提交");
        GrowthReport report = new GrowthReport();
        report.setAppointmentId(appointmentId);
        report.setStudyCompletion(request.studyCompletion().trim());
        report.setHomeworkCompletion(request.homeworkCompletion());
        report.setFocusHabit(request.focusHabit());
        report.setEmotionState(request.emotionState());
        report.setHighlights(request.highlights());
        report.setProblems(request.problems());
        report.setNextPlan(request.nextPlan());
        report.setCreatedAt(now);
        reportMapper.insert(report);

        CompanionOrder order = requireOrder(appointment.getOrderId());
        order.setCompletedSessions(order.getCompletedSessions() + 1);
        if (order.getCompletedSessions() >= order.getTotalSessions()) {
            order.setStatus(Enums.OrderStatus.COMPLETED);
        }
        order.setUpdatedAt(now);
        orderMapper.updateById(order);
        notificationService.send(order.getParentId(), "成长反馈已提交",
                "订单 #" + order.getId() + " 已完成本次服务并提交成长记录。", "ORDER", order.getId());
        for (AppUser admin : userMapper.selectList(new LambdaQueryWrapper<AppUser>()
                .eq(AppUser::getRole, Enums.Role.ADMIN))) {
            notificationService.send(admin.getId(), "陪伴服务完成",
                    "陪伴师已完成订单 #" + order.getId() + " 的一次服务。", "ORDER", order.getId());
        }
        return view(appointmentMapper.selectById(appointmentId));
    }

    @Transactional
    public GrowthPlan savePlan(Long userId, Long orderId, Requests.Plan request) {
        TutorProfile tutor = profileService.requireApprovedTutorByUser(userId);
        CompanionOrder order = requireOrder(orderId);
        if (!Objects.equals(order.getTutorId(), tutor.getId()) || order.getStatus() != Enums.OrderStatus.ACTIVE) {
            throw BusinessException.forbidden("无权维护该服务计划");
        }
        GrowthPlan plan = planMapper.selectOne(new LambdaQueryWrapper<GrowthPlan>()
                .eq(GrowthPlan::getOrderId, orderId));
        if (plan == null) {
            plan = new GrowthPlan();
            plan.setOrderId(orderId);
            plan.setTutorId(tutor.getId());
            plan.setOverallGoal(request.overallGoal().trim());
            plan.setPhasePlan(request.phasePlan().trim());
            plan.setUpdatedAt(LocalDateTime.now());
            planMapper.insert(plan);
        } else {
            plan.setOverallGoal(request.overallGoal().trim());
            plan.setPhasePlan(request.phasePlan().trim());
            plan.setUpdatedAt(LocalDateTime.now());
            planMapper.updateById(plan);
        }
        notificationService.send(order.getParentId(), "成长计划已更新",
                "订单 #" + orderId + " 的成长目标与阶段计划已更新。", "ORDER", orderId);
        return plan;
    }

    public void parentFeedback(Long parentId, Long appointmentId, Requests.ParentFeedback request) {
        LessonAppointment appointment = appointmentMapper.selectById(appointmentId);
        if (appointment == null) throw BusinessException.notFound("服务记录不存在");
        CompanionOrder order = requireOrder(appointment.getOrderId());
        if (!order.getParentId().equals(parentId)) throw BusinessException.notFound("服务记录不存在");
        if (appointment.getStatus() != Enums.AppointmentStatus.COMPLETED) {
            throw BusinessException.conflict("服务完成后才能反馈");
        }
        appointment.setParentFeedback(request.feedback().trim());
        appointmentMapper.updateById(appointment);
        TutorProfile tutor = tutorMapper.selectById(order.getTutorId());
        if (tutor != null) {
            notificationService.send(tutor.getUserId(), "家长提交了反馈",
                    "家长对订单 #" + order.getId() + " 的一次服务提交了反馈。", "ORDER", order.getId());
        }
    }

    private LessonAppointment requireTutorAppointment(Long tutorId, Long appointmentId) {
        LessonAppointment appointment = appointmentMapper.selectById(appointmentId);
        if (appointment == null || !appointment.getTutorId().equals(tutorId)) {
            throw BusinessException.notFound("服务记录不存在");
        }
        return appointment;
    }

    private CompanionOrder requireOrder(Long orderId) {
        CompanionOrder order = orderMapper.selectById(orderId);
        if (order == null) throw BusinessException.notFound("订单不存在");
        return order;
    }

    private ViewModels.Appointment view(LessonAppointment appointment) {
        CompanionOrder order = orderMapper.selectById(appointment.getOrderId());
        TutorProfile tutor = tutorMapper.selectById(appointment.getTutorId());
        AppUser tutorUser = tutor == null ? null : userMapper.selectById(tutor.getUserId());
        GrowthReport report = reportMapper.selectOne(new LambdaQueryWrapper<GrowthReport>()
                .eq(GrowthReport::getAppointmentId, appointment.getId()));
        return new ViewModels.Appointment(
                appointment.getId(), appointment.getOrderId(), appointment.getTutorId(),
                tutorUser == null ? "陪伴师" : tutorUser.getDisplayName(),
                appointment.getStartAt(), appointment.getEndAt(), appointment.getStatus(),
                appointment.getCheckInAt(), appointment.getCheckOutAt(),
                appointment.getParentFeedback(), report
        );
    }
}

