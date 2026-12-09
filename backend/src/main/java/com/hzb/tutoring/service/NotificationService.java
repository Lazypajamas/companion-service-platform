package com.hzb.tutoring.service;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.conditions.update.LambdaUpdateWrapper;
import com.hzb.tutoring.domain.Notification;
import com.hzb.tutoring.dto.ViewModels;
import com.hzb.tutoring.mapper.NotificationMapper;
import com.hzb.tutoring.websocket.NotificationWebSocketHandler;
import org.springframework.stereotype.Service;

import java.time.LocalDateTime;
import java.util.List;

@Service
public class NotificationService {
    private final NotificationMapper notificationMapper;
    private final NotificationWebSocketHandler socketHandler;

    public NotificationService(NotificationMapper notificationMapper, NotificationWebSocketHandler socketHandler) {
        this.notificationMapper = notificationMapper;
        this.socketHandler = socketHandler;
    }

    public void send(Long userId, String title, String content, String refType, Long refId) {
        Notification notification = new Notification();
        notification.setUserId(userId);
        notification.setTitle(title);
        notification.setContent(content);
        notification.setRefType(refType);
        notification.setRefId(refId);
        notification.setCreatedAt(LocalDateTime.now());
        notificationMapper.insert(notification);
        socketHandler.send(userId, view(notification));
    }

    public List<ViewModels.Notification> list(Long userId) {
        return notificationMapper.selectList(new LambdaQueryWrapper<Notification>()
                        .eq(Notification::getUserId, userId)
                        .orderByDesc(Notification::getCreatedAt)
                        .last("LIMIT 100"))
                .stream().map(this::view).toList();
    }

    public long unreadCount(Long userId) {
        return notificationMapper.selectCount(new LambdaQueryWrapper<Notification>()
                .eq(Notification::getUserId, userId)
                .isNull(Notification::getReadAt));
    }

    public void markRead(Long userId, Long notificationId) {
        notificationMapper.update(null, new LambdaUpdateWrapper<Notification>()
                .eq(Notification::getId, notificationId)
                .eq(Notification::getUserId, userId)
                .isNull(Notification::getReadAt)
                .set(Notification::getReadAt, LocalDateTime.now()));
    }

    public void markAllRead(Long userId) {
        notificationMapper.update(null, new LambdaUpdateWrapper<Notification>()
                .eq(Notification::getUserId, userId)
                .isNull(Notification::getReadAt)
                .set(Notification::getReadAt, LocalDateTime.now()));
    }

    private ViewModels.Notification view(Notification n) {
        return new ViewModels.Notification(
                n.getId(), n.getTitle(), n.getContent(), n.getRefType(), n.getRefId(), n.getReadAt(), n.getCreatedAt()
        );
    }
}

