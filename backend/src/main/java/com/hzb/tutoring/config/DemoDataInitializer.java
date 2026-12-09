package com.hzb.tutoring.config;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.hzb.tutoring.domain.*;
import com.hzb.tutoring.mapper.*;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.core.annotation.Order;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;

@Component
@Order(1)
public class DemoDataInitializer implements ApplicationRunner {
    private final AppUserMapper userMapper;
    private final ChildProfileMapper childMapper;
    private final TutorProfileMapper tutorMapper;
    private final TutorCapabilityMapper capabilityMapper;
    private final CompanionOrderMapper orderMapper;
    private final LessonAppointmentMapper appointmentMapper;
    private final PasswordEncoder passwordEncoder;
    private final boolean seedDemo;

    public DemoDataInitializer(
            AppUserMapper userMapper,
            ChildProfileMapper childMapper,
            TutorProfileMapper tutorMapper,
            TutorCapabilityMapper capabilityMapper,
            CompanionOrderMapper orderMapper,
            LessonAppointmentMapper appointmentMapper,
            PasswordEncoder passwordEncoder,
            @Value("${app.seed-demo:true}") boolean seedDemo
    ) {
        this.userMapper = userMapper;
        this.childMapper = childMapper;
        this.tutorMapper = tutorMapper;
        this.capabilityMapper = capabilityMapper;
        this.orderMapper = orderMapper;
        this.appointmentMapper = appointmentMapper;
        this.passwordEncoder = passwordEncoder;
        this.seedDemo = seedDemo;
    }

    @Override
    @Transactional
    public void run(ApplicationArguments args) {
        createUser("admin", "Admin123!", "机构管理员", Enums.Role.ADMIN);
        if (!seedDemo) return;

        AppUser parent = createUser("parent_demo", "Parent123!", "叶女士", Enums.Role.PARENT);
        if (childMapper.selectCount(new LambdaQueryWrapper<ChildProfile>()
                .eq(ChildProfile::getParentId, parent.getId())) == 0) {
            ChildProfile child = new ChildProfile();
            child.setParentId(parent.getId());
            child.setName("小宇");
            child.setGradeBand(Enums.GradeBand.JUNIOR);
            child.setNotes("初一，需要巩固英语基础，提升阅读信心和专注力。");
            child.setCreatedAt(LocalDateTime.now());
            childMapper.insert(child);
        }

        AppUser tutorUser = createUser("tutor_demo", "Tutor123!", "陈老师", Enums.Role.TUTOR);
        TutorProfile tutor = tutorMapper.selectOne(new LambdaQueryWrapper<TutorProfile>()
                .eq(TutorProfile::getUserId, tutorUser.getId()));
        if (tutor == null) {
            tutor = new TutorProfile();
            tutor.setUserId(tutorUser.getId());
            tutor.setEducation("福建师范大学 · 英语专业");
            tutor.setBio("擅长初中英语阅读、作业辅导与学习习惯陪伴，耐心沟通，重视阶段复盘。");
            tutor.setApprovalStatus(Enums.ApprovalStatus.APPROVED);
            tutor.setSubmittedAt(LocalDateTime.now());
            tutor.setApprovedAt(LocalDateTime.now());
            tutorMapper.insert(tutor);
        }
        if (capabilityMapper.selectCount(new LambdaQueryWrapper<TutorCapability>()
                .eq(TutorCapability::getTutorId, tutor.getId())) == 0) {
            addCapability(tutor.getId(), Enums.ServiceType.COMPANION, null, Enums.GradeBand.JUNIOR, Enums.LessonMode.OFFLINE);
            addCapability(tutor.getId(), Enums.ServiceType.SUBJECT, "英语", Enums.GradeBand.JUNIOR, Enums.LessonMode.OFFLINE);
            addCapability(tutor.getId(), Enums.ServiceType.SUBJECT, "英语", Enums.GradeBand.JUNIOR, Enums.LessonMode.ONLINE);
        }

        if (orderMapper.selectCount(null) == 0) {
            ChildProfile child = childMapper.selectOne(new LambdaQueryWrapper<ChildProfile>()
                    .eq(ChildProfile::getParentId, parent.getId()).last("LIMIT 1"));
            CompanionOrder active = new CompanionOrder();
            active.setParentId(parent.getId());
            active.setChildId(child.getId());
            active.setTutorId(tutor.getId());
            active.setServiceType(Enums.ServiceType.COMPANION);
            active.setGradeBand(Enums.GradeBand.JUNIOR);
            active.setLessonMode(Enums.LessonMode.OFFLINE);
            active.setGoal("日常作业辅导、英语阅读提升与学习习惯养成");
            active.setCurrentSituation("英语背诵基础尚可，阅读遇到生词容易畏难，需要建立阶段信心。");
            active.setScheduleText("周二、周五 19:30-21:00");
            active.setAddress("福州市鼓楼区观风亭新苑2区");
            active.setStatus(Enums.OrderStatus.ACTIVE);
            active.setTotalSessions(12);
            active.setCompletedSessions(2);
            active.setCreatedAt(LocalDateTime.now().minusDays(7));
            active.setPublishedAt(LocalDateTime.now().minusDays(6));
            active.setSelectedAt(LocalDateTime.now().minusDays(5));
            active.setUpdatedAt(LocalDateTime.now());
            orderMapper.insert(active);

            LessonAppointment appointment = new LessonAppointment();
            appointment.setOrderId(active.getId());
            appointment.setTutorId(tutor.getId());
            appointment.setStartAt(LocalDateTime.now().minusMinutes(10));
            appointment.setEndAt(LocalDateTime.now().plusMinutes(110));
            appointment.setStatus(Enums.AppointmentStatus.SCHEDULED);
            appointment.setCreatedAt(LocalDateTime.now().minusDays(2));
            appointmentMapper.insert(appointment);

            CompanionOrder submitted = new CompanionOrder();
            submitted.setParentId(parent.getId());
            submitted.setChildId(child.getId());
            submitted.setServiceType(Enums.ServiceType.SUBJECT);
            submitted.setSubject("英语");
            submitted.setGradeBand(Enums.GradeBand.JUNIOR);
            submitted.setLessonMode(Enums.LessonMode.OFFLINE);
            submitted.setGoal("巩固英语基础，重点练习阅读理解和错题复盘");
            submitted.setCurrentSituation("最近阅读题正确率不稳定，需要方法指导。");
            submitted.setScheduleText("周六上午 9:00-11:00");
            submitted.setAddress("福州市鼓楼区观风亭新苑2区");
            submitted.setStatus(Enums.OrderStatus.SUBMITTED);
            submitted.setTotalSessions(8);
            submitted.setCompletedSessions(0);
            submitted.setCreatedAt(LocalDateTime.now().minusHours(3));
            submitted.setUpdatedAt(LocalDateTime.now().minusHours(3));
            orderMapper.insert(submitted);
        }
    }

    private AppUser createUser(String username, String password, String displayName, Enums.Role role) {
        AppUser existing = userMapper.selectOne(new LambdaQueryWrapper<AppUser>()
                .eq(AppUser::getUsername, username));
        if (existing != null) return existing;
        AppUser user = new AppUser();
        user.setUsername(username);
        user.setPasswordHash(passwordEncoder.encode(password));
        user.setDisplayName(displayName);
        user.setRole(role);
        user.setStatus(Enums.UserStatus.ACTIVE);
        user.setCreatedAt(LocalDateTime.now());
        userMapper.insert(user);
        return user;
    }

    private void addCapability(
            Long tutorId,
            Enums.ServiceType type,
            String subject,
            Enums.GradeBand grade,
            Enums.LessonMode mode
    ) {
        TutorCapability capability = new TutorCapability();
        capability.setTutorId(tutorId);
        capability.setServiceType(type);
        capability.setSubject(subject);
        capability.setGradeBand(grade);
        capability.setLessonMode(mode);
        capabilityMapper.insert(capability);
    }
}

