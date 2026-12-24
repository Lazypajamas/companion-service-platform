package com.hzb.tutoring.service;

import com.hzb.tutoring.common.BusinessException;
import com.hzb.tutoring.domain.TutorProfile;
import com.hzb.tutoring.dto.ViewModels;
import com.hzb.tutoring.mapper.TutorProfileMapper;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.multipart.MultipartFile;

import javax.imageio.ImageIO;
import java.io.ByteArrayInputStream;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.nio.file.StandardOpenOption;
import java.util.UUID;

@Service
public class ProfilePhotoService {
    private final TutorProfileMapper tutorMapper;
    private final ProfileService profileService;
    private final Path tutorUploadDir;

    public ProfilePhotoService(
            TutorProfileMapper tutorMapper,
            ProfileService profileService,
            @Value("${app.upload-dir:uploads}") String uploadDir
    ) {
        this.tutorMapper = tutorMapper;
        this.profileService = profileService;
        this.tutorUploadDir = Paths.get(uploadDir, "tutors").toAbsolutePath().normalize();
    }

    @Transactional
    public ViewModels.TutorProfile upload(Long userId, MultipartFile file) {
        if (file == null || file.isEmpty()) throw BusinessException.badRequest("请选择要上传的照片");
        if (file.getSize() > 3 * 1024 * 1024) throw BusinessException.badRequest("照片不能超过 3 MB");
        String contentType = file.getContentType();
        String extension;
        if ("image/jpeg".equals(contentType) || "image/jpg".equals(contentType)) {
            extension = ".jpg";
        } else if ("image/png".equals(contentType)) {
            extension = ".png";
        } else {
            throw BusinessException.badRequest("只支持 JPG 或 PNG 图片");
        }

        try {
            byte[] bytes = file.getBytes();
            if (ImageIO.read(new ByteArrayInputStream(bytes)) == null) {
                throw BusinessException.badRequest("文件内容不是有效图片");
            }
            Files.createDirectories(tutorUploadDir);
            String filename = UUID.randomUUID() + extension;
            Path destination = tutorUploadDir.resolve(filename).normalize();
            if (!destination.startsWith(tutorUploadDir)) throw BusinessException.badRequest("图片路径不合法");
            Files.write(destination, bytes, StandardOpenOption.CREATE_NEW);

            TutorProfile profile = profileService.requireTutorByUser(userId);
            String oldUrl = profile.getAvatarUrl();
            profile.setAvatarUrl("/uploads/tutors/" + filename);
            tutorMapper.updateById(profile);
            deleteOldPhoto(oldUrl);
            return profileService.tutorProfileView(profile);
        } catch (IOException ex) {
            throw BusinessException.badRequest("图片保存失败，请重新选择");
        }
    }

    private void deleteOldPhoto(String oldUrl) {
        if (oldUrl == null || !oldUrl.startsWith("/uploads/tutors/")) return;
        String oldFilename = oldUrl.substring("/uploads/tutors/".length());
        if (oldFilename.contains("/") || oldFilename.contains("\\") || oldFilename.contains("..")) return;
        try {
            Files.deleteIfExists(tutorUploadDir.resolve(oldFilename));
        } catch (IOException ignored) {
            // An obsolete profile image does not invalidate the newly uploaded image.
        }
    }
}

