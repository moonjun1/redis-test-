package com.example.todoapi.notification.dto;

import com.fasterxml.jackson.annotation.JsonFormat;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.LocalDateTime;

@Data
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class NotificationDto {
    
    public enum NotificationType {
        TODO_CREATED, TODO_UPDATED, TODO_DELETED, TODO_COMPLETED
    }
    
    private String id;
    private NotificationType type;
    private String title;
    private String message;
    private Object data;
    private String userId;
    
    @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss")
    private LocalDateTime timestamp;
    
    public static NotificationDto createTodoNotification(NotificationType type, 
                                                        String title, String message, 
                                                        Object data, String userId) {
        return NotificationDto.builder()
                .id(java.util.UUID.randomUUID().toString())
                .type(type)
                .title(title)
                .message(message)
                .data(data)
                .userId(userId)
                .timestamp(LocalDateTime.now())
                .build();
    }
}