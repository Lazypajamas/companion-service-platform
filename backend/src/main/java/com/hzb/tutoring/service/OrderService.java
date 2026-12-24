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
import java.util.Set;
import java.util.stream.Collectors;

@Service
public class OrderService {
    private final CompanionOrderMapper orderMapper;
    private final ChildProfileMapper childMapper;
    private final AppUserMapper userMapper;
    private final TutorProfileMapper tutorMapper;
    private final TutorCapabilityMapper capabilityMapper;
    private final ServiceApplicationMapper applicationMapper;
    private final LessonAppointmentMapper appointmentMapper;
    private final GrowthReportMapper reportMapper;
    private final GrowthPlanMapper planMapper;
    private final OrderEventMapper eventMapper;
    private final ProfileService profileService;
    private final NotificationService notificationService;

    public OrderService(
            CompanionOrderMapper orderMapper,
            ChildProfileMapper childMapper,
            AppUserMapper userMapper,
            TutorProfileMapper tutorMapper,
            TutorCapabilityMapper capabilityMapper,
            ServiceApplicationMapper applicationMapper,
            LessonAppointmentMapper appointmentMapper,
            GrowthReportMapper reportMapper,
            GrowthPlanMapper planMapper,
            OrderEventMapper eventMapper,
            ProfileService profileService,
            NotificationService notificationService
    ) {
        this.orderMapper = orderMapper;
        this.childMapper = childMapper;
        this.userMapper = userMapper;
        this.tutorMapper = tutorMapper;
        this.capabilityMapper = capabilityMapper;
        this.applicationMapper = applicationMapper;
        this.appointmentMapper = appointmentMapper;
        this.reportMapper = reportMapper;
        this.planMapper = planMapper;
        this.eventMapper = eventMapper;
        this.profileService = profileService;
        this.notificationService = notificationService;
    }

    @Transactional
    public ViewModels.OrderDetail create(Long parentId, Requests.CreateOrder request) {
        ChildProfile child = profileService.requireChild(parentId, request.childId());
        if (child.getGradeBand() != request.gradeBand()) {
            throw BusinessException.badRequest("订单年级必须与孩子档案年级一致");
        }
        if (request.serviceType() == Enums.ServiceType.SUBJECT
                && (request.subject() == null || request.subject().isBlank())) {
            throw BusinessException.badRequest("科目补课必须选择科目");
        }
        if (request.lessonMode() == Enums.LessonMode.OFFLINE
                && (request.address() == null || request.address().isBlank())) {
            throw BusinessException.badRequest("线下服务必须填写地址");
        }
        CompanionOrder order = new CompanionOrder();
        order.setParentId(parentId);
        order.setChildId(child.getId());
        order.setServiceType(request.serviceType());
        order.setSubject(request.serviceType() == Enums.ServiceType.SUBJECT ? request.subject().trim() : null);
        order.setGradeBand(request.gradeBand());
        order.setLessonMode(request.lessonMode());
        order.setGoal(request.goal().trim());
        order.setCurrentSituation(request.currentSituation());
        order.setScheduleText(request.scheduleText().trim());
        order.setAddress(request.address());
        order.setStatus(Enums.OrderStatus.SUBMITTED);
        order.setTotalSessions(request.totalSessions());
        order.setCompletedSessions(0);
        order.setCreatedAt(LocalDateTime.now());
        order.setUpdatedAt(LocalDateTime.now());
        orderMapper.insert(order);
        event(order.getId(), parentId, "SUBMIT_ORDER", "家长提交服务需求");
        notifyAdmins("新服务需求待审核", "家长提交了订单 #" + order.getId() + "，请审核并发布。", order.getId());
        return detail(order.getId(), Enums.Role.PARENT, parentId);
    }

    public List<ViewModels.OrderSummary> parentOrders(Long parentId) {
        return orderMapper.selectList(new LambdaQueryWrapper<CompanionOrder>()
                        .eq(CompanionOrder::getParentId, parentId)
                        .orderByDesc(CompanionOrder::getCreatedAt))
                .stream().map(this::summary).toList();
    }

    public List<ViewModels.OrderSummary> tutorActiveOrders(Long userId) {
        TutorProfile tutor = profileService.requireTutorByUser(userId);
        return orderMapper.selectList(new LambdaQueryWrapper<CompanionOrder>()
                        .eq(CompanionOrder::getTutorId, tutor.getId())
                        .in(CompanionOrder::getStatus,
                                Enums.OrderStatus.ACTIVE, Enums.OrderStatus.COMPLETED, Enums.OrderStatus.CANCELLED)
                        .orderByDesc(CompanionOrder::getSelectedAt))
                .stream().map(this::summary).toList();
    }

    public List<ViewModels.OrderSummary> tutorAvailableOrders(Long userId) {
        TutorProfile tutor = profileService.requireApprovedTutorByUser(userId);
        List<TutorCapability> capabilities = capabilityMapper.selectList(
                new LambdaQueryWrapper<TutorCapability>().eq(TutorCapability::getTutorId, tutor.getId())
        );
        List<CompanionOrder> orders = orderMapper.selectList(new LambdaQueryWrapper<CompanionOrder>()
                .eq(CompanionOrder::getStatus, Enums.OrderStatus.RECRUITING)
                .orderByDesc(CompanionOrder::getPublishedAt));
        Set<Long> appliedOrderIds = applicationMapper.selectList(new LambdaQueryWrapper<ServiceApplication>()
                        .eq(ServiceApplication::getTutorId, tutor.getId()))
                .stream().map(ServiceApplication::getOrderId).collect(Collectors.toSet());
        return orders.stream()
                .filter(order -> !appliedOrderIds.contains(order.getId()))
                .filter(order -> matches(order, capabilities))
                .map(this::summary)
                .toList();
    }

    public List<ViewModels.Application> tutorApplications(Long userId) {
        TutorProfile tutor = profileService.requireTutorByUser(userId);
        return applicationMapper.selectList(new LambdaQueryWrapper<ServiceApplication>()
                        .eq(ServiceApplication::getTutorId, tutor.getId())
                        .orderByDesc(ServiceApplication::getAppliedAt))
                .stream().map(this::applicationView).toList();
    }

    @Transactional
    public void apply(Long userId, Long orderId, Requests.Apply request) {
        TutorProfile tutor = profileService.requireApprovedTutorByUser(userId);
        CompanionOrder order = requireOrder(orderId);
        if (order.getStatus() != Enums.OrderStatus.RECRUITING) {
            throw BusinessException.conflict("该订单当前不接受报名");
        }
        List<TutorCapability> capabilities = capabilityMapper.selectList(
                new LambdaQueryWrapper<TutorCapability>().eq(TutorCapability::getTutorId, tutor.getId())
        );
        if (!matches(order, capabilities)) {
            throw BusinessException.forbidden("你的服务能力与订单要求不匹配");
        }
        long duplicate = applicationMapper.selectCount(new LambdaQueryWrapper<ServiceApplication>()
                .eq(ServiceApplication::getOrderId, orderId)
                .eq(ServiceApplication::getTutorId, tutor.getId()));
        if (duplicate > 0) throw BusinessException.conflict("你已经报名过该订单");
        ServiceApplication application = new ServiceApplication();
        application.setOrderId(orderId);
        application.setTutorId(tutor.getId());
        application.setMessage(request.message().trim());
        application.setStatus(Enums.ApplicationStatus.APPLIED);
        application.setAppliedAt(LocalDateTime.now());
        application.setUpdatedAt(LocalDateTime.now());
        applicationMapper.insert(application);
        event(orderId, userId, "APPLY_ORDER", "陪伴师提交报名意向");
        notifyAdmins("陪伴师报名新订单", userMapper.selectById(userId).getDisplayName()
                + " 报名了订单 #" + orderId + "。", orderId);
    }

    @Transactional
    public void publish(Long adminId, Long orderId) {
        CompanionOrder order = requireOrder(orderId);
        if (order.getStatus() != Enums.OrderStatus.SUBMITTED) {
            throw BusinessException.conflict("只有待审核订单可以发布");
        }
        order.setStatus(Enums.OrderStatus.RECRUITING);
        order.setPublishedAt(LocalDateTime.now());
        order.setUpdatedAt(LocalDateTime.now());
        orderMapper.updateById(order);
        event(orderId, adminId, "PUBLISH_ORDER", "管理员将订单发布给陪伴师");

        notificationService.send(order.getParentId(), "订单已发布",
                "订单 #" + orderId + " 已发布，正在邀请合适的陪伴师报名。", "ORDER", orderId);

        for (TutorProfile tutor : approvedTutors()) {
            List<TutorCapability> capabilities = capabilityMapper.selectList(
                    new LambdaQueryWrapper<TutorCapability>().eq(TutorCapability::getTutorId, tutor.getId())
            );
            if (matches(order, capabilities)) {
                notificationService.send(tutor.getUserId(), "发现新的陪伴订单",
                        "订单 #" + orderId + " 与你填写的能力匹配，可以查看并报名。", "ORDER", orderId);
            }
        }
    }

    @Transactional
    public void shortlist(Long adminId, Long orderId, Requests.Shortlist request) {
        CompanionOrder order = requireOrder(orderId);
        if (order.getStatus() != Enums.OrderStatus.RECRUITING) {
            throw BusinessException.conflict("当前订单不能进行候选人筛选");
        }
        List<ServiceApplication> selected = applicationMapper.selectBatchIds(request.applicationIds());
        if (selected.isEmpty() || selected.stream().anyMatch(a -> !a.getOrderId().equals(orderId))) {
            throw BusinessException.badRequest("入围候选人数据不合法");
        }
        Set<Long> selectedIds = selected.stream().map(ServiceApplication::getId).collect(Collectors.toSet());
        List<ServiceApplication> all = applicationMapper.selectList(
                new LambdaQueryWrapper<ServiceApplication>().eq(ServiceApplication::getOrderId, orderId)
        );
        for (ServiceApplication application : all) {
            if (selectedIds.contains(application.getId())
                    && application.getStatus() != Enums.ApplicationStatus.SELECTED) {
                application.setStatus(Enums.ApplicationStatus.SHORTLISTED);
                application.setUpdatedAt(LocalDateTime.now());
                applicationMapper.updateById(application);
            }
        }
        event(orderId, adminId, "PUSH_CANDIDATE_TO_PARENT", "管理员向家长推送候选陪伴师");
        notificationService.send(order.getParentId(), "候选陪伴师已送达",
                "订单 #" + orderId + " 已有 " + selected.size() + " 位候选陪伴师，请查看并选择。", "ORDER", orderId);
        for (ServiceApplication application : selected) {
            TutorProfile tutor = tutorMapper.selectById(application.getTutorId());
            notificationService.send(tutor.getUserId(), "你已进入候选名单",
                    "订单 #" + orderId + " 已提交家长选择，请等待结果。", "ORDER", orderId);
        }
    }

    @Transactional
    public ViewModels.OrderDetail selectTutor(Long parentId, Long orderId, Requests.SelectTutor request) {
        CompanionOrder order = requireOwnedOrder(parentId, orderId);
        if (order.getStatus() != Enums.OrderStatus.RECRUITING
                && order.getStatus() != Enums.OrderStatus.PARENT_SELECTING) {
            throw BusinessException.conflict("该订单当前不能选择陪伴师");
        }
        ServiceApplication selected = applicationMapper.selectById(request.applicationId());
        if (selected == null || !selected.getOrderId().equals(orderId)
                || selected.getStatus() != Enums.ApplicationStatus.SHORTLISTED) {
            throw BusinessException.badRequest("候选陪伴师不存在或已失效");
        }
        List<ServiceApplication> all = applicationMapper.selectList(
                new LambdaQueryWrapper<ServiceApplication>().eq(ServiceApplication::getOrderId, orderId)
        );
        for (ServiceApplication app : all) {
            app.setStatus(app.getId().equals(selected.getId())
                    ? Enums.ApplicationStatus.SELECTED : Enums.ApplicationStatus.REJECTED_BY_PARENT);
            app.setUpdatedAt(LocalDateTime.now());
            applicationMapper.updateById(app);
        }
        order.setTutorId(selected.getTutorId());
        order.setStatus(Enums.OrderStatus.ACTIVE);
        order.setSelectedAt(LocalDateTime.now());
        order.setUpdatedAt(LocalDateTime.now());
        orderMapper.updateById(order);
        event(orderId, parentId, "SELECT_TUTOR", "家长确认了陪伴师");
        TutorProfile selectedTutor = tutorMapper.selectById(selected.getTutorId());
        notificationService.send(selectedTutor.getUserId(), "陪伴订单匹配成功",
                "家长已选择你为订单 #" + orderId + " 的陪伴师，请查看服务安排。", "ORDER", orderId);
        notifyAdmins("陪伴订单匹配成功", "订单 #" + orderId + " 已由家长选择陪伴师，请建立双方联系。", orderId);
        for (ServiceApplication app : all) {
            if (!app.getId().equals(selected.getId())) {
                TutorProfile tutor = tutorMapper.selectById(app.getTutorId());
                notificationService.send(tutor.getUserId(), "订单匹配结果",
                        "订单 #" + orderId + " 已由家长选择其他陪伴师。", "ORDER", orderId);
            }
        }
        return detail(orderId, Enums.Role.PARENT, parentId);
    }

    public ViewModels.OrderDetail detail(Long orderId, Enums.Role role, Long userId) {
        CompanionOrder order = requireOrder(orderId);
        TutorProfile viewerTutor = role == Enums.Role.TUTOR ? profileService.requireTutorByUser(userId) : null;
        if (role == Enums.Role.PARENT && !order.getParentId().equals(userId)) {
            throw BusinessException.notFound("订单不存在");
        }
        if (role == Enums.Role.TUTOR) {
            boolean assigned = Objects.equals(order.getTutorId(), viewerTutor.getId());
            boolean applied = applicationMapper.selectCount(new LambdaQueryWrapper<ServiceApplication>()
                    .eq(ServiceApplication::getOrderId, orderId)
                    .eq(ServiceApplication::getTutorId, viewerTutor.getId())) > 0;
            boolean canApply = order.getStatus() == Enums.OrderStatus.RECRUITING
                    && matches(order, capabilityMapper.selectList(new LambdaQueryWrapper<TutorCapability>()
                    .eq(TutorCapability::getTutorId, viewerTutor.getId())));
            if (!assigned && !applied && !canApply) throw BusinessException.forbidden("无权查看该订单");
        }

        List<ServiceApplication> apps;
        if (role == Enums.Role.PARENT) {
            apps = applicationMapper.selectList(new LambdaQueryWrapper<ServiceApplication>()
                    .eq(ServiceApplication::getOrderId, orderId)
                    .eq(ServiceApplication::getStatus, Enums.ApplicationStatus.SHORTLISTED));
        } else if (role == Enums.Role.ADMIN) {
            apps = applicationMapper.selectList(new LambdaQueryWrapper<ServiceApplication>()
                    .eq(ServiceApplication::getOrderId, orderId)
                    .orderByAsc(ServiceApplication::getAppliedAt));
        } else {
            apps = applicationMapper.selectList(new LambdaQueryWrapper<ServiceApplication>()
                    .eq(ServiceApplication::getOrderId, orderId)
                    .eq(ServiceApplication::getTutorId, viewerTutor.getId()));
        }
        List<ViewModels.Application> applications = apps.stream().map(this::applicationView).toList();

        boolean assignedTutor = role == Enums.Role.TUTOR
                && Objects.equals(order.getTutorId(), viewerTutor.getId())
                && order.getStatus() != Enums.OrderStatus.RECRUITING;
        List<ViewModels.Appointment> appointments = (role == Enums.Role.PARENT || role == Enums.Role.ADMIN || assignedTutor)
                ? appointmentMapper.selectList(new LambdaQueryWrapper<LessonAppointment>()
                        .eq(LessonAppointment::getOrderId, orderId)
                        .orderByAsc(LessonAppointment::getStartAt))
                    .stream().map(this::appointmentView).toList()
                : List.of();
        GrowthPlan plan = (role == Enums.Role.PARENT || role == Enums.Role.ADMIN || assignedTutor)
                ? planMapper.selectOne(new LambdaQueryWrapper<GrowthPlan>().eq(GrowthPlan::getOrderId, orderId))
                : null;
        String address = role == Enums.Role.ADMIN || role == Enums.Role.PARENT || assignedTutor
                ? order.getAddress() : null;
        return new ViewModels.OrderDetail(
                summary(order), order.getGoal(), order.getCurrentSituation(), address,
                role == Enums.Role.PARENT ? null : order.getReviewNote(), applications, appointments, plan
        );
    }

    public List<ViewModels.OrderSummary> adminOrders(Enums.OrderStatus status) {
        LambdaQueryWrapper<CompanionOrder> query = new LambdaQueryWrapper<CompanionOrder>()
                .orderByDesc(CompanionOrder::getCreatedAt);
        if (status != null) query.eq(CompanionOrder::getStatus, status);
        return orderMapper.selectList(query).stream().map(this::summary).toList();
    }

    @Transactional
    public void cancelOrder(
            Long userId,
            Enums.Role actorRole,
            Long orderId,
            Requests.CancelOrder request
    ) {
        CompanionOrder order = requireOrder(orderId);
        if (actorRole == Enums.Role.PARENT) {
            if (!order.getParentId().equals(userId)) throw BusinessException.notFound("订单不存在");
            if (order.getStatus() == Enums.OrderStatus.ACTIVE || order.getStatus() == Enums.OrderStatus.COMPLETED) {
                throw BusinessException.conflict("已开始服务的订单请按服务记录申请取消");
            }
        } else if (actorRole == Enums.Role.ADMIN) {
            if (order.getStatus() == Enums.OrderStatus.COMPLETED || order.getStatus() == Enums.OrderStatus.CANCELLED) {
                throw BusinessException.conflict("当前订单不能取消");
            }
        } else {
            throw BusinessException.forbidden("当前角色不能取消订单");
        }
        long inProgress = appointmentMapper.selectCount(new LambdaQueryWrapper<LessonAppointment>()
                .eq(LessonAppointment::getOrderId, orderId)
                .eq(LessonAppointment::getStatus, Enums.AppointmentStatus.IN_PROGRESS));
        if (inProgress > 0) {
            throw BusinessException.conflict("有服务正在执行中，不能取消整个订单");
        }
        appointmentMapper.update(null, new LambdaUpdateWrapper<LessonAppointment>()
                .eq(LessonAppointment::getOrderId, orderId)
                .in(LessonAppointment::getStatus, Enums.AppointmentStatus.SCHEDULED,
                        Enums.AppointmentStatus.CANCEL_REVIEW)
                .set(LessonAppointment::getStatus, Enums.AppointmentStatus.CANCELLED)
                .set(LessonAppointment::getCancellationReason, "订单取消：" + request.reason().trim()));
        order.setStatus(Enums.OrderStatus.CANCELLED);
        order.setReviewNote(request.reason().trim());
        order.setUpdatedAt(LocalDateTime.now());
        orderMapper.updateById(order);
        event(orderId, userId, "CANCEL_ORDER", request.reason().trim());
        notificationService.send(order.getParentId(), "服务订单已取消",
                "订单 #" + orderId + " 已取消。原因：" + request.reason().trim(), "ORDER", orderId);
        if (order.getTutorId() != null) {
            TutorProfile tutor = tutorMapper.selectById(order.getTutorId());
            if (tutor != null) {
                notificationService.send(tutor.getUserId(), "服务订单已取消",
                        "订单 #" + orderId + " 已取消。原因：" + request.reason().trim(), "ORDER", orderId);
            }
        }
    }

    public List<ViewModels.User> admins() {
        return userMapper.selectList(new LambdaQueryWrapper<AppUser>().eq(AppUser::getRole, Enums.Role.ADMIN))
                .stream().map(u -> new ViewModels.User(u.getId(), u.getUsername(), u.getDisplayName(), u.getRole())).toList();
    }

    public CompanionOrder requireOrder(Long orderId) {
        CompanionOrder order = orderMapper.selectById(orderId);
        if (order == null) throw BusinessException.notFound("订单不存在");
        return order;
    }

    private CompanionOrder requireOwnedOrder(Long parentId, Long orderId) {
        CompanionOrder order = requireOrder(orderId);
        if (!order.getParentId().equals(parentId)) throw BusinessException.notFound("订单不存在");
        return order;
    }

    private List<TutorProfile> approvedTutors() {
        return tutorMapper.selectList(new LambdaQueryWrapper<TutorProfile>()
                .eq(TutorProfile::getApprovalStatus, Enums.ApprovalStatus.APPROVED));
    }

    private boolean matches(CompanionOrder order, List<TutorCapability> capabilities) {
        return capabilities.stream().anyMatch(cap ->
                cap.getServiceType() == order.getServiceType()
                        && cap.getGradeBand() == order.getGradeBand()
                        && cap.getLessonMode() == order.getLessonMode()
                        && (order.getServiceType() == Enums.ServiceType.COMPANION
                        || (cap.getSubject() != null && cap.getSubject().equalsIgnoreCase(order.getSubject())))
        );
    }

    private ViewModels.OrderSummary summary(CompanionOrder order) {
        ChildProfile child = childMapper.selectById(order.getChildId());
        AppUser parent = userMapper.selectById(order.getParentId());
        String tutorName = order.getTutorId() == null ? null : tutorName(order.getTutorId());
        return new ViewModels.OrderSummary(
                order.getId(),
                child == null ? "孩子档案" : child.getName(),
                parent == null ? "家长" : parent.getDisplayName(),
                tutorName,
                order.getServiceType(), order.getSubject(), order.getGradeBand(), order.getLessonMode(),
                order.getStatus(), order.getTotalSessions(), order.getCompletedSessions(),
                order.getCreatedAt(), order.getScheduleText()
        );
    }

    private ViewModels.Application applicationView(ServiceApplication application) {
        TutorProfile tutor = tutorMapper.selectById(application.getTutorId());
        AppUser user = tutor == null ? null : userMapper.selectById(tutor.getUserId());
        return new ViewModels.Application(
                application.getId(), application.getOrderId(), application.getTutorId(),
                user == null ? "陪伴师" : user.getDisplayName(),
                tutor == null ? "" : tutor.getEducation(),
                tutor == null ? null : tutor.getAvatarUrl(),
                application.getMessage(), application.getStatus(), application.getAppliedAt()
        );
    }

    private ViewModels.Appointment appointmentView(LessonAppointment appointment) {
        GrowthReport report = reportMapper.selectOne(new LambdaQueryWrapper<GrowthReport>()
                .eq(GrowthReport::getAppointmentId, appointment.getId()));
        return new ViewModels.Appointment(
                appointment.getId(), appointment.getOrderId(), appointment.getTutorId(),
                tutorName(appointment.getTutorId()), appointment.getStartAt(), appointment.getEndAt(),
                appointment.getStatus(), appointment.getCheckInAt(), appointment.getCheckOutAt(),
                appointment.getParentFeedback(), appointment.getCancellationReason(),
                appointment.getAdminResolution(), report
        );
    }

    private String tutorName(Long tutorId) {
        TutorProfile tutor = tutorMapper.selectById(tutorId);
        if (tutor == null) return "陪伴师";
        AppUser user = userMapper.selectById(tutor.getUserId());
        return user == null ? "陪伴师" : user.getDisplayName();
    }

    private void notifyAdmins(String title, String content, Long orderId) {
        for (AppUser admin : userMapper.selectList(new LambdaQueryWrapper<AppUser>()
                .eq(AppUser::getRole, Enums.Role.ADMIN))) {
            notificationService.send(admin.getId(), title, content, "ORDER", orderId);
        }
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
}

