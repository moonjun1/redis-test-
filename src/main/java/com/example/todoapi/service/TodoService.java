package com.example.todoapi.service;

import com.example.todoapi.dto.TodoResponseDto;
import com.example.todoapi.entity.Todo;
import com.example.todoapi.monitoring.service.CacheMonitoringService;
import com.example.todoapi.notification.controller.NotificationController;
import com.example.todoapi.notification.service.NotificationService;
import com.example.todoapi.repository.TodoRepository;
import lombok.RequiredArgsConstructor;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.cache.annotation.CacheEvict;
import org.springframework.cache.annotation.Cacheable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.Optional;

@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class TodoService {
    
    private static final Logger logger = LoggerFactory.getLogger(TodoService.class);
    
    private final TodoRepository todoRepository;
    private final CacheMonitoringService cacheMonitoringService;
    private final NotificationService notificationService;
    private final NotificationController notificationController;
    
    /**
     * 전체 할 일 목록 조회 (캐싱 적용)
     */
    @Cacheable(value = "todos", key = "'all'")
    public List<Todo> getAllTodos() {
        logger.info("데이터베이스에서 전체 할 일 목록 조회");
        cacheMonitoringService.recordCacheMiss();
        return todoRepository.findAllOrderByCreatedAtDesc();
    }
    
    /**
     * ID로 할 일 조회 (캐싱 적용)
     */
    @Cacheable(value = "todo", key = "#id")
    public Optional<Todo> getTodoById(Long id) {
        logger.info("데이터베이스에서 할 일 조회: ID = {}", id);
        cacheMonitoringService.recordCacheMiss();
        return todoRepository.findById(id);
    }
    
    /**
     * 완료된 할 일 목록 조회 (캐싱 적용)
     */
    @Cacheable(value = "todos", key = "'completed'")
    public List<Todo> getCompletedTodos() {
        logger.info("데이터베이스에서 완료된 할 일 목록 조회");
        return todoRepository.findByCompletedTrue();
    }
    
    /**
     * 미완료 할 일 목록 조회 (캐싱 적용)
     */
    @Cacheable(value = "todos", key = "'incomplete'")
    public List<Todo> getIncompleteTodos() {
        logger.info("데이터베이스에서 미완료 할 일 목록 조회");
        return todoRepository.findByCompletedFalse();
    }
    
    /**
     * 새 할 일 생성 (캐시 무효화)
     */
    @Transactional
    @CacheEvict(value = "todos", allEntries = true)
    public Todo createTodo(String title, String description) {
        logger.info("새 할 일 생성: title = {}", title);
        
        Todo todo = new Todo(title, description);
        Todo savedTodo = todoRepository.save(todo);
        
        // 실시간 알림 전송
        TodoResponseDto todoResponse = TodoResponseDto.from(savedTodo);
        notificationService.sendTodoCreatedNotification(todoResponse, "system");
        notificationController.sendToSseClients(
            createTodoNotification(
                com.example.todoapi.notification.dto.NotificationDto.NotificationType.TODO_CREATED,
                "새로운 할 일 생성",
                "새로운 할 일이 생성되었습니다: " + title,
                todoResponse,
                "system"
            )
        );
        
        logger.info("할 일 생성 완료: ID = {}", savedTodo.getId());
        return savedTodo;
    }
    
    private com.example.todoapi.notification.dto.NotificationDto createTodoNotification(
            com.example.todoapi.notification.dto.NotificationDto.NotificationType type,
            String title, String message, Object data, String userId) {
        return com.example.todoapi.notification.dto.NotificationDto.createTodoNotification(
                type, title, message, data, userId
        );
    }
    
    /**
     * 할 일 수정 (캐시 무효화)
     */
    @Transactional
    @CacheEvict(value = {"todo", "todos"}, allEntries = true)
    public Optional<Todo> updateTodo(Long id, String title, String description, Boolean completed) {
        logger.info("할 일 수정 시작: ID = {}", id);
        
        Optional<Todo> todoOptional = todoRepository.findById(id);
        if (todoOptional.isPresent()) {
            Todo todo = todoOptional.get();
            
            if (title != null) todo.setTitle(title);
            if (description != null) todo.setDescription(description);
            if (completed != null) todo.setCompleted(completed);
            
            Todo updatedTodo = todoRepository.save(todo);
            
            // 실시간 알림 전송
            TodoResponseDto todoResponse = TodoResponseDto.from(updatedTodo);
            notificationService.sendTodoUpdatedNotification(todoResponse, "system");
            notificationController.sendToSseClients(
                createTodoNotification(
                    com.example.todoapi.notification.dto.NotificationDto.NotificationType.TODO_UPDATED,
                    "할 일 수정",
                    "할 일이 수정되었습니다: " + updatedTodo.getTitle(),
                    todoResponse,
                    "system"
                )
            );
            
            logger.info("할 일 수정 완료: ID = {}", id);
            return Optional.of(updatedTodo);
        }
        
        logger.warn("수정할 할 일을 찾을 수 없음: ID = {}", id);
        return Optional.empty();
    }
    
    /**
     * 할 일 완료 처리 (캐시 무효화)
     */
    @Transactional
    @CacheEvict(value = {"todo", "todos"}, allEntries = true)
    public boolean markAsCompleted(Long id) {
        logger.info("할 일 완료 처리: ID = {}", id);
        
        Optional<Todo> todoOptional = todoRepository.findById(id);
        if (todoOptional.isPresent()) {
            Todo todo = todoOptional.get();
            todo.markAsCompleted();
            todoRepository.save(todo);
            logger.info("할 일 완료 처리 성공: ID = {}", id);
            return true;
        }
        
        logger.warn("완료 처리할 할 일을 찾을 수 없음: ID = {}", id);
        return false;
    }
    
    /**
     * 할 일 삭제 (캐시 무효화)
     */
    @Transactional
    @CacheEvict(value = {"todo", "todos"}, allEntries = true)
    public boolean deleteTodo(Long id) {
        logger.info("할 일 삭제: ID = {}", id);
        
        if (todoRepository.existsById(id)) {
            todoRepository.deleteById(id);
            logger.info("할 일 삭제 완료: ID = {}", id);
            return true;
        }
        
        logger.warn("삭제할 할 일을 찾을 수 없음: ID = {}", id);
        return false;
    }
    
    /**
     * 할 일 검색 (제목 기준)
     */
    public List<Todo> searchTodosByTitle(String keyword) {
        logger.info("할 일 검색: keyword = {}", keyword);
        return todoRepository.findByTitleContainingIgnoreCase(keyword);
    }
    
    /**
     * 완료/미완료 개수 조회
     */
    public long getCompletedCount() {
        return todoRepository.countByCompleted(true);
    }
    
    public long getIncompleteCount() {
        return todoRepository.countByCompleted(false);
    }
}