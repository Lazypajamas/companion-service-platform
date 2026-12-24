package com.hzb.tutoring.service;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.hzb.tutoring.common.BusinessException;
import com.hzb.tutoring.domain.*;
import com.hzb.tutoring.dto.Requests;
import com.hzb.tutoring.dto.ViewModels;
import com.hzb.tutoring.mapper.*;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.List;

@Service
public class ProfileService {
    private final AppUserMapper userMapper;
    private final ChildProfileMapper childMapper;
    private final TutorProfileMapper tutorMapper;
    private final TutorCapabilityMapper capabilityMapper;
    private final CompanionOrderMapper orderMapper;
    private final NotificationService notificationService;

    public ProfileService(
            AppUserMapper userMapper,
            ChildProfileMapper childMapper,
            TutorProfileMapper tutorMapper,
            TutorCapabilityMapper capabilityMapper,
            CompanionOrderMapper orderMapper,
            NotificationService notificationService
    ) {
        this.userMapper = userMapper;
        this.childMapper = childMapper;
        this.tutorMapper = tutorMapper;
        this.capabilityMapper = capabilityMapper;
        this.orderMapper = orderMapper;
        this.notificationService = notificationService;
    }

    public List<ViewModels.Child> children(Long parentId) {
        return childMapper.selectList(new LambdaQueryWrapper<ChildProfile>()
                        .eq(ChildProfile::getParentId, parentId)
                        .orderByDesc(ChildProfile::getCreatedAt))
                .stream().map(this::childView).toList();
    }

    public ViewModels.Child createChild(Long parentId, Requests.Child request) {
        ChildProfile child = new ChildProfile();
        child.setParentId(parentId);
        child.setName(request.name().trim());
        child.setGradeBand(request.gradeBand());
        child.setNotes(request.notes());
        child.setCreatedAt(LocalDateTime.now());
        childMapper.insert(child);
        return childView(child);
    }

    public ViewModels.Child updateChild(Long parentId, Long childId, Requests.Child request) {
        ChildProfile child = requireChild(parentId, childId);
        child.setName(request.name().trim());
        child.setGradeBand(request.gradeBand());
        child.setNotes(request.notes());
        childMapper.updateById(child);
        return childView(child);
    }

    public void deleteChild(Long parentId, Long childId) {
        requireChild(parentId, childId);
        long used = orderMapper.selectCount(new LambdaQueryWrapper<CompanionOrder>()
                .eq(CompanionOrder::getChildId, childId));
        if (used > 0) throw BusinessException.conflict("孩子档案已有服务订单，不能删除");
        childMapper.deleteById(childId);
    }

    public ViewModels.TutorProfile tutorProfileByUser(Long userId) {
        TutorProfile profile = tutorMapper.selectOne(new LambdaQueryWrapper<TutorProfile>()
                .eq(TutorProfile::getUserId, userId));
        if (profile == null) throw BusinessException.notFound("陪伴师资料不存在");
        return tutorProfileView(profile);
    }

    public TutorProfile requireTutorByUser(Long userId) {
        TutorProfile profile = tutorMapper.selectOne(new LambdaQueryWrapper<TutorProfile>()
                .eq(TutorProfile::getUserId, userId));
        if (profile == null) throw BusinessException.notFound("陪伴师资料不存在");
        return profile;
    }

    public TutorProfile requireApprovedTutorByUser(Long userId) {
        TutorProfile profile = requireTutorByUser(userId);
        if (profile.getApprovalStatus() != Enums.ApprovalStatus.APPROVED) {
            throw BusinessException.forbidden("陪伴师资料尚未审核通过");
        }
        return profile;
    }

    @Transactional
    public ViewModels.TutorProfile saveTutorProfile(Long userId, Requests.TutorProfile request) {
        TutorProfile profile = requireTutorByUser(userId);
        profile.setEducation(request.education().trim());
        profile.setBio(request.bio().trim());
        if (profile.getApprovalStatus() == Enums.ApprovalStatus.REJECTED) {
            profile.setApprovalStatus(Enums.ApprovalStatus.PENDING);
            profile.setApprovedAt(null);
            profile.setReviewNote(null);
        }
        tutorMapper.updateById(profile);
        capabilityMapper.delete(new LambdaQueryWrapper<TutorCapability>()
                .eq(TutorCapability::getTutorId, profile.getId()));
        for (Requests.Capability item : request.capabilities()) {
            if (item.serviceType() == Enums.ServiceType.SUBJECT && (item.subject() == null || item.subject().isBlank())) {
                throw BusinessException.badRequest("科目补课能力必须填写科目");
            }
            TutorCapability capability = new TutorCapability();
            capability.setTutorId(profile.getId());
            capability.setServiceType(item.serviceType());
            capability.setSubject(item.serviceType() == Enums.ServiceType.SUBJECT ? item.subject().trim() : null);
            capability.setGradeBand(item.gradeBand());
            capability.setLessonMode(item.lessonMode());
            capabilityMapper.insert(capability);
        }
        return tutorProfileView(profile);
    }

    public List<ViewModels.TutorProfile> tutorProfiles(Enums.ApprovalStatus status) {
        LambdaQueryWrapper<TutorProfile> query = new LambdaQueryWrapper<TutorProfile>()
                .orderByDesc(TutorProfile::getSubmittedAt);
        if (status != null) query.eq(TutorProfile::getApprovalStatus, status);
        return tutorMapper.selectList(query).stream().map(this::tutorProfileView).toList();
    }

    public List<ViewModels.StudentListItem> studentProfiles() {
        return childMapper.selectList(new LambdaQueryWrapper<ChildProfile>()
                        .orderByAsc(ChildProfile::getGradeBand)
                        .orderByAsc(ChildProfile::getName))
                .stream()
                .map(child -> {
                    AppUser parent = userMapper.selectById(child.getParentId());
                    var orders = orderMapper.selectList(new LambdaQueryWrapper<CompanionOrder>()
                            .eq(CompanionOrder::getChildId, child.getId()));
                    long active = orders.stream().filter(order ->
                            order.getStatus() == Enums.OrderStatus.ACTIVE
                                    || order.getStatus() == Enums.OrderStatus.RECRUITING
                                    || order.getStatus() == Enums.OrderStatus.PARENT_SELECTING).count();
                    long completed = orders.stream()
                            .mapToLong(order -> order.getCompletedSessions() == null ? 0 : order.getCompletedSessions())
                            .sum();
                    return new ViewModels.StudentListItem(
                            child.getId(), child.getName(), child.getGradeBand(), child.getNotes(),
                            child.getParentId(),
                            parent == null ? "未知家长" : parent.getDisplayName(),
                            parent == null ? "" : parent.getUsername(),
                            orders.size(), active, completed
                    );
                })
                .toList();
    }

    public ViewModels.StudentDetail studentDetail(Long childId) {
        ChildProfile child = childMapper.selectById(childId);
        if (child == null) throw BusinessException.notFound("学生档案不存在");
        AppUser parent = userMapper.selectById(child.getParentId());
        List<CompanionOrder> orders = orderMapper.selectList(new LambdaQueryWrapper<CompanionOrder>()
                .eq(CompanionOrder::getChildId, childId)
                .orderByDesc(CompanionOrder::getCreatedAt));
        long active = orders.stream().filter(order ->
                order.getStatus() == Enums.OrderStatus.ACTIVE
                        || order.getStatus() == Enums.OrderStatus.RECRUITING
                        || order.getStatus() == Enums.OrderStatus.PARENT_SELECTING).count();
        long completed = orders.stream()
                .mapToLong(order -> order.getCompletedSessions() == null ? 0 : order.getCompletedSessions())
                .sum();
        ViewModels.StudentListItem profile = new ViewModels.StudentListItem(
                child.getId(), child.getName(), child.getGradeBand(), child.getNotes(),
                child.getParentId(),
                parent == null ? "未知家长" : parent.getDisplayName(),
                parent == null ? "" : parent.getUsername(),
                orders.size(), active, completed
        );
        List<ViewModels.StudentOrder> orderViews = orders.stream().map(order -> {
            String tutorName = "待选择";
            if (order.getTutorId() != null) {
                TutorProfile tutor = tutorMapper.selectById(order.getTutorId());
                AppUser tutorUser = tutor == null ? null : userMapper.selectById(tutor.getUserId());
                if (tutorUser != null) tutorName = tutorUser.getDisplayName();
            }
            return new ViewModels.StudentOrder(
                    order.getId(), order.getServiceType(), order.getSubject(), tutorName,
                    order.getStatus(), order.getScheduleText(), order.getLessonMode(),
                    order.getCompletedSessions(), order.getTotalSessions(), order.getCreatedAt()
            );
        }).toList();
        return new ViewModels.StudentDetail(profile, orderViews);
    }

    public void reviewTutor(Long profileId, Requests.ReviewTutor request) {
        TutorProfile profile = tutorMapper.selectById(profileId);
        if (profile == null) throw BusinessException.notFound("陪伴师资料不存在");
        if (request.status() != Enums.ApprovalStatus.APPROVED && request.status() != Enums.ApprovalStatus.REJECTED) {
            throw BusinessException.badRequest("审核结果只能是通过或驳回");
        }
        profile.setApprovalStatus(request.status());
        profile.setReviewNote(request.note());
        profile.setApprovedAt(request.status() == Enums.ApprovalStatus.APPROVED ? LocalDateTime.now() : null);
        tutorMapper.updateById(profile);
        notificationService.send(
                profile.getUserId(),
                request.status() == Enums.ApprovalStatus.APPROVED ? "陪伴师审核通过" : "陪伴师资料需要修改",
                request.status() == Enums.ApprovalStatus.APPROVED
                        ? "你的资料已通过审核，可以开始报名订单。"
                        : "审核意见：" + (request.note() == null ? "请完善资料后重新提交" : request.note()),
                "TUTOR_PROFILE",
                profile.getId()
        );
    }

    public ViewModels.TutorProfile tutorProfileView(TutorProfile profile) {
        AppUser user = userMapper.selectById(profile.getUserId());
        List<ViewModels.Capability> capabilities = capabilityMapper.selectList(
                        new LambdaQueryWrapper<TutorCapability>().eq(TutorCapability::getTutorId, profile.getId())
                ).stream()
                .map(c -> new ViewModels.Capability(
                        c.getId(), c.getServiceType(), c.getSubject(), c.getGradeBand(), c.getLessonMode()
                )).toList();
        return new ViewModels.TutorProfile(
                profile.getId(), profile.getUserId(), user == null ? "未知" : user.getDisplayName(),
                profile.getEducation(), profile.getBio(), profile.getAvatarUrl(), profile.getApprovalStatus(),
                profile.getReviewNote(), capabilities, profile.getSubmittedAt(), profile.getApprovedAt()
        );
    }

    public ChildProfile requireChild(Long parentId, Long childId) {
        ChildProfile child = childMapper.selectById(childId);
        if (child == null || !child.getParentId().equals(parentId)) {
            throw BusinessException.notFound("孩子档案不存在");
        }
        return child;
    }

    private ViewModels.Child childView(ChildProfile child) {
        return new ViewModels.Child(child.getId(), child.getName(), child.getGradeBand(), child.getNotes());
    }
}

