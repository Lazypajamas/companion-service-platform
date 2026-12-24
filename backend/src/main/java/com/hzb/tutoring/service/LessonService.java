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
import java.time.LocalDate;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Objects;
import java.util.Set;

@Service
public class LessonService {
    private final CompanionOrderMapper orderMapper;
    private final LessonAppointmentMapper appointmentMapper;
    private final GrowthPlanMapper planMapper;
    private final GrowthReportMapper reportMapper;
    private final TutorProfileMapper tutorMapper;
    private final AppUserMapper userMapper;
    private final OrderEventMapper eventMapper;
    private final ChildProfileMapper childMapper;
    private final ProfileService profileService;
    private final NotificationService notificationService;

    public LessonService(
            CompanionOrderMapper orderMapper,
            LessonAppointmentMapper appointmentMapper,
            GrowthPlanMapper planMapper,
            GrowthReportMapper reportMapper,
            TutorProfileMapper tutorMapper,
            AppUserMapper userMapper,
            OrderEventMapper eventMapper,
            ChildProfileMapper childMapper,
            ProfileService profileService,
            NotificationService notificationService
    ) {
        this.orderMapper = orderMapper;
        this.appointmentMapper = appointmentMapper;
        this.planMapper = planMapper;
        this.reportMapper = reportMapper;
        this.tutorMapper = tutorMapper;
        this.userMapper = userMapper;
        this.eventMapper = eventMapper;
        this.childMapper = childMapper;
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
    public ViewModels.BatchAppointmentResult createAppointments(
            Long adminId,
            Long orderId,
            Requests.BatchAppointment request
    ) {
        CompanionOrder order = requireOrder(orderId);
        if (order.getStatus() != Enums.OrderStatus.ACTIVE) {
            throw BusinessException.conflict("只有进行中的订单可以安排服务");
        }
        if (request.endDate().isBefore(request.startDate())) {
            throw BusinessException.badRequest("结束日期不能早于开始日期");
        }
        long rangeDays = ChronoUnit.DAYS.between(request.startDate(), request.endDate()) + 1;
        if (rangeDays > 366) throw BusinessException.badRequest("单次批量排课范围不能超过一年");
        if (!request.endTime().isAfter(request.startTime())) {
            throw BusinessException.badRequest("每天结束时间必须晚于开始时间");
        }
        Set<Integer> weekdays = new HashSet<>(request.weekdays());
        List<LocalDate> dates = new ArrayList<>();
        for (LocalDate date = request.startDate(); !date.isAfter(request.endDate()); date = date.plusDays(1)) {
            if (weekdays.contains(date.getDayOfWeek().getValue())) dates.add(date);
        }
        if (dates.isEmpty()) throw BusinessException.badRequest("所选日期范围内没有符合星期条件的服务日期");

        long planned = appointmentMapper.selectCount(new LambdaQueryWrapper<LessonAppointment>()
                .eq(LessonAppointment::getOrderId, orderId)
                .in(LessonAppointment::getStatus,
                        Enums.AppointmentStatus.SCHEDULED, Enums.AppointmentStatus.IN_PROGRESS));
        long remaining = order.getTotalSessions() - order.getCompletedSessions() - planned;
        if (dates.size() > remaining) {
            throw BusinessException.conflict("订单剩余可安排 " + Math.max(remaining, 0)
                    + " 次，本次选择了 " + dates.size() + " 个服务日期");
        }

        List<LessonAppointment> existing = appointmentMapper.selectList(new LambdaQueryWrapper<LessonAppointment>()
                .eq(LessonAppointment::getTutorId, order.getTutorId())
                .in(LessonAppointment::getStatus,
                        Enums.AppointmentStatus.SCHEDULED, Enums.AppointmentStatus.IN_PROGRESS));
        LocalDateTime now = LocalDateTime.now();
        for (LocalDate date : dates) {
            LocalDateTime start = date.atTime(request.startTime());
            LocalDateTime end = date.atTime(request.endTime());
            boolean conflict = existing.stream().anyMatch(item ->
                    item.getStartAt().isBefore(end) && item.getEndAt().isAfter(start));
            if (conflict) {
                throw BusinessException.conflict(date + " " + request.startTime() + "-" + request.endTime()
                        + " 与该老师已有服务冲突");
            }
        }

        List<ViewModels.Appointment> created = new ArrayList<>();
        for (LocalDate date : dates) {
            LessonAppointment appointment = new LessonAppointment();
            appointment.setOrderId(orderId);
            appointment.setTutorId(order.getTutorId());
            appointment.setStartAt(date.atTime(request.startTime()));
            appointment.setEndAt(date.atTime(request.endTime()));
            appointment.setStatus(Enums.AppointmentStatus.SCHEDULED);
            appointment.setCreatedAt(now);
            appointmentMapper.insert(appointment);
            created.add(view(appointment));
        }
        TutorProfile tutor = tutorMapper.selectById(order.getTutorId());
        if (tutor != null) {
            notificationService.send(tutor.getUserId(), "新增批量服务安排",
                    "订单 #" + orderId + " 已一次性安排 " + created.size() + " 次服务，请查看服务计划。",
                    "ORDER", orderId);
        }
        notificationService.send(order.getParentId(), "服务时间已批量安排",
                "订单 #" + orderId + " 已安排 " + created.size() + " 次服务。", "ORDER", orderId);
        return new ViewModels.BatchAppointmentResult(created.size(), created);
    }

    @Transactional
    public ViewModels.Appointment checkIn(Long userId, Long appointmentId) {
        TutorProfile tutor = profileService.requireApprovedTutorByUser(userId);
        LessonAppointment appointment = requireTutorAppointment(tutor.getId(), appointmentId);
        CompanionOrder order = requireOrder(appointment.getOrderId());
        if (order.getStatus() != Enums.OrderStatus.ACTIVE) {
            throw BusinessException.conflict("订单当前不是服务中状态，不能打卡");
        }
        if (appointment.getStatus() != Enums.AppointmentStatus.SCHEDULED) {
            throw BusinessException.conflict("当前服务不能开始打卡");
        }
        LocalDateTime now = LocalDateTime.now();
        if (now.isBefore(appointment.getStartAt().minusMinutes(30))) {
            throw BusinessException.conflict("尚未到打卡时间，最早可在计划开始前 30 分钟打卡");
        }
        if (now.isAfter(appointment.getEndAt().plusMinutes(30))) {
            throw BusinessException.conflict("服务已超时，请等待管理员处理");
        }
        int updated = appointmentMapper.update(null, new LambdaUpdateWrapper<LessonAppointment>()
                .eq(LessonAppointment::getId, appointmentId)
                .eq(LessonAppointment::getStatus, Enums.AppointmentStatus.SCHEDULED)
                .set(LessonAppointment::getStatus, Enums.AppointmentStatus.IN_PROGRESS)
                .set(LessonAppointment::getCheckInAt, now));
        if (updated == 0) throw BusinessException.conflict("打卡状态已发生变化，请刷新");
        appointment = appointmentMapper.selectById(appointmentId);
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
        CompanionOrder order = requireOrder(appointment.getOrderId());
        if (order.getStatus() != Enums.OrderStatus.ACTIVE) {
            throw BusinessException.conflict("订单当前不是服务中状态，不能结束打卡");
        }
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
    public ViewModels.Appointment requestCancellation(
            Long userId,
            Enums.Role actorRole,
            Long appointmentId,
            Requests.Cancellation request
    ) {
        LessonAppointment appointment = appointmentMapper.selectById(appointmentId);
        if (appointment == null) throw BusinessException.notFound("服务记录不存在");
        CompanionOrder order = requireOrder(appointment.getOrderId());
        if (actorRole != Enums.Role.TUTOR) {
            throw BusinessException.forbidden("只有陪伴师可以发起取消申请");
        }
        TutorProfile tutor = profileService.requireTutorByUser(userId);
        if (!appointment.getTutorId().equals(tutor.getId())) {
            throw BusinessException.notFound("服务记录不存在");
        }
        if (appointment.getStatus() != Enums.AppointmentStatus.SCHEDULED) {
            throw BusinessException.conflict("当前服务状态不能申请取消");
        }
        appointment.setCancellationReason(request.reason().trim());
        appointment.setStatus(Enums.AppointmentStatus.CANCEL_REVIEW);
        appointmentMapper.updateById(appointment);
        event(order.getId(), userId, "REQUEST_CANCEL_REVIEW", request.reason().trim());

        String actorName = userMapper.selectById(userId).getDisplayName();
        notificationService.send(order.getParentId(), "陪伴师申请取消服务",
                actorName + " 申请取消订单 #" + order.getId() + " 的一次服务，等待管理员处理。",
                "ORDER", order.getId());
        notifyAdmins("陪伴师取消申请待处理", "订单 #" + order.getId()
                + " 有一次服务取消申请：" + request.reason().trim(), order.getId());
        return view(appointment);
    }

    @Transactional
    public ViewModels.Appointment resolveCancellation(
            Long adminId,
            Long appointmentId,
            Requests.ResolveCancellation request
    ) {
        LessonAppointment appointment = appointmentMapper.selectById(appointmentId);
        if (appointment == null) throw BusinessException.notFound("服务记录不存在");
        if (appointment.getStatus() != Enums.AppointmentStatus.CANCEL_REVIEW) {
            throw BusinessException.conflict("该服务没有待处理的取消申请");
        }
        CompanionOrder order = requireOrder(appointment.getOrderId());
        if (!"CANCEL".equals(request.action())) {
            throw BusinessException.badRequest("取消申请只能按不扣次取消处理");
        }
        appointment.setStatus(Enums.AppointmentStatus.CANCELLED);
        appointment.setAdminResolution(request.note() == null ? "" : request.note().trim());
        appointmentMapper.updateById(appointment);
        event(order.getId(), adminId, "ADMIN_APPROVE_CANCEL", appointment.getAdminResolution());
        notificationService.send(order.getParentId(), "取消申请已处理",
                "订单 #" + order.getId() + " 的取消申请已通过，本次不计服务次数。", "ORDER", order.getId());
        TutorProfile tutor = tutorMapper.selectById(order.getTutorId());
        if (tutor != null) {
            notificationService.send(tutor.getUserId(), "取消申请已处理",
                    "订单 #" + order.getId() + " 的取消申请已通过，本次不计服务次数。", "ORDER", order.getId());
        }
        return view(appointment);
    }

    @Transactional
    public ViewModels.Appointment adminCancelAppointment(
            Long adminId,
            Long appointmentId,
            Requests.Cancellation request
    ) {
        LessonAppointment appointment = appointmentMapper.selectById(appointmentId);
        if (appointment == null) throw BusinessException.notFound("服务记录不存在");
        if (appointment.getStatus() != Enums.AppointmentStatus.SCHEDULED
                && appointment.getStatus() != Enums.AppointmentStatus.CANCEL_REVIEW) {
            throw BusinessException.conflict("当前服务不能由管理员直接取消");
        }
        CompanionOrder order = requireOrder(appointment.getOrderId());
        appointment.setStatus(Enums.AppointmentStatus.CANCELLED);
        appointment.setCancellationReason(request.reason().trim());
        appointment.setAdminResolution("管理员取消，本次不计服务次数");
        appointmentMapper.updateById(appointment);
        event(order.getId(), adminId, "ADMIN_CANCEL_APPOINTMENT", request.reason().trim());
        notificationService.send(order.getParentId(), "服务已由管理员取消",
                "订单 #" + order.getId() + " 的一次服务已取消，本次不计服务次数。", "ORDER", order.getId());
        TutorProfile tutor = tutorMapper.selectById(order.getTutorId());
        if (tutor != null) {
            notificationService.send(tutor.getUserId(), "服务已由管理员取消",
                    "订单 #" + order.getId() + " 的一次服务已取消。", "ORDER", order.getId());
        }
        return view(appointment);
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

    public List<ViewModels.CancelReview> cancelReviews() {
        return appointmentMapper.selectList(new LambdaQueryWrapper<LessonAppointment>()
                        .eq(LessonAppointment::getStatus, Enums.AppointmentStatus.CANCEL_REVIEW)
                        .orderByAsc(LessonAppointment::getStartAt))
                .stream()
                .map(appointment -> {
                    CompanionOrder order = orderMapper.selectById(appointment.getOrderId());
                    ChildProfile child = order == null ? null : childMapper.selectById(order.getChildId());
                    TutorProfile tutor = tutorMapper.selectById(appointment.getTutorId());
                    AppUser tutorUser = tutor == null ? null : userMapper.selectById(tutor.getUserId());
                    return new ViewModels.CancelReview(
                            appointment.getId(), appointment.getOrderId(),
                            child == null ? "孩子档案" : child.getName(),
                            tutorUser == null ? "陪伴师" : tutorUser.getDisplayName(),
                            appointment.getStartAt(), appointment.getEndAt(), appointment.getCancellationReason()
                    );
                })
                .toList();
    }

    public List<ViewModels.CompletedService> completedServices(Long userId) {
        TutorProfile tutor = profileService.requireTutorByUser(userId);
        return appointmentMapper.selectList(new LambdaQueryWrapper<LessonAppointment>()
                        .eq(LessonAppointment::getTutorId, tutor.getId())
                        .eq(LessonAppointment::getStatus, Enums.AppointmentStatus.COMPLETED)
                        .orderByDesc(LessonAppointment::getStartAt))
                .stream()
                .map(appointment -> {
                    CompanionOrder order = orderMapper.selectById(appointment.getOrderId());
                    ChildProfile child = order == null ? null : childMapper.selectById(order.getChildId());
                    AppUser parent = order == null ? null : userMapper.selectById(order.getParentId());
                    GrowthReport report = reportMapper.selectOne(new LambdaQueryWrapper<GrowthReport>()
                            .eq(GrowthReport::getAppointmentId, appointment.getId()));
                    return new ViewModels.CompletedService(
                            appointment.getId(), appointment.getOrderId(),
                            child == null ? "孩子档案" : child.getName(),
                            parent == null ? "家长" : parent.getDisplayName(),
                            order == null ? Enums.ServiceType.COMPANION : order.getServiceType(),
                            order == null ? null : order.getSubject(),
                            order == null ? Enums.GradeBand.JUNIOR : order.getGradeBand(),
                            order == null ? Enums.LessonMode.OFFLINE : order.getLessonMode(),
                            order == null ? null : order.getAddress(),
                            appointment.getStartAt(), appointment.getEndAt(),
                            appointment.getCheckInAt(), appointment.getCheckOutAt(),
                            report == null ? null : report.getStudyCompletion(),
                            appointment.getParentFeedback()
                    );
                })
                .toList();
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
                appointment.getCheckInAt(), appointment.getCheckOutAt(), appointment.getParentFeedback(),
                appointment.getCancellationReason(), appointment.getAdminResolution(), report
        );
    }

    private void event(Long orderId, Long actorId, String action, String note) {
        OrderEvent event = new OrderEvent();
        event.setOrderId(orderId);
        event.setActorId(actorId);
        event.setAction(action);
        event.setNote(note);
        event.setCreatedAt(LocalDateTime.now());
        eventMapper.insert(event);
    }

    private void notifyAdmins(String title, String content, Long orderId) {
        for (AppUser admin : userMapper.selectList(new LambdaQueryWrapper<AppUser>()
                .eq(AppUser::getRole, Enums.Role.ADMIN))) {
            notificationService.send(admin.getId(), title, content, "ORDER", orderId);
        }
    }

    private void notifyCounterpart(CompanionOrder order, Long actorId, String title, String content) {
        if (!order.getParentId().equals(actorId)) {
            notificationService.send(order.getParentId(), title, content, "ORDER", order.getId());
        }
        TutorProfile tutor = tutorMapper.selectById(order.getTutorId());
        if (tutor != null && !tutor.getUserId().equals(actorId)) {
            notificationService.send(tutor.getUserId(), title, content, "ORDER", order.getId());
        }
    }
}

