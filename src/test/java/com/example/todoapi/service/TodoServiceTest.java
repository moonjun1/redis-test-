package com.example.todoapi.service;

import com.example.todoapi.entity.Todo;
import com.example.todoapi.monitoring.service.CacheMonitoringService;
import com.example.todoapi.notification.controller.NotificationController;
import com.example.todoapi.notification.service.NotificationService;
import com.example.todoapi.repository.TodoRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.cache.CacheManager;
import org.springframework.test.context.ActiveProfiles;

import java.util.Arrays;
import java.util.List;
import java.util.Optional;

import static org.assertj.core.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.BDDMockito.*;

@ExtendWith(MockitoExtension.class)
@ActiveProfiles("test")
@DisplayName("TodoService 단위 테스트")
class TodoServiceTest {

    @Mock
    private TodoRepository todoRepository;
    
    @Mock
    private CacheMonitoringService cacheMonitoringService;
    
    @Mock
    private NotificationService notificationService;
    
    @Mock
    private NotificationController notificationController;
    
    @Mock
    private CacheManager cacheManager;
    
    @InjectMocks
    private TodoService todoService;
    
    private Todo todo1;
    private Todo todo2;
    
    @BeforeEach
    void setUp() {
        todo1 = new Todo("할 일 1", "설명 1");
        todo1.setId(1L);
        
        todo2 = new Todo("할 일 2", "설명 2");
        todo2.setId(2L);
        todo2.markAsCompleted();
    }
    
    @Test
    @DisplayName("전체 할 일 목록을 성공적으로 조회한다")
    void getAllTodos_Success() {
        // given
        List<Todo> todos = Arrays.asList(todo1, todo2);
        given(todoRepository.findAllOrderByCreatedAtDesc()).willReturn(todos);
        
        // when
        List<Todo> result = todoService.getAllTodos();
        
        // then
        assertThat(result).hasSize(2);
        assertThat(result).containsExactly(todo1, todo2);
        verify(todoRepository).findAllOrderByCreatedAtDesc();
        verify(cacheMonitoringService).recordCacheMiss();
    }
    
    @Test
    @DisplayName("ID로 할 일을 성공적으로 조회한다")
    void getTodoById_Success() {
        // given
        given(todoRepository.findById(1L)).willReturn(Optional.of(todo1));
        
        // when
        Optional<Todo> result = todoService.getTodoById(1L);
        
        // then
        assertThat(result).isPresent();
        assertThat(result.get()).isEqualTo(todo1);
        verify(todoRepository).findById(1L);
        verify(cacheMonitoringService).recordCacheMiss();
    }
    
    @Test
    @DisplayName("존재하지 않는 ID로 조회 시 빈 Optional을 반환한다")
    void getTodoById_NotFound() {
        // given
        given(todoRepository.findById(999L)).willReturn(Optional.empty());
        
        // when
        Optional<Todo> result = todoService.getTodoById(999L);
        
        // then
        assertThat(result).isEmpty();
        verify(todoRepository).findById(999L);
    }
    
    @Test
    @DisplayName("완료된 할 일 목록을 성공적으로 조회한다")
    void getCompletedTodos_Success() {
        // given
        List<Todo> completedTodos = Arrays.asList(todo2);
        given(todoRepository.findByCompletedTrue()).willReturn(completedTodos);
        
        // when
        List<Todo> result = todoService.getCompletedTodos();
        
        // then
        assertThat(result).hasSize(1);
        assertThat(result.get(0).isCompleted()).isTrue();
        verify(todoRepository).findByCompletedTrue();
    }
    
    @Test
    @DisplayName("미완료 할 일 목록을 성공적으로 조회한다")
    void getIncompleteTodos_Success() {
        // given
        List<Todo> incompleteTodos = Arrays.asList(todo1);
        given(todoRepository.findByCompletedFalse()).willReturn(incompleteTodos);
        
        // when
        List<Todo> result = todoService.getIncompleteTodos();
        
        // then
        assertThat(result).hasSize(1);
        assertThat(result.get(0).isCompleted()).isFalse();
        verify(todoRepository).findByCompletedFalse();
    }
    
    @Test
    @DisplayName("새 할 일을 성공적으로 생성한다")
    void createTodo_Success() {
        // given
        String title = "새 할 일";
        String description = "새 설명";
        Todo newTodo = new Todo(title, description);
        newTodo.setId(3L);
        
        given(todoRepository.save(any(Todo.class))).willReturn(newTodo);
        
        // when
        Todo result = todoService.createTodo(title, description);
        
        // then
        assertThat(result.getTitle()).isEqualTo(title);
        assertThat(result.getDescription()).isEqualTo(description);
        assertThat(result.getId()).isEqualTo(3L);
        verify(todoRepository).save(any(Todo.class));
        verify(notificationService).sendTodoCreatedNotification(any(), eq("system"));
    }
    
    @Test
    @DisplayName("할 일을 성공적으로 수정한다")
    void updateTodo_Success() {
        // given
        Long id = 1L;
        String newTitle = "수정된 할 일";
        String newDescription = "수정된 설명";
        Boolean completed = true;
        
        given(todoRepository.findById(id)).willReturn(Optional.of(todo1));
        given(todoRepository.save(any(Todo.class))).willReturn(todo1);
        
        // when
        Optional<Todo> result = todoService.updateTodo(id, newTitle, newDescription, completed);
        
        // then
        assertThat(result).isPresent();
        assertThat(result.get().getTitle()).isEqualTo(newTitle);
        assertThat(result.get().getDescription()).isEqualTo(newDescription);
        assertThat(result.get().isCompleted()).isEqualTo(completed);
        verify(todoRepository).findById(id);
        verify(todoRepository).save(todo1);
        verify(notificationService).sendTodoUpdatedNotification(any(), eq("system"));
    }
    
    @Test
    @DisplayName("존재하지 않는 할 일 수정 시 빈 Optional을 반환한다")
    void updateTodo_NotFound() {
        // given
        Long id = 999L;
        given(todoRepository.findById(id)).willReturn(Optional.empty());
        
        // when
        Optional<Todo> result = todoService.updateTodo(id, "제목", "설명", true);
        
        // then
        assertThat(result).isEmpty();
        verify(todoRepository).findById(id);
        verify(todoRepository, never()).save(any());
    }
    
    @Test
    @DisplayName("할 일을 성공적으로 완료 처리한다")
    void markAsCompleted_Success() {
        // given
        Long id = 1L;
        given(todoRepository.findById(id)).willReturn(Optional.of(todo1));
        given(todoRepository.save(any(Todo.class))).willReturn(todo1);
        
        // when
        boolean result = todoService.markAsCompleted(id);
        
        // then
        assertThat(result).isTrue();
        assertThat(todo1.isCompleted()).isTrue();
        verify(todoRepository).findById(id);
        verify(todoRepository).save(todo1);
    }
    
    @Test
    @DisplayName("존재하지 않는 할 일 완료 처리 시 false를 반환한다")
    void markAsCompleted_NotFound() {
        // given
        Long id = 999L;
        given(todoRepository.findById(id)).willReturn(Optional.empty());
        
        // when
        boolean result = todoService.markAsCompleted(id);
        
        // then
        assertThat(result).isFalse();
        verify(todoRepository).findById(id);
        verify(todoRepository, never()).save(any());
    }
    
    @Test
    @DisplayName("할 일을 성공적으로 삭제한다")
    void deleteTodo_Success() {
        // given
        Long id = 1L;
        given(todoRepository.existsById(id)).willReturn(true);
        willDoNothing().given(todoRepository).deleteById(id);
        
        // when
        boolean result = todoService.deleteTodo(id);
        
        // then
        assertThat(result).isTrue();
        verify(todoRepository).existsById(id);
        verify(todoRepository).deleteById(id);
    }
    
    @Test
    @DisplayName("존재하지 않는 할 일 삭제 시 false를 반환한다")
    void deleteTodo_NotFound() {
        // given
        Long id = 999L;
        given(todoRepository.existsById(id)).willReturn(false);
        
        // when
        boolean result = todoService.deleteTodo(id);
        
        // then
        assertThat(result).isFalse();
        verify(todoRepository).existsById(id);
        verify(todoRepository, never()).deleteById(any());
    }
    
    @Test
    @DisplayName("제목으로 할 일을 성공적으로 검색한다")
    void searchTodosByTitle_Success() {
        // given
        String keyword = "할 일";
        List<Todo> searchResult = Arrays.asList(todo1, todo2);
        given(todoRepository.findByTitleContainingIgnoreCase(keyword)).willReturn(searchResult);
        
        // when
        List<Todo> result = todoService.searchTodosByTitle(keyword);
        
        // then
        assertThat(result).hasSize(2);
        verify(todoRepository).findByTitleContainingIgnoreCase(keyword);
    }
    
    @Test
    @DisplayName("완료된 할 일 개수를 정확히 반환한다")
    void getCompletedCount_Success() {
        // given
        given(todoRepository.countByCompleted(true)).willReturn(5L);
        
        // when
        long result = todoService.getCompletedCount();
        
        // then
        assertThat(result).isEqualTo(5L);
        verify(todoRepository).countByCompleted(true);
    }
    
    @Test
    @DisplayName("미완료 할 일 개수를 정확히 반환한다")
    void getIncompleteCount_Success() {
        // given
        given(todoRepository.countByCompleted(false)).willReturn(3L);
        
        // when
        long result = todoService.getIncompleteCount();
        
        // then
        assertThat(result).isEqualTo(3L);
        verify(todoRepository).countByCompleted(false);
    }
}