package com.example.todoapi.notification.controller;

import com.example.todoapi.dto.ApiResponseDto;
import com.example.todoapi.notification.dto.NotificationDto;
import com.example.todoapi.notification.service.NotificationService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.servlet.mvc.method.annotation.SseEmitter;

import java.io.IOException;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.CopyOnWriteArrayList;

@RestController
@RequestMapping("/api/notifications")
@RequiredArgsConstructor
@Slf4j
public class NotificationController {
    
    private final NotificationService notificationService;
    
    // SSE 연결 관리
    private final ConcurrentHashMap<String, CopyOnWriteArrayList<SseEmitter>> userConnections = 
            new ConcurrentHashMap<>();
    private final CopyOnWriteArrayList<SseEmitter> globalConnections = new CopyOnWriteArrayList<>();
    
    @GetMapping(value = "/subscribe", produces = MediaType.TEXT_EVENT_STREAM_VALUE)
    public SseEmitter subscribeGlobal() {
        SseEmitter emitter = new SseEmitter(Long.MAX_VALUE);
        globalConnections.add(emitter);
        
        emitter.onCompletion(() -> globalConnections.remove(emitter));
        emitter.onTimeout(() -> globalConnections.remove(emitter));
        emitter.onError((e) -> globalConnections.remove(emitter));
        
        try {
            emitter.send(SseEmitter.event()
                    .name("connected")
                    .data("글로벌 알림 구독이 시작되었습니다"));
            log.info("새로운 글로벌 SSE 연결 생성");
        } catch (IOException e) {
            log.error("SSE 연결 초기화 실패", e);
            globalConnections.remove(emitter);
        }
        
        return emitter;
    }
    
    @GetMapping(value = "/subscribe/{userId}", produces = MediaType.TEXT_EVENT_STREAM_VALUE)
    public SseEmitter subscribeUser(@PathVariable String userId) {
        SseEmitter emitter = new SseEmitter(Long.MAX_VALUE);
        
        userConnections.computeIfAbsent(userId, k -> new CopyOnWriteArrayList<>()).add(emitter);
        
        emitter.onCompletion(() -> removeUserConnection(userId, emitter));
        emitter.onTimeout(() -> removeUserConnection(userId, emitter));
        emitter.onError((e) -> removeUserConnection(userId, emitter));
        
        try {
            emitter.send(SseEmitter.event()
                    .name("connected")
                    .data(userId + " 사용자 알림 구독이 시작되었습니다"));
            log.info("새로운 사용자 SSE 연결 생성: userId={}", userId);
        } catch (IOException e) {
            log.error("사용자 SSE 연결 초기화 실패: userId={}", userId, e);
            removeUserConnection(userId, emitter);
        }
        
        return emitter;
    }
    
    @PostMapping("/test")
    public ResponseEntity<ApiResponseDto<Void>> sendTestNotification(
            @RequestParam(required = false) String userId) {
        
        NotificationDto notification = NotificationDto.createTodoNotification(
                NotificationDto.NotificationType.TODO_CREATED,
                "테스트 알림",
                "이것은 테스트 알림입니다",
                "테스트 데이터",
                userId
        );
        
        notificationService.sendNotification(notification);
        
        // SSE로도 전송
        sendToSseClients(notification);
        
        return ResponseEntity.ok(
                ApiResponseDto.success("테스트 알림이 전송되었습니다", null)
        );
    }
    
    public void sendToSseClients(NotificationDto notification) {
        // 글로벌 연결로 전송
        for (SseEmitter emitter : globalConnections) {
            try {
                emitter.send(SseEmitter.event()
                        .name("notification")
                        .data(notification));
            } catch (IOException e) {
                log.error("글로벌 SSE 전송 실패", e);
                globalConnections.remove(emitter);
            }
        }
        
        // 특정 사용자 연결로 전송
        if (notification.getUserId() != null) {
            CopyOnWriteArrayList<SseEmitter> userEmitters = userConnections.get(notification.getUserId());
            if (userEmitters != null) {
                for (SseEmitter emitter : userEmitters) {
                    try {
                        emitter.send(SseEmitter.event()
                                .name("notification")
                                .data(notification));
                    } catch (IOException e) {
                        log.error("사용자 SSE 전송 실패: userId={}", notification.getUserId(), e);
                        userEmitters.remove(emitter);
                    }
                }
            }
        }
    }
    
    private void removeUserConnection(String userId, SseEmitter emitter) {
        CopyOnWriteArrayList<SseEmitter> emitters = userConnections.get(userId);
        if (emitters != null) {
            emitters.remove(emitter);
            if (emitters.isEmpty()) {
                userConnections.remove(userId);
            }
        }
        log.info("사용자 SSE 연결 제거: userId={}", userId);
    }
    
    @GetMapping("/connections/status")
    public ResponseEntity<ApiResponseDto<Object>> getConnectionStatus() {
        return ResponseEntity.ok(
                ApiResponseDto.success("연결 상태 조회 성공", 
                        java.util.Map.of(
                                "globalConnections", globalConnections.size(),
                                "userConnections", userConnections.size(),
                                "totalConnections", globalConnections.size() + 
                                        userConnections.values().stream().mapToInt(CopyOnWriteArrayList::size).sum()
                        )
                )
        );
    }
}