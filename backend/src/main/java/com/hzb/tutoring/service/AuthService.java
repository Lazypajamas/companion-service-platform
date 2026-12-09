package com.hzb.tutoring.service;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.hzb.tutoring.common.BusinessException;
import com.hzb.tutoring.domain.AppUser;
import com.hzb.tutoring.domain.Enums;
import com.hzb.tutoring.domain.TutorProfile;
import com.hzb.tutoring.dto.Requests;
import com.hzb.tutoring.dto.ViewModels;
import com.hzb.tutoring.mapper.AppUserMapper;
import com.hzb.tutoring.mapper.TutorProfileMapper;
import com.hzb.tutoring.security.JwtService;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;

@Service
public class AuthService {
    private final AppUserMapper userMapper;
    private final TutorProfileMapper tutorProfileMapper;
    private final PasswordEncoder passwordEncoder;
    private final JwtService jwtService;

    public AuthService(
            AppUserMapper userMapper,
            TutorProfileMapper tutorProfileMapper,
            PasswordEncoder passwordEncoder,
            JwtService jwtService
    ) {
        this.userMapper = userMapper;
        this.tutorProfileMapper = tutorProfileMapper;
        this.passwordEncoder = passwordEncoder;
        this.jwtService = jwtService;
    }

    @Transactional
    public ViewModels.Auth register(Requests.Register request) {
        if (request.role() != Enums.Role.PARENT && request.role() != Enums.Role.TUTOR) {
            throw BusinessException.badRequest("只能注册家长或陪伴师账号");
        }
        String username = request.username().trim();
        if (userMapper.selectCount(new LambdaQueryWrapper<AppUser>().eq(AppUser::getUsername, username)) > 0) {
            throw BusinessException.conflict("用户名已存在");
        }
        AppUser user = new AppUser();
        user.setUsername(username);
        user.setPasswordHash(passwordEncoder.encode(request.password()));
        user.setDisplayName(request.displayName().trim());
        user.setRole(request.role());
        user.setStatus(Enums.UserStatus.ACTIVE);
        user.setCreatedAt(LocalDateTime.now());
        userMapper.insert(user);

        if (request.role() == Enums.Role.TUTOR) {
            TutorProfile profile = new TutorProfile();
            profile.setUserId(user.getId());
            profile.setEducation("待完善");
            profile.setBio("请完善个人介绍并提交审核");
            profile.setApprovalStatus(Enums.ApprovalStatus.PENDING);
            profile.setSubmittedAt(LocalDateTime.now());
            tutorProfileMapper.insert(profile);
        }
        return auth(user);
    }

    public ViewModels.Auth login(Requests.Login request) {
        AppUser user = userMapper.selectOne(new LambdaQueryWrapper<AppUser>()
                .eq(AppUser::getUsername, request.username().trim()));
        if (user == null || !passwordEncoder.matches(request.password(), user.getPasswordHash())) {
            throw BusinessException.badRequest("用户名或密码错误");
        }
        if (user.getStatus() != Enums.UserStatus.ACTIVE) {
            throw BusinessException.forbidden("账号已被停用");
        }
        return auth(user);
    }

    public ViewModels.User user(Long id) {
        AppUser user = userMapper.selectById(id);
        if (user == null) throw BusinessException.notFound("用户不存在");
        return view(user);
    }

    private ViewModels.Auth auth(AppUser user) {
        return new ViewModels.Auth(jwtService.create(user.getId(), user.getUsername()), view(user));
    }

    private ViewModels.User view(AppUser user) {
        return new ViewModels.User(user.getId(), user.getUsername(), user.getDisplayName(), user.getRole());
    }
}

