package com.example.todoapi.controller;

import com.example.todoapi.dto.ApiResponseDto;
import com.example.todoapi.dto.TodoRequestDto;
import com.example.todoapi.dto.TodoResponseDto;
import com.example.todoapi.entity.Todo;
import com.example.todoapi.service.TodoService;
import jakarta.validation.Valid;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.Optional;
import java.util.stream.Collectors;

@RestController
@RequestMapping("/api/todos")
@CrossOrigin(origins = "*") // CORS 설정 (개발 환경)
public class TodoController {
    
    private static final Logger logger = LoggerFactory.getLogger(TodoController.class);
    
    private final TodoService todoService;
    
    public TodoController(TodoService todoService) {
        this.todoService = todoService;
    }
    
    /**
     * 전체 할 일 목록 조회
     * GET /api/todos
     */
    @GetMapping
    public ResponseEntity<ApiResponseDto<List<TodoResponseDto>>> getAllTodos() {
        logger.info("전체 할 일 목록 조회 요청");
        
        List<Todo> todos = todoService.getAllTodos();
        List<TodoResponseDto> todoResponseDtos = todos.stream()
                .map(TodoResponseDto::from)
                .collect(Collectors.toList());
        
        return ResponseEntity.ok(ApiResponseDto.success("전체 할 일 목록 조회 성공", todoResponseDtos));
    }
    
    /**
     * 특정 할 일 조회
     * GET /api/todos/{id}
     */
    @GetMapping("/{id}")
    public ResponseEntity<ApiResponseDto<TodoResponseDto>> getTodoById(@PathVariable Long id) {
        logger.info("할 일 조회 요청: ID = {}", id);
        
        Optional<Todo> todoOptional = todoService.getTodoById(id);
        if (todoOptional.isPresent()) {
            TodoResponseDto todoResponseDto = TodoResponseDto.from(todoOptional.get());
            return ResponseEntity.ok(ApiResponseDto.success("할 일 조회 성공", todoResponseDto));
        } else {
            return ResponseEntity.status(HttpStatus.NOT_FOUND)
                    .body(ApiResponseDto.error("할 일을 찾을 수 없습니다. ID: " + id));
        }
    }
    
    /**
     * 완료된 할 일 목록 조회
     * GET /api/todos/completed
     */
    @GetMapping("/completed")
    public ResponseEntity<ApiResponseDto<List<TodoResponseDto>>> getCompletedTodos() {
        logger.info("완료된 할 일 목록 조회 요청");
        
        List<Todo> todos = todoService.getCompletedTodos();
        List<TodoResponseDto> todoResponseDtos = todos.stream()
                .map(TodoResponseDto::from)
                .collect(Collectors.toList());
        
        return ResponseEntity.ok(ApiResponseDto.success("완료된 할 일 목록 조회 성공", todoResponseDtos));
    }
    
    /**
     * 미완료 할 일 목록 조회
     * GET /api/todos/incomplete
     */
    @GetMapping("/incomplete")
    public ResponseEntity<ApiResponseDto<List<TodoResponseDto>>> getIncompleteTodos() {
        logger.info("미완료 할 일 목록 조회 요청");
        
        List<Todo> todos = todoService.getIncompleteTodos();
        List<TodoResponseDto> todoResponseDtos = todos.stream()
                .map(TodoResponseDto::from)
                .collect(Collectors.toList());
        
        return ResponseEntity.ok(ApiResponseDto.success("미완료 할 일 목록 조회 성공", todoResponseDtos));
    }
    
    /**
     * 새 할 일 생성
     * POST /api/todos
     */
    @PostMapping
    public ResponseEntity<ApiResponseDto<TodoResponseDto>> createTodo(@Valid @RequestBody TodoRequestDto requestDto) {
        logger.info("새 할 일 생성 요청: {}", requestDto);
        
        Todo createdTodo = todoService.createTodo(requestDto.getTitle(), requestDto.getDescription());
        TodoResponseDto responseDto = TodoResponseDto.from(createdTodo);
        
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(ApiResponseDto.success("할 일 생성 성공", responseDto));
    }
    
    /**
     * 할 일 수정
     * PUT /api/todos/{id}
     */
    @PutMapping("/{id}")
    public ResponseEntity<ApiResponseDto<TodoResponseDto>> updateTodo(
            @PathVariable Long id,
            @Valid @RequestBody TodoRequestDto requestDto) {
        logger.info("할 일 수정 요청: ID = {}, 데이터 = {}", id, requestDto);
        
        Optional<Todo> updatedTodoOptional = todoService.updateTodo(
                id, 
                requestDto.getTitle(), 
                requestDto.getDescription(), 
                requestDto.getCompleted()
        );
        
        if (updatedTodoOptional.isPresent()) {
            TodoResponseDto responseDto = TodoResponseDto.from(updatedTodoOptional.get());
            return ResponseEntity.ok(ApiResponseDto.success("할 일 수정 성공", responseDto));
        } else {
            return ResponseEntity.status(HttpStatus.NOT_FOUND)
                    .body(ApiResponseDto.error("수정할 할 일을 찾을 수 없습니다. ID: " + id));
        }
    }
    
    /**
     * 할 일 완료 처리
     * PATCH /api/todos/{id}/complete
     */
    @PatchMapping("/{id}/complete")
    public ResponseEntity<ApiResponseDto<String>> markAsCompleted(@PathVariable Long id) {
        logger.info("할 일 완료 처리 요청: ID = {}", id);
        
        boolean success = todoService.markAsCompleted(id);
        if (success) {
            return ResponseEntity.ok(ApiResponseDto.success("할 일 완료 처리 성공", "ID: " + id));
        } else {
            return ResponseEntity.status(HttpStatus.NOT_FOUND)
                    .body(ApiResponseDto.error("완료 처리할 할 일을 찾을 수 없습니다. ID: " + id));
        }
    }
    
    /**
     * 할 일 삭제
     * DELETE /api/todos/{id}
     */
    @DeleteMapping("/{id}")
    public ResponseEntity<ApiResponseDto<String>> deleteTodo(@PathVariable Long id) {
        logger.info("할 일 삭제 요청: ID = {}", id);
        
        boolean success = todoService.deleteTodo(id);
        if (success) {
            return ResponseEntity.ok(ApiResponseDto.success("할 일 삭제 성공", "ID: " + id));
        } else {
            return ResponseEntity.status(HttpStatus.NOT_FOUND)
                    .body(ApiResponseDto.error("삭제할 할 일을 찾을 수 없습니다. ID: " + id));
        }
    }
    
    /**
     * 할 일 검색 (제목 기준)
     * GET /api/todos/search?keyword={keyword}
     */
    @GetMapping("/search")
    public ResponseEntity<ApiResponseDto<List<TodoResponseDto>>> searchTodos(@RequestParam String keyword) {
        logger.info("할 일 검색 요청: keyword = {}", keyword);
        
        List<Todo> todos = todoService.searchTodosByTitle(keyword);
        List<TodoResponseDto> todoResponseDtos = todos.stream()
                .map(TodoResponseDto::from)
                .collect(Collectors.toList());
        
        return ResponseEntity.ok(ApiResponseDto.success("할 일 검색 성공", todoResponseDtos));
    }
    
    /**
     * 통계 조회 (완료/미완료 개수)
     * GET /api/todos/stats
     */
    @GetMapping("/stats")
    public ResponseEntity<ApiResponseDto<Object>> getTodoStats() {
        logger.info("할 일 통계 조회 요청");
        
        long completedCount = todoService.getCompletedCount();
        long incompleteCount = todoService.getIncompleteCount();
        long totalCount = completedCount + incompleteCount;
        
        // 통계 데이터를 Map으로 구성
        var stats = new java.util.HashMap<String, Object>();
        stats.put("total", totalCount);
        stats.put("completed", completedCount);
        stats.put("incomplete", incompleteCount);
        stats.put("completionRate", totalCount > 0 ? (double) completedCount / totalCount * 100 : 0.0);
        
        return ResponseEntity.ok(ApiResponseDto.success("통계 조회 성공", stats));
    }
}