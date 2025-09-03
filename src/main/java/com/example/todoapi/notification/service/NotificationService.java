package com.example.todoapi.notification.service;

import com.example.todoapi.notification.dto.NotificationDto;
import com.fasterxml.jackson.databind.ObjectMapper;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.redis.core.RedisTemplate;
import org.springframework.data.redis.listener.ChannelTopic;
import org.springframework.stereotype.Service;

@Service
@RequiredArgsConstructor
@Slf4j
public class NotificationService {
    
    private final RedisTemplate<String, Object> redisTemplate;
    private final ObjectMapper objectMapper;
    
    private static final String CHANNEL_PREFIX = "notifications:";
    private static final String GLOBAL_CHANNEL = "notifications:global";
    
    public void sendNotification(NotificationDto notification) {
        try {
            String message = objectMapper.writeValueAsString(notification);
            
            // 글로벌 채널에 전송
            redisTemplate.convertAndSend(GLOBAL_CHANNEL, message);
            log.info("글로벌 알림 전송: {}", notification.getTitle());
            
            // 특정 사용자 채널에 전송 (userId가 있는 경우)
            if (notification.getUserId() != null) {
                String userChannel = CHANNEL_PREFIX + "user:" + notification.getUserId();
                redisTemplate.convertAndSend(userChannel, message);
                log.info("사용자 개별 알림 전송: userId={}, title={}", 
                        notification.getUserId(), notification.getTitle());
            }
            
        } catch (Exception e) {
            log.error("알림 전송 실패", e);
        }
    }
    
    public void sendTodoCreatedNotification(Object todoData, String userId) {
        NotificationDto notification = NotificationDto.createTodoNotification(
                NotificationDto.NotificationType.TODO_CREATED,
                "새로운 할 일 생성",
                "새로운 할 일이 생성되었습니다",
                todoData,
                userId
        );
        sendNotification(notification);
    }
    
    public void sendTodoUpdatedNotification(Object todoData, String userId) {
        NotificationDto notification = NotificationDto.createTodoNotification(
                NotificationDto.NotificationType.TODO_UPDATED,
                "할 일 수정",
                "할 일이 수정되었습니다",
                todoData,
                userId
        );
        sendNotification(notification);
    }
    
    public void sendTodoDeletedNotification(Long todoId, String userId) {
        NotificationDto notification = NotificationDto.createTodoNotification(
                NotificationDto.NotificationType.TODO_DELETED,
                "할 일 삭제",
                "할 일이 삭제되었습니다",
                todoId,
                userId
        );
        sendNotification(notification);
    }
    
    public void sendTodoCompletedNotification(Object todoData, String userId) {
        NotificationDto notification = NotificationDto.createTodoNotification(
                NotificationDto.NotificationType.TODO_COMPLETED,
                "할 일 완료",
                "할 일이 완료되었습니다",
                todoData,
                userId
        );
        sendNotification(notification);
    }
    
    public ChannelTopic getGlobalTopic() {
        return new ChannelTopic(GLOBAL_CHANNEL);
    }
    
    public ChannelTopic getUserTopic(String userId) {
        return new ChannelTopic(CHANNEL_PREFIX + "user:" + userId);
    }
}