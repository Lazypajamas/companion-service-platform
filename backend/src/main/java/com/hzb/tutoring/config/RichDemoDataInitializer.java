package com.hzb.tutoring.config;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.hzb.tutoring.domain.*;
import com.hzb.tutoring.mapper.*;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.core.annotation.Order;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;

@Component
@Order(2)
public class RichDemoDataInitializer implements ApplicationRunner {
    private final AppUserMapper userMapper;
    private final ChildProfileMapper childMapper;
    private final TutorProfileMapper tutorMapper;
    private final TutorCapabilityMapper capabilityMapper;
    private final CompanionOrderMapper orderMapper;
    private final ServiceApplicationMapper applicationMapper;
    private final LessonAppointmentMapper appointmentMapper;
    private final GrowthPlanMapper planMapper;
    private final GrowthReportMapper reportMapper;
    private final NotificationMapper notificationMapper;
    private final PasswordEncoder passwordEncoder;
    private final boolean seedDemo;

    public RichDemoDataInitializer(
            AppUserMapper userMapper,
            ChildProfileMapper childMapper,
            TutorProfileMapper tutorMapper,
            TutorCapabilityMapper capabilityMapper,
            CompanionOrderMapper orderMapper,
            ServiceApplicationMapper applicationMapper,
            LessonAppointmentMapper appointmentMapper,
            GrowthPlanMapper planMapper,
            GrowthReportMapper reportMapper,
            NotificationMapper notificationMapper,
            PasswordEncoder passwordEncoder,
            @Value("${app.seed-demo:true}") boolean seedDemo
    ) {
        this.userMapper = userMapper;
        this.childMapper = childMapper;
        this.tutorMapper = tutorMapper;
        this.capabilityMapper = capabilityMapper;
        this.orderMapper = orderMapper;
        this.applicationMapper = applicationMapper;
        this.appointmentMapper = appointmentMapper;
        this.planMapper = planMapper;
        this.reportMapper = reportMapper;
        this.notificationMapper = notificationMapper;
        this.passwordEncoder = passwordEncoder;
        this.seedDemo = seedDemo;
    }

    @Override
    @Transactional
    public void run(ApplicationArguments args) {
        if (!seedDemo) return;

        AppUser parentDemo = user("parent_demo");
        AppUser parentLin = user("parent_lin", "林先生", "Parent123!");
        AppUser parentWang = user("parent_wang", "王女士", "Parent123!");
        AppUser parentChen = user("parent_chen", "陈女士", "Parent123!");

        ChildProfile xiaoyu = child(parentDemo, "小宇", Enums.GradeBand.JUNIOR,
                "初一，需要巩固英语基础，提升阅读信心和专注力。");
        ChildProfile xiaoan = child(parentLin, "小安", Enums.GradeBand.PRIMARY,
                "小学四年级，作业拖拉，需要建立稳定的学习节奏。");
        ChildProfile xiaoning = child(parentLin, "小宁", Enums.GradeBand.SENIOR,
                "高一，数学基础较弱，希望加强函数与几何。");
        ChildProfile xiaoya = child(parentWang, "小雅", Enums.GradeBand.JUNIOR,
                "初二，英语阅读和口语需要持续练习。");
        ChildProfile xiaochen = child(parentChen, "小晨", Enums.GradeBand.SENIOR,
                "高三，需要阶段目标规划和考试节奏陪伴。");

        TutorProfile tutorChen = tutor("tutor_demo", "陈老师", "福建师范大学 · 英语专业",
                "擅长初中英语阅读、作业辅导与学习习惯陪伴，耐心沟通，重视阶段复盘。",
                Enums.ApprovalStatus.APPROVED);
        TutorProfile tutorLin = tutor("tutor_math", "林老师", "厦门大学 · 数学与应用数学",
                "熟悉初高中数学知识体系，擅长基础诊断、错题归因和分阶段强化。",
                Enums.ApprovalStatus.APPROVED);
        TutorProfile tutorZhou = tutor("tutor_english", "周老师", "福建师范大学 · 翻译专业",
                "英语专业八级，重视阅读方法、口语表达和学习信心培养。",
                Enums.ApprovalStatus.APPROVED);
        TutorProfile tutorWu = tutor("tutor_primary", "吴老师", "闽江学院 · 小学教育",
                "擅长小学阶段作业陪伴、专注力训练、阅读习惯和时间管理。",
                Enums.ApprovalStatus.APPROVED);
        TutorProfile tutorPending = tutor("tutor_pending", "郑老师", "福建师范大学 · 汉语言文学",
                "擅长语文阅读与写作启蒙，正在等待机构审核。",
                Enums.ApprovalStatus.PENDING);

        capability(tutorChen, Enums.ServiceType.COMPANION, null, Enums.GradeBand.JUNIOR, Enums.LessonMode.OFFLINE);
        capability(tutorChen, Enums.ServiceType.SUBJECT, "英语", Enums.GradeBand.JUNIOR, Enums.LessonMode.OFFLINE);
        capability(tutorChen, Enums.ServiceType.SUBJECT, "英语", Enums.GradeBand.JUNIOR, Enums.LessonMode.ONLINE);
        capability(tutorLin, Enums.ServiceType.SUBJECT, "数学", Enums.GradeBand.JUNIOR, Enums.LessonMode.OFFLINE);
        capability(tutorLin, Enums.ServiceType.SUBJECT, "数学", Enums.GradeBand.SENIOR, Enums.LessonMode.ONLINE);
        capability(tutorLin, Enums.ServiceType.COMPANION, null, Enums.GradeBand.SENIOR, Enums.LessonMode.OFFLINE);
        capability(tutorZhou, Enums.ServiceType.SUBJECT, "英语", Enums.GradeBand.PRIMARY, Enums.LessonMode.ONLINE);
        capability(tutorZhou, Enums.ServiceType.SUBJECT, "英语", Enums.GradeBand.JUNIOR, Enums.LessonMode.ONLINE);
        capability(tutorZhou, Enums.ServiceType.SUBJECT, "英语", Enums.GradeBand.SENIOR, Enums.LessonMode.OFFLINE);
        capability(tutorWu, Enums.ServiceType.COMPANION, null, Enums.GradeBand.PRIMARY, Enums.LessonMode.OFFLINE);
        capability(tutorWu, Enums.ServiceType.SUBJECT, "数学", Enums.GradeBand.PRIMARY, Enums.LessonMode.ONLINE);
        capability(tutorPending, Enums.ServiceType.COMPANION, null, Enums.GradeBand.PRIMARY, Enums.LessonMode.ONLINE);

        LocalDateTime now = LocalDateTime.now();

        CompanionOrder activeEnglish = order(parentChen, xiaochen, tutorZhou,
                Enums.ServiceType.SUBJECT, "英语", Enums.GradeBand.SENIOR, Enums.LessonMode.OFFLINE,
                "高三英语阅读与写作阶段强化", "阅读理解速度偏慢，作文结构不够稳定。",
                "周日 14:00-16:00", "福州市台江区江滨西大道88号", Enums.OrderStatus.ACTIVE,
                10, 1, now.minusDays(18));
        application(activeEnglish, tutorZhou, "熟悉高考英语阅读与写作方法，能够进行阶段诊断。",
                Enums.ApplicationStatus.SELECTED, now.minusDays(20));
        plan(activeEnglish, tutorZhou, "提升阅读速度与写作结构稳定性",
                "第1-3次：诊断阅读和写作薄弱点；第4-6次：专项训练；第7-10次：套卷复盘与稳定输出。");
        LessonAppointment activeCompleted = appointment(activeEnglish, tutorZhou,
                now.minusDays(2).withHour(14).withMinute(0), now.minusDays(2).withHour(16).withMinute(0),
                Enums.AppointmentStatus.COMPLETED, true,
                "完成两篇高考阅读和一篇应用文写作。", "阅读正确率约 80%，写作结构比上次完整。",
                "阅读时能主动标记关键词。", "整体状态稳定，能够接受修改建议。",
                "作文开头和结尾有明显进步。", "长难句仍需要拆解。", "下次继续训练读后续写。");
        activeCompleted.setParentFeedback("孩子反馈老师的阅读方法很有帮助。");
        appointmentMapper.updateById(activeCompleted);
        appointment(activeEnglish, tutorZhou,
                now.plusDays(3).withHour(14).withMinute(0), now.plusDays(3).withHour(16).withMinute(0),
                Enums.AppointmentStatus.SCHEDULED, false, null, null, null, null, null, null, null);

        CompanionOrder parentSelecting = order(parentWang, xiaoya, null,
                Enums.ServiceType.SUBJECT, "英语", Enums.GradeBand.JUNIOR, Enums.LessonMode.ONLINE,
                "初二英语阅读与口语综合提升", "单词基础一般，能完成作业但不敢开口表达。",
                "周三、周六 19:30-21:00", null, Enums.OrderStatus.PARENT_SELECTING,
                8, 0, now.minusDays(3));
        application(parentSelecting, tutorChen, "长期陪伴初中英语阅读，擅长帮助学生建立表达信心。",
                Enums.ApplicationStatus.SHORTLISTED, now.minusDays(2));
        application(parentSelecting, tutorZhou, "英语专业八级，可结合阅读材料进行口语训练。",
                Enums.ApplicationStatus.SHORTLISTED, now.minusDays(2).plusHours(1));
        application(parentSelecting, tutorWu, "擅长小学阅读启蒙，希望尝试初中陪读。",
                Enums.ApplicationStatus.NOT_SHORTLISTED, now.minusDays(2).plusHours(2));

        CompanionOrder recruitingMath = order(parentLin, xiaoning, null,
                Enums.ServiceType.SUBJECT, "数学", Enums.GradeBand.SENIOR, Enums.LessonMode.OFFLINE,
                "高一数学函数与几何基础巩固", "函数图像和立体几何空间想象较弱，考试时容易紧张。",
                "周六上午 9:00-11:00", "福州市鼓楼区铜盘路21号", Enums.OrderStatus.RECRUITING,
                12, 0, now.minusDays(2));
        application(recruitingMath, tutorLin, "熟悉高中数学知识体系，可以先做基础诊断再安排训练。",
                Enums.ApplicationStatus.APPLIED, now.minusDays(1));

        CompanionOrder recruitingPrimary = order(parentLin, xiaoan, null,
                Enums.ServiceType.COMPANION, null, Enums.GradeBand.PRIMARY, Enums.LessonMode.OFFLINE,
                "小学作业陪伴与专注力训练", "写作业容易分心，需要帮助建立时间规划。",
                "周一至周四 18:30-20:00", "福州市鼓楼区铜盘路21号", Enums.OrderStatus.RECRUITING,
                16, 0, now.minusDays(1));
        application(recruitingPrimary, tutorWu, "擅长小学阶段作业陪伴和专注力训练。",
                Enums.ApplicationStatus.APPLIED, now.minusHours(20));

        CompanionOrder completed = order(parentWang, xiaoya, tutorZhou,
                Enums.ServiceType.SUBJECT, "英语", Enums.GradeBand.JUNIOR, Enums.LessonMode.ONLINE,
                "初二英语阅读专项训练", "阅读题正确率不稳定，遇到生词容易畏难。",
                "周二、周五 20:00-21:00", null, Enums.OrderStatus.COMPLETED,
                2, 2, now.minusDays(25));
        application(completed, tutorZhou, "可以先梳理阅读方法，再通过真题建立信心。",
                Enums.ApplicationStatus.SELECTED, now.minusDays(27));
        plan(completed, tutorZhou, "完成阅读专项训练并建立复盘习惯",
                "第一次完成阅读方法诊断；第二次进行真题训练和错题复盘。");
        LessonAppointment completedOne = appointment(completed, tutorZhou,
                now.minusDays(15).withHour(20).withMinute(0), now.minusDays(15).withHour(21).withMinute(0),
                Enums.AppointmentStatus.COMPLETED, true,
                "完成两篇阅读训练。", "第二篇正确率明显提高。",
                "生词标记完整。", "面对长文本时仍有畏难情绪。",
                "愿意主动复述文章内容。", "长难句需要继续拆解。", "下一次完成真题 B 篇。");
        completedOne.setParentFeedback("反馈清晰，能看出孩子的变化。");
        appointmentMapper.updateById(completedOne);
        LessonAppointment completedTwo = appointment(completed, tutorZhou,
                now.minusDays(12).withHour(20).withMinute(0), now.minusDays(12).withHour(21).withMinute(0),
                Enums.AppointmentStatus.COMPLETED, true,
                "完成真题阅读和错题复盘。", "正确率稳定在 80% 左右。",
                "复盘记录完整。", "信心明显提升。",
                "能够独立分析错误原因。", "推断题还需要更多练习。", "继续保持真题训练。");
        completedTwo.setParentFeedback("阶段效果达到预期。");
        appointmentMapper.updateById(completedTwo);

        CompanionOrder cancelReview = order(parentDemo, xiaoyu, tutorChen,
                Enums.ServiceType.COMPANION, null, Enums.GradeBand.JUNIOR, Enums.LessonMode.OFFLINE,
                "期中考试后的学习节奏调整", "需要重新安排作业和复习计划。",
                "周五 19:30-21:00", "福州市鼓楼区观风亭新苑2区", Enums.OrderStatus.ACTIVE,
                6, 0, now.minusDays(9));
        application(cancelReview, tutorChen, "可以结合期中情况重新梳理阶段目标。",
                Enums.ApplicationStatus.SELECTED, now.minusDays(10));
        LessonAppointment reviewAppointment = appointment(cancelReview, tutorChen,
                now.plusHours(8), now.plusHours(10), Enums.AppointmentStatus.CANCEL_REVIEW,
                false, null, null, null, null, null, null, null);
        reviewAppointment.setCancellationReason("孩子临时发烧，无法按计划进行。");
        appointmentMapper.updateById(reviewAppointment);

        CompanionOrder cancelled = order(parentDemo, xiaoyu, null,
                Enums.ServiceType.SUBJECT, "数学", Enums.GradeBand.JUNIOR, Enums.LessonMode.OFFLINE,
                "暑假数学巩固计划（已取消）", "临时调整暑期安排，暂不继续。",
                "暑假期间待协商", "福州市鼓楼区观风亭新苑2区", Enums.OrderStatus.CANCELLED,
                8, 0, now.minusDays(30));
        cancelled.setReviewNote("家庭行程调整，取消需求。");
        orderMapper.updateById(cancelled);

        CompanionOrder submitted = order(parentChen, xiaochen, null,
                Enums.ServiceType.COMPANION, null, Enums.GradeBand.SENIOR, Enums.LessonMode.OFFLINE,
                "高三学习规划与情绪陪伴", "临近考试容易焦虑，需要每周稳定沟通。",
                "周六下午", "福州市台江区江滨西大道88号", Enums.OrderStatus.SUBMITTED,
                6, 0, now.minusHours(5));

        CompanionOrder activePrimary = order(parentLin, xiaoan, tutorWu,
                Enums.ServiceType.COMPANION, null, Enums.GradeBand.PRIMARY, Enums.LessonMode.OFFLINE,
                "小学作业习惯与时间管理陪伴", "写作业拖拉，需要固定节奏和正向反馈。",
                "周一、周三 18:30-20:00", "福州市鼓楼区铜盘路21号", Enums.OrderStatus.ACTIVE,
                8, 1, now.minusDays(14));
        application(activePrimary, tutorWu, "擅长小学作业陪伴和时间规划。",
                Enums.ApplicationStatus.SELECTED, now.minusDays(15));
        plan(activePrimary, tutorWu, "建立稳定的作业节奏和自主检查习惯",
                "前两次建立作业清单；之后逐步减少提醒，增加自主检查。");
        appointment(activePrimary, tutorWu,
                now.minusDays(3).withHour(18).withMinute(30), now.minusDays(3).withHour(20).withMinute(0),
                Enums.AppointmentStatus.COMPLETED, true,
                "完成语文和数学作业。", "比计划提前十分钟完成。",
                "中途只提醒一次。", "状态轻松。",
                "开始主动使用作业清单。", "遇到难题仍然急于求助。", "下次尝试先独立思考五分钟。");

        ensureBasePlans();
        ensureNotifications(
                parentDemo, parentLin, parentWang, parentChen,
                userMapper.selectById(tutorChen.getUserId()),
                userMapper.selectById(tutorLin.getUserId()),
                userMapper.selectById(tutorZhou.getUserId()),
                userMapper.selectById(tutorWu.getUserId())
        );
    }

    private void ensureBasePlans() {
        CompanionOrder active = orderMapper.selectOne(new LambdaQueryWrapper<CompanionOrder>()
                .eq(CompanionOrder::getGoal, "日常作业辅导、英语阅读提升与学习习惯养成"));
        TutorProfile tutor = tutorMapper.selectOne(new LambdaQueryWrapper<TutorProfile>()
                .eq(TutorProfile::getUserId, user("tutor_demo").getId()));
        if (active != null && tutor != null) {
            plan(active, tutor, "建立稳定的作业节奏与英语阅读信心",
                    "阶段一：作业清单和阅读方法；阶段二：提升独立完成度；阶段三：形成每周复盘习惯。");
        }
    }

    private void ensureNotifications(
            AppUser... users
    ) {
        String[] titles = {"平台使用提醒", "新的服务动态", "成长记录可查看", "阶段目标更新"};
        String[] contents = {
                "演示环境已准备多个家庭、订单和服务记录，可分别使用不同账号体验。",
                "有新的订单或报名状态变化，请查看工作台。",
                "陪伴师已完成服务并提交成长反馈，请查看详情。",
                "成长计划已更新，建议与陪伴师确认下一阶段关注重点。"
        };
        for (int i = 0; i < users.length; i++) {
            for (int j = 0; j < titles.length; j++) {
                long exists = notificationMapper.selectCount(new LambdaQueryWrapper<Notification>()
                        .eq(Notification::getUserId, users[i].getId())
                        .eq(Notification::getTitle, titles[j])
                        .eq(Notification::getContent, contents[j]));
                if (exists == 0) {
                    Notification notification = new Notification();
                    notification.setUserId(users[i].getId());
                    notification.setTitle(titles[j]);
                    notification.setContent(contents[j]);
                    notification.setRefType("DEMO");
                    notification.setCreatedAt(LocalDateTime.now().minusMinutes((long) i * titles.length + j));
                    notificationMapper.insert(notification);
                }
            }
        }
    }

    private AppUser user(String username) {
        AppUser user = userMapper.selectOne(new LambdaQueryWrapper<AppUser>().eq(AppUser::getUsername, username));
        if (user == null) throw new IllegalStateException("演示基础账号不存在：" + username);
        return user;
    }

    private AppUser user(String username, String displayName, String password) {
        AppUser user = userMapper.selectOne(new LambdaQueryWrapper<AppUser>().eq(AppUser::getUsername, username));
        if (user != null) return user;
        user = new AppUser();
        user.setUsername(username);
        user.setPasswordHash(passwordEncoder.encode(password));
        user.setDisplayName(displayName);
        user.setRole(Enums.Role.PARENT);
        user.setStatus(Enums.UserStatus.ACTIVE);
        user.setCreatedAt(LocalDateTime.now().minusDays(40));
        userMapper.insert(user);
        return user;
    }

    private ChildProfile child(AppUser parent, String name, Enums.GradeBand grade, String notes) {
        ChildProfile child = childMapper.selectOne(new LambdaQueryWrapper<ChildProfile>()
                .eq(ChildProfile::getParentId, parent.getId())
                .eq(ChildProfile::getName, name));
        if (child != null) return child;
        child = new ChildProfile();
        child.setParentId(parent.getId());
        child.setName(name);
        child.setGradeBand(grade);
        child.setNotes(notes);
        child.setCreatedAt(LocalDateTime.now().minusDays(35));
        childMapper.insert(child);
        return child;
    }

    private TutorProfile tutor(
            String username,
            String displayName,
            String education,
            String bio,
            Enums.ApprovalStatus status
    ) {
        AppUser user = userMapper.selectOne(new LambdaQueryWrapper<AppUser>().eq(AppUser::getUsername, username));
        if (user == null) {
            user = new AppUser();
            user.setUsername(username);
            user.setPasswordHash(passwordEncoder.encode("Tutor123!"));
            user.setDisplayName(displayName);
            user.setRole(Enums.Role.TUTOR);
            user.setStatus(Enums.UserStatus.ACTIVE);
            user.setCreatedAt(LocalDateTime.now().minusDays(40));
            userMapper.insert(user);
        }
        TutorProfile profile = tutorMapper.selectOne(new LambdaQueryWrapper<TutorProfile>()
                .eq(TutorProfile::getUserId, user.getId()));
        if (profile != null) return profile;
        profile = new TutorProfile();
        profile.setUserId(user.getId());
        profile.setEducation(education);
        profile.setBio(bio);
        profile.setApprovalStatus(status);
        profile.setSubmittedAt(LocalDateTime.now().minusDays(35));
        profile.setApprovedAt(status == Enums.ApprovalStatus.APPROVED ? LocalDateTime.now().minusDays(34) : null);
        tutorMapper.insert(profile);
        return profile;
    }

    private void capability(
            TutorProfile tutor,
            Enums.ServiceType type,
            String subject,
            Enums.GradeBand grade,
            Enums.LessonMode mode
    ) {
        long exists = capabilityMapper.selectCount(new LambdaQueryWrapper<TutorCapability>()
                .eq(TutorCapability::getTutorId, tutor.getId())
                .eq(TutorCapability::getServiceType, type)
                .eq(TutorCapability::getGradeBand, grade)
                .eq(TutorCapability::getLessonMode, mode)
                .eq(subject != null, TutorCapability::getSubject, subject));
        if (exists > 0) return;
        TutorCapability capability = new TutorCapability();
        capability.setTutorId(tutor.getId());
        capability.setServiceType(type);
        capability.setSubject(subject);
        capability.setGradeBand(grade);
        capability.setLessonMode(mode);
        capabilityMapper.insert(capability);
    }

    private CompanionOrder order(
            AppUser parent,
            ChildProfile child,
            TutorProfile tutor,
            Enums.ServiceType serviceType,
            String subject,
            Enums.GradeBand grade,
            Enums.LessonMode mode,
            String goal,
            String situation,
            String schedule,
            String address,
            Enums.OrderStatus status,
            int total,
            int completed,
            LocalDateTime createdAt
    ) {
        CompanionOrder existing = orderMapper.selectOne(new LambdaQueryWrapper<CompanionOrder>()
                .eq(CompanionOrder::getGoal, goal));
        if (existing != null) return existing;
        CompanionOrder order = new CompanionOrder();
        order.setParentId(parent.getId());
        order.setChildId(child.getId());
        order.setTutorId(tutor == null ? null : tutor.getId());
        order.setServiceType(serviceType);
        order.setSubject(subject);
        order.setGradeBand(grade);
        order.setLessonMode(mode);
        order.setGoal(goal);
        order.setCurrentSituation(situation);
        order.setScheduleText(schedule);
        order.setAddress(address);
        order.setStatus(status);
        order.setTotalSessions(total);
        order.setCompletedSessions(completed);
        order.setCreatedAt(createdAt);
        order.setUpdatedAt(LocalDateTime.now());
        if (status != Enums.OrderStatus.SUBMITTED && status != Enums.OrderStatus.CANCELLED) {
            order.setPublishedAt(createdAt.plusHours(4));
        }
        if (tutor != null) {
            order.setSelectedAt(createdAt.plusDays(1));
        }
        orderMapper.insert(order);
        return order;
    }

    private void application(
            CompanionOrder order,
            TutorProfile tutor,
            String message,
            Enums.ApplicationStatus status,
            LocalDateTime appliedAt
    ) {
        long exists = applicationMapper.selectCount(new LambdaQueryWrapper<ServiceApplication>()
                .eq(ServiceApplication::getOrderId, order.getId())
                .eq(ServiceApplication::getTutorId, tutor.getId()));
        if (exists > 0) return;
        ServiceApplication application = new ServiceApplication();
        application.setOrderId(order.getId());
        application.setTutorId(tutor.getId());
        application.setMessage(message);
        application.setStatus(status);
        application.setAppliedAt(appliedAt);
        application.setUpdatedAt(appliedAt);
        applicationMapper.insert(application);
    }

    private void plan(CompanionOrder order, TutorProfile tutor, String goal, String phases) {
        GrowthPlan plan = planMapper.selectOne(new LambdaQueryWrapper<GrowthPlan>()
                .eq(GrowthPlan::getOrderId, order.getId()));
        if (plan != null) return;
        plan = new GrowthPlan();
        plan.setOrderId(order.getId());
        plan.setTutorId(tutor.getId());
        plan.setOverallGoal(goal);
        plan.setPhasePlan(phases);
        plan.setUpdatedAt(LocalDateTime.now().minusDays(2));
        planMapper.insert(plan);
    }

    private LessonAppointment appointment(
            CompanionOrder order,
            TutorProfile tutor,
            LocalDateTime start,
            LocalDateTime end,
            Enums.AppointmentStatus status,
            boolean withReport,
            String study,
            String homework,
            String focus,
            String emotion,
            String highlights,
            String problems,
            String nextPlan
    ) {
        start = start.withSecond(0).withNano(0);
        end = end.withSecond(0).withNano(0);
        LessonAppointment appointment = appointmentMapper.selectOne(new LambdaQueryWrapper<LessonAppointment>()
                .eq(LessonAppointment::getOrderId, order.getId())
                .eq(LessonAppointment::getStartAt, start)
                .last("LIMIT 1"));
        if (appointment == null) {
            appointment = new LessonAppointment();
            appointment.setOrderId(order.getId());
            appointment.setTutorId(tutor.getId());
            appointment.setStartAt(start);
            appointment.setEndAt(end);
            appointment.setStatus(status);
            appointment.setCreatedAt(start.minusDays(2));
            if (status == Enums.AppointmentStatus.COMPLETED) {
                appointment.setCheckInAt(start.plusMinutes(2));
                appointment.setCheckOutAt(end.minusMinutes(1));
            }
            appointmentMapper.insert(appointment);
        }
        if (withReport && study != null) {
            long exists = reportMapper.selectCount(new LambdaQueryWrapper<GrowthReport>()
                    .eq(GrowthReport::getAppointmentId, appointment.getId()));
            if (exists == 0) {
                GrowthReport report = new GrowthReport();
                report.setAppointmentId(appointment.getId());
                report.setStudyCompletion(study);
                report.setHomeworkCompletion(homework);
                report.setFocusHabit(focus);
                report.setEmotionState(emotion);
                report.setHighlights(highlights);
                report.setProblems(problems);
                report.setNextPlan(nextPlan);
                report.setCreatedAt(appointment.getCheckOutAt());
                reportMapper.insert(report);
            }
        }
        return appointment;
    }
}

