package com.hzb.tutoring;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.hzb.tutoring.common.BusinessException;
import com.hzb.tutoring.domain.AppUser;
import com.hzb.tutoring.domain.Enums;
import com.hzb.tutoring.dto.Requests;
import com.hzb.tutoring.dto.ViewModels;
import com.hzb.tutoring.mapper.AppUserMapper;
import com.hzb.tutoring.mapper.CompanionOrderMapper;
import com.hzb.tutoring.service.*;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.transaction.annotation.Transactional;

import java.nio.file.Files;
import java.nio.file.Path;
import java.time.DayOfWeek;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.time.temporal.TemporalAdjusters;
import java.util.Base64;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

@SpringBootTest
@ActiveProfiles("test")
@Transactional
class WorkflowServiceTest {
    @Autowired AuthService authService;
    @Autowired ProfileService profileService;
    @Autowired OrderService orderService;
    @Autowired LessonService lessonService;
    @Autowired ProfilePhotoService profilePhotoService;
    @Autowired AppUserMapper userMapper;
    @Autowired CompanionOrderMapper orderMapper;

    @Test
    void completesRecruitSelectAndCompanionServiceWorkflow() throws Exception {
        ViewModels.Auth parentAuth = authService.register(new Requests.Register(
                "parent_test", "Parent123!", "测试家长", Enums.Role.PARENT
        ));
        ViewModels.Auth tutorAuth = authService.register(new Requests.Register(
                "tutor_test", "Tutor123!", "测试陪伴师", Enums.Role.TUTOR
        ));
        ViewModels.Child child = profileService.createChild(
                parentAuth.user().id(),
                new Requests.Child("小测试", Enums.GradeBand.JUNIOR, "需要英语阅读陪伴")
        );
        profileService.saveTutorProfile(tutorAuth.user().id(), new Requests.TutorProfile(
                "测试大学 · 英语专业",
                "有耐心，擅长英语阅读和作业陪伴。",
                List.of(
                        new Requests.Capability(Enums.ServiceType.COMPANION, null, Enums.GradeBand.JUNIOR, Enums.LessonMode.OFFLINE),
                        new Requests.Capability(Enums.ServiceType.SUBJECT, "英语", Enums.GradeBand.JUNIOR, Enums.LessonMode.OFFLINE)
                )
        ));
        ViewModels.TutorProfile tutorProfile = profileService.tutorProfileByUser(tutorAuth.user().id());
        profileService.reviewTutor(tutorProfile.id(), new Requests.ReviewTutor(Enums.ApprovalStatus.APPROVED, "通过"));
        ViewModels.TutorProfile editedProfile = profileService.saveTutorProfile(
                tutorAuth.user().id(),
                new Requests.TutorProfile(
                        "测试大学 · 英语专业",
                        "有耐心，擅长英语阅读、作业陪伴和小学数学启蒙。",
                        List.of(
                                new Requests.Capability(Enums.ServiceType.COMPANION, null, Enums.GradeBand.JUNIOR, Enums.LessonMode.OFFLINE),
                                new Requests.Capability(Enums.ServiceType.SUBJECT, "英语", Enums.GradeBand.JUNIOR, Enums.LessonMode.OFFLINE),
                                new Requests.Capability(Enums.ServiceType.SUBJECT, "数学", Enums.GradeBand.PRIMARY, Enums.LessonMode.OFFLINE)
                        )
                )
        );
        assertThat(editedProfile.approvalStatus()).isEqualTo(Enums.ApprovalStatus.APPROVED);
        byte[] onePixelPng = Base64.getDecoder().decode(
                "iVBORw0KGgoAAAANSUhEUgAAAAEAAAABCAQAAAC1HAwCAAAAC0lEQVR42mNk+A8AAQUBAScY42YAAAAASUVORK5CYII="
        );
        MockMultipartFile photo = new MockMultipartFile("file", "avatar.png", "image/png", onePixelPng);
        ViewModels.TutorProfile withPhoto = profilePhotoService.upload(tutorAuth.user().id(), photo);
        assertThat(withPhoto.avatarUrl()).startsWith("/uploads/tutors/").endsWith(".png");
        Path savedPhoto = Path.of("target/test-uploads/tutors", withPhoto.avatarUrl().substring("/uploads/tutors/".length()));
        assertThat(Files.exists(savedPhoto)).isTrue();
        Files.deleteIfExists(savedPhoto);

        ViewModels.OrderDetail created = orderService.create(parentAuth.user().id(), new Requests.CreateOrder(
                child.id(), Enums.ServiceType.SUBJECT, "英语", Enums.GradeBand.JUNIOR,
                Enums.LessonMode.OFFLINE, "提升英语阅读信心", "遇到生词容易畏难",
                "周二、周五 19:30-21:00", "福州市测试地址", 1
        ));
        ViewModels.StudentDetail studentDetail = profileService.studentDetail(child.id());
        assertThat(studentDetail.profile().name()).isEqualTo("小测试");
        assertThat(studentDetail.orders()).hasSize(1);
        AppUser admin = userMapper.selectOne(new LambdaQueryWrapper<AppUser>()
                .eq(AppUser::getUsername, "admin"));
        orderService.publish(admin.getId(), created.summary().id());

        assertThat(orderService.tutorAvailableOrders(tutorAuth.user().id())).hasSize(1);
        orderService.apply(tutorAuth.user().id(), created.summary().id(),
                new Requests.Apply("熟悉英语阅读方法，可以持续陪伴。"));
        ViewModels.OrderDetail withApplications = orderService.detail(
                created.summary().id(), Enums.Role.ADMIN, admin.getId()
        );
        Long applicationId = withApplications.applications().get(0).id();
        orderService.shortlist(admin.getId(), created.summary().id(), new Requests.Shortlist(List.of(applicationId)));
        assertThat(orderService.requireOrder(created.summary().id()).getStatus())
                .isEqualTo(Enums.OrderStatus.RECRUITING);

        ViewModels.Auth secondTutor = authService.register(new Requests.Register(
                "tutor_second", "Tutor123!", "第二位陪伴师", Enums.Role.TUTOR
        ));
        profileService.saveTutorProfile(secondTutor.user().id(), new Requests.TutorProfile(
                "测试大学 · 英语专业",
                "第二位测试陪伴师。",
                List.of(new Requests.Capability(
                        Enums.ServiceType.SUBJECT, "英语", Enums.GradeBand.JUNIOR, Enums.LessonMode.OFFLINE
                ))
        ));
        ViewModels.TutorProfile secondProfile = profileService.tutorProfileByUser(secondTutor.user().id());
        profileService.reviewTutor(secondProfile.id(), new Requests.ReviewTutor(Enums.ApprovalStatus.APPROVED, "通过"));
        assertThat(orderService.tutorAvailableOrders(secondTutor.user().id())).hasSize(1);
        orderService.apply(secondTutor.user().id(), created.summary().id(),
                new Requests.Apply("第二位老师仍可在首次推送后报名。"));

        ViewModels.OrderDetail afterSecondApply = orderService.detail(
                created.summary().id(), Enums.Role.ADMIN, admin.getId()
        );
        Long secondApplicationId = afterSecondApply.applications().stream()
                .filter(item -> item.tutorId().equals(secondProfile.id()))
                .findFirst().orElseThrow().id();
        orderService.shortlist(admin.getId(), created.summary().id(),
                new Requests.Shortlist(List.of(secondApplicationId)));
        ViewModels.OrderDetail parentCandidates = orderService.detail(
                created.summary().id(), Enums.Role.PARENT, parentAuth.user().id()
        );
        assertThat(parentCandidates.applications()).hasSize(2);

        orderService.selectTutor(parentAuth.user().id(), created.summary().id(),
                new Requests.SelectTutor(applicationId));

        LocalDateTime farStart = LocalDateTime.now().plusDays(2);
        ViewModels.Appointment farAppointment = lessonService.createAppointment(
                admin.getId(), created.summary().id(),
                new Requests.Appointment(farStart, farStart.plusHours(1))
        );
        ViewModels.Appointment requested = lessonService.requestCancellation(
                tutorAuth.user().id(), Enums.Role.TUTOR, farAppointment.id(),
                new Requests.Cancellation("陪伴师临时有事")
        );
        assertThat(requested.status()).isEqualTo(Enums.AppointmentStatus.CANCEL_REVIEW);
        assertThat(lessonService.cancelReviews())
                .anyMatch(item -> item.appointmentId().equals(farAppointment.id()));
        assertThatThrownBy(() -> lessonService.resolveCancellation(
                admin.getId(), farAppointment.id(),
                new Requests.ResolveCancellation("MARK_MISSED", "旧规则已禁用")
        )).isInstanceOf(BusinessException.class);
        ViewModels.Appointment reviewed = lessonService.resolveCancellation(
                admin.getId(), farAppointment.id(),
                new Requests.ResolveCancellation("CANCEL", "同意取消，本次不计次")
        );
        assertThat(reviewed.status()).isEqualTo(Enums.AppointmentStatus.CANCELLED);

        LocalDateTime nearStart = LocalDateTime.now().plusHours(12);
        ViewModels.Appointment nearAppointment = lessonService.createAppointment(
                admin.getId(), created.summary().id(),
                new Requests.Appointment(nearStart, nearStart.plusHours(1))
        );
        assertThatThrownBy(() -> lessonService.requestCancellation(
                parentAuth.user().id(), Enums.Role.PARENT, nearAppointment.id(),
                new Requests.Cancellation("家长不能直接取消")
        )).isInstanceOf(BusinessException.class);
        ViewModels.Appointment adminCancelled = lessonService.adminCancelAppointment(
                admin.getId(), nearAppointment.id(),
                new Requests.Cancellation("管理员确认取消")
        );
        assertThat(adminCancelled.status()).isEqualTo(Enums.AppointmentStatus.CANCELLED);
        assertThat(orderService.requireOrder(created.summary().id()).getCompletedSessions()).isZero();

        LocalDateTime start = LocalDateTime.now().minusMinutes(10);
        ViewModels.Appointment appointment = lessonService.createAppointment(
                admin.getId(), created.summary().id(),
                new Requests.Appointment(start, start.plusHours(1))
        );
        lessonService.checkIn(tutorAuth.user().id(), appointment.id());
        lessonService.complete(tutorAuth.user().id(), appointment.id(), new Requests.CompleteLesson(
                "完成英语阅读两篇，正确率约 80%。", "背诵任务已完成。",
                "专注度良好。", "阅读信心有所提升。", "主动整理生词。",
                "遇到长难句仍需要提示。", "下次继续练习长难句。"
        ));

        ViewModels.OrderDetail completed = orderService.detail(
                created.summary().id(), Enums.Role.PARENT, parentAuth.user().id()
        );
        assertThat(completed.summary().status()).isEqualTo(Enums.OrderStatus.COMPLETED);
        assertThat(completed.summary().completedSessions()).isEqualTo(1);
        assertThat(completed.appointments().get(0).report().getStudyCompletion()).contains("英语阅读");
        assertThat(completed.appointments().get(0).checkInAt()).isNotNull();
        assertThat(completed.appointments().get(0).checkOutAt()).isNotNull();
        assertThat(lessonService.completedServices(tutorAuth.user().id()))
                .anyMatch(item -> item.appointmentId().equals(appointment.id())
                        && item.studyCompletion().contains("英语阅读"));

        var batchOrder = new com.hzb.tutoring.domain.CompanionOrder();
        batchOrder.setParentId(parentAuth.user().id());
        batchOrder.setChildId(child.id());
        batchOrder.setTutorId(tutorProfile.id());
        batchOrder.setServiceType(Enums.ServiceType.COMPANION);
        batchOrder.setGradeBand(Enums.GradeBand.JUNIOR);
        batchOrder.setLessonMode(Enums.LessonMode.OFFLINE);
        batchOrder.setGoal("工作日批量排课测试");
        batchOrder.setScheduleText("周一至周五 19:00-21:00");
        batchOrder.setStatus(Enums.OrderStatus.ACTIVE);
        batchOrder.setTotalSessions(5);
        batchOrder.setCompletedSessions(0);
        batchOrder.setCreatedAt(LocalDateTime.now());
        batchOrder.setUpdatedAt(LocalDateTime.now());
        orderMapper.insert(batchOrder);
        LocalDate monday = LocalDate.now().with(TemporalAdjusters.next(DayOfWeek.MONDAY));
        ViewModels.BatchAppointmentResult batch = lessonService.createAppointments(
                admin.getId(), batchOrder.getId(),
                new Requests.BatchAppointment(
                        monday, monday.plusDays(4),
                        LocalTime.of(19, 0), LocalTime.of(21, 0),
                        List.of(1, 2, 3, 4, 5)
                )
        );
        assertThat(batch.createdCount()).isEqualTo(5);
        assertThat(batch.appointments()).hasSize(5)
                .allMatch(item -> item.status() == Enums.AppointmentStatus.SCHEDULED);
        assertThatThrownBy(() -> lessonService.createAppointments(
                admin.getId(), batchOrder.getId(),
                new Requests.BatchAppointment(
                        monday.plusDays(7), monday.plusDays(11),
                        LocalTime.of(19, 0), LocalTime.of(21, 0),
                        List.of(1, 2, 3, 4, 5)
                )
        )).isInstanceOf(BusinessException.class);

        assertThatThrownBy(() -> lessonService.complete(
                tutorAuth.user().id(), appointment.id(),
                new Requests.CompleteLesson("重复提交", null, null, null, null, null, null)
        )).isInstanceOf(BusinessException.class);
    }
}

