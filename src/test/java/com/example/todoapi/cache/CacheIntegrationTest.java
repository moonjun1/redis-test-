package com.example.todoapi.cache;

import com.example.todoapi.entity.Todo;
import com.example.todoapi.repository.TodoRepository;
import com.example.todoapi.service.TodoService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.cache.CacheManager;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.transaction.annotation.Transactional;
import redis.embedded.RedisServer;

import java.util.List;
import java.util.Optional;

import static org.assertj.core.api.Assertions.*;

@SpringBootTest
@ActiveProfiles("test")
@Transactional
@DisplayName("캐시 통합 테스트")
class CacheIntegrationTest {

    private static RedisServer redisServer;

    static {
        try {
            redisServer = new RedisServer(6370);
        } catch (Exception e) {
            // 포트가 이미 사용 중인 경우 다른 포트 시도
            try {
                redisServer = new RedisServer(6371);
            } catch (Exception ex) {
                redisServer = RedisServer.builder()
                        .port(6372)
                        .setting("maxmemory 128M")
                        .build();
            }
        }
    }

    @Autowired
    private TodoService todoService;

    @Autowired
    private TodoRepository todoRepository;

    @Autowired
    private CacheManager cacheManager;

    private Todo testTodo;

    @BeforeEach
    void setUp() {
        // 캐시 초기화
        cacheManager.getCacheNames().forEach(cacheName -> 
            cacheManager.getCache(cacheName).clear());
        
        // 테스트 데이터 초기화
        todoRepository.deleteAll();
        
        testTodo = new Todo("테스트 할 일", "테스트 설명");
        testTodo = todoRepository.save(testTodo);
    }

    @Test
    @DisplayName("전체 할 일 목록 조회 시 캐시가 적용된다")
    void getAllTodos_CacheApplied() {
        // given
        String cacheKey = "all";
        
        // 캐시가 비어있는지 확인
        assertThat(cacheManager.getCache("todos").get(cacheKey)).isNull();
        
        // when - 첫 번째 호출 (캐시 미스)
        List<Todo> firstCall = todoService.getAllTodos();
        
        // then - 캐시에 저장되었는지 확인
        assertThat(cacheManager.getCache("todos").get(cacheKey)).isNotNull();
        assertThat(firstCall).isNotEmpty();
        
        // when - 두 번째 호출 (캐시 히트)
        List<Todo> secondCall = todoService.getAllTodos();
        
        // then - 같은 객체 참조인지 확인 (캐시에서 가져온 것)
        assertThat(secondCall).isEqualTo(firstCall);
    }

    @Test
    @DisplayName("ID로 할 일 조회 시 캐시가 적용된다")
    void getTodoById_CacheApplied() {
        // given
        Long todoId = testTodo.getId();
        
        // 캐시가 비어있는지 확인
        assertThat(cacheManager.getCache("todo").get(todoId)).isNull();
        
        // when - 첫 번째 호출 (캐시 미스)
        Optional<Todo> firstCall = todoService.getTodoById(todoId);
        
        // then - 캐시에 저장되었는지 확인
        assertThat(cacheManager.getCache("todo").get(todoId)).isNotNull();
        assertThat(firstCall).isPresent();
        
        // when - 두 번째 호출 (캐시 히트)
        Optional<Todo> secondCall = todoService.getTodoById(todoId);
        
        // then - 같은 객체인지 확인
        assertThat(secondCall).isEqualTo(firstCall);
    }

    @Test
    @DisplayName("새 할 일 생성 시 목록 캐시가 무효화된다")
    void createTodo_CacheEvicted() {
        // given - 먼저 목록을 캐시에 저장
        todoService.getAllTodos();
        assertThat(cacheManager.getCache("todos").get("all")).isNotNull();
        
        // when - 새 할 일 생성
        todoService.createTodo("새 할 일", "새 설명");
        
        // then - 목록 캐시가 무효화되었는지 확인
        assertThat(cacheManager.getCache("todos").get("all")).isNull();
    }

    @Test
    @DisplayName("할 일 수정 시 관련 캐시가 무효화된다")
    void updateTodo_CacheEvicted() {
        // given - 캐시에 데이터 저장
        Long todoId = testTodo.getId();
        todoService.getTodoById(todoId);
        todoService.getAllTodos();
        
        assertThat(cacheManager.getCache("todo").get(todoId)).isNotNull();
        assertThat(cacheManager.getCache("todos").get("all")).isNotNull();
        
        // when - 할 일 수정
        todoService.updateTodo(todoId, "수정된 제목", "수정된 설명", null);
        
        // then - 관련 캐시가 모두 무효화되었는지 확인
        assertThat(cacheManager.getCache("todo").get(todoId)).isNull();
        assertThat(cacheManager.getCache("todos").get("all")).isNull();
    }

    @Test
    @DisplayName("할 일 삭제 시 관련 캐시가 무효화된다")
    void deleteTodo_CacheEvicted() {
        // given - 캐시에 데이터 저장
        Long todoId = testTodo.getId();
        todoService.getTodoById(todoId);
        todoService.getAllTodos();
        
        assertThat(cacheManager.getCache("todo").get(todoId)).isNotNull();
        assertThat(cacheManager.getCache("todos").get("all")).isNotNull();
        
        // when - 할 일 삭제
        todoService.deleteTodo(todoId);
        
        // then - 관련 캐시가 모두 무효화되었는지 확인
        assertThat(cacheManager.getCache("todo").get(todoId)).isNull();
        assertThat(cacheManager.getCache("todos").get("all")).isNull();
    }

    @Test
    @DisplayName("완료 처리 시 관련 캐시가 무효화된다")
    void markAsCompleted_CacheEvicted() {
        // given - 캐시에 데이터 저장
        Long todoId = testTodo.getId();
        todoService.getTodoById(todoId);
        todoService.getCompletedTodos();
        todoService.getIncompleteTodos();
        
        assertThat(cacheManager.getCache("todo").get(todoId)).isNotNull();
        assertThat(cacheManager.getCache("todos").get("completed")).isNotNull();
        assertThat(cacheManager.getCache("todos").get("incomplete")).isNotNull();
        
        // when - 완료 처리
        todoService.markAsCompleted(todoId);
        
        // then - 관련 캐시가 모두 무효화되었는지 확인
        assertThat(cacheManager.getCache("todo").get(todoId)).isNull();
        assertThat(cacheManager.getCache("todos").get("completed")).isNull();
        assertThat(cacheManager.getCache("todos").get("incomplete")).isNull();
    }

    @Test
    @DisplayName("완료된 할 일 목록 조회 시 캐시가 적용된다")
    void getCompletedTodos_CacheApplied() {
        // given
        String cacheKey = "completed";
        testTodo.markAsCompleted();
        todoRepository.save(testTodo);
        
        // 캐시가 비어있는지 확인
        assertThat(cacheManager.getCache("todos").get(cacheKey)).isNull();
        
        // when - 첫 번째 호출 (캐시 미스)
        List<Todo> firstCall = todoService.getCompletedTodos();
        
        // then - 캐시에 저장되었는지 확인
        assertThat(cacheManager.getCache("todos").get(cacheKey)).isNotNull();
        
        // when - 두 번째 호출 (캐시 히트)
        List<Todo> secondCall = todoService.getCompletedTodos();
        
        // then - 같은 결과인지 확인
        assertThat(secondCall).isEqualTo(firstCall);
    }

    @Test
    @DisplayName("미완료 할 일 목록 조회 시 캐시가 적용된다")
    void getIncompleteTodos_CacheApplied() {
        // given
        String cacheKey = "incomplete";
        
        // 캐시가 비어있는지 확인
        assertThat(cacheManager.getCache("todos").get(cacheKey)).isNull();
        
        // when - 첫 번째 호출 (캐시 미스)
        List<Todo> firstCall = todoService.getIncompleteTodos();
        
        // then - 캐시에 저장되었는지 확인
        assertThat(cacheManager.getCache("todos").get(cacheKey)).isNotNull();
        
        // when - 두 번째 호출 (캐시 히트)
        List<Todo> secondCall = todoService.getIncompleteTodos();
        
        // then - 같은 결과인지 확인
        assertThat(secondCall).isEqualTo(firstCall);
    }
}