package com.example.todoapi.controller;

import com.example.todoapi.dto.TodoRequestDto;
import com.example.todoapi.entity.Todo;
import com.example.todoapi.service.TodoService;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.boot.test.mock.mockito.MockBean;
import org.springframework.http.MediaType;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;

import java.util.Arrays;
import java.util.List;
import java.util.Optional;

import static org.mockito.ArgumentMatchers.*;
import static org.mockito.BDDMockito.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultHandlers.print;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@WebMvcTest(TodoController.class)
@ActiveProfiles("test")
@DisplayName("TodoController 통합 테스트")
class TodoControllerTest {

    @Autowired
    private MockMvc mockMvc;
    
    @Autowired
    private ObjectMapper objectMapper;
    
    @MockBean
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
    @DisplayName("GET /api/todos - 전체 할 일 목록 조회 성공")
    void getAllTodos_Success() throws Exception {
        // given
        List<Todo> todos = Arrays.asList(todo1, todo2);
        given(todoService.getAllTodos()).willReturn(todos);
        
        // when & then
        mockMvc.perform(get("/api/todos")
                .contentType(MediaType.APPLICATION_JSON))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success").value(true))
                .andExpected(jsonPath("$.data").isArray())
                .andExpect(jsonPath("$.data.length()").value(2))
                .andExpected(jsonPath("$.data[0].title").value("할 일 1"))
                .andExpected(jsonPath("$.data[1].title").value("할 일 2"))
                .andDo(print());
        
        verify(todoService).getAllTodos();
    }
    
    @Test
    @DisplayName("GET /api/todos/{id} - ID로 할 일 조회 성공")
    void getTodoById_Success() throws Exception {
        // given
        given(todoService.getTodoById(1L)).willReturn(Optional.of(todo1));
        
        // when & then
        mockMvc.perform(get("/api/todos/1")
                .contentType(MediaType.APPLICATION_JSON))
                .andExpect(status().isOk())
                .andExpected(jsonPath("$.success").value(true))
                .andExpected(jsonPath("$.data.title").value("할 일 1"))
                .andExpected(jsonPath("$.data.description").value("설명 1"))
                .andDo(print());
        
        verify(todoService).getTodoById(1L);
    }
    
    @Test
    @DisplayName("GET /api/todos/{id} - 존재하지 않는 할 일 조회 시 404")
    void getTodoById_NotFound() throws Exception {
        // given
        given(todoService.getTodoById(999L)).willReturn(Optional.empty());
        
        // when & then
        mockMvc.perform(get("/api/todos/999")
                .contentType(MediaType.APPLICATION_JSON))
                .andExpect(status().isNotFound())
                .andExpected(jsonPath("$.success").value(false))
                .andExpected(jsonPath("$.message").value("할 일을 찾을 수 없습니다."))
                .andDo(print());
        
        verify(todoService).getTodoById(999L);
    }
    
    @Test
    @DisplayName("POST /api/todos - 새 할 일 생성 성공")
    void createTodo_Success() throws Exception {
        // given
        TodoRequestDto requestDto = new TodoRequestDto();
        requestDto.setTitle("새 할 일");
        requestDto.setDescription("새 설명");
        
        Todo createdTodo = new Todo("새 할 일", "새 설명");
        createdTodo.setId(3L);
        
        given(todoService.createTodo("새 할 일", "새 설명")).willReturn(createdTodo);
        
        // when & then
        mockMvc.perform(post("/api/todos")
                .contentType(MediaType.APPLICATION_JSON)
                .content(objectMapper.writeValueAsString(requestDto)))
                .andExpect(status().isCreated())
                .andExpected(jsonPath("$.success").value(true))
                .andExpected(jsonPath("$.data.title").value("새 할 일"))
                .andExpected(jsonPath("$.data.description").value("새 설명"))
                .andDo(print());
        
        verify(todoService).createTodo("새 할 일", "새 설명");
    }
    
    @Test
    @DisplayName("POST /api/todos - 제목 없이 생성 시 400")
    void createTodo_ValidationError() throws Exception {
        // given
        TodoRequestDto requestDto = new TodoRequestDto();
        requestDto.setDescription("설명만 있음");
        
        // when & then
        mockMvc.perform(post("/api/todos")
                .contentType(MediaType.APPLICATION_JSON)
                .content(objectMapper.writeValueAsString(requestDto)))
                .andExpect(status().isBadRequest())
                .andDo(print());
    }
    
    @Test
    @DisplayName("PUT /api/todos/{id} - 할 일 수정 성공")
    void updateTodo_Success() throws Exception {
        // given
        TodoRequestDto requestDto = new TodoRequestDto();
        requestDto.setTitle("수정된 할 일");
        requestDto.setDescription("수정된 설명");
        requestDto.setCompleted(true);
        
        Todo updatedTodo = new Todo("수정된 할 일", "수정된 설명");
        updatedTodo.setId(1L);
        updatedTodo.markAsCompleted();
        
        given(todoService.updateTodo(eq(1L), eq("수정된 할 일"), eq("수정된 설명"), eq(true)))
                .willReturn(Optional.of(updatedTodo));
        
        // when & then
        mockMvc.perform(put("/api/todos/1")
                .contentType(MediaType.APPLICATION_JSON)
                .content(objectMapper.writeValueAsString(requestDto)))
                .andExpect(status().isOk())
                .andExpected(jsonPath("$.success").value(true))
                .andExpected(jsonPath("$.data.title").value("수정된 할 일"))
                .andExpected(jsonPath("$.data.completed").value(true))
                .andDo(print());
        
        verify(todoService).updateTodo(1L, "수정된 할 일", "수정된 설명", true);
    }
    
    @Test
    @DisplayName("PUT /api/todos/{id} - 존재하지 않는 할 일 수정 시 404")
    void updateTodo_NotFound() throws Exception {
        // given
        TodoRequestDto requestDto = new TodoRequestDto();
        requestDto.setTitle("수정된 할 일");
        
        given(todoService.updateTodo(eq(999L), any(), any(), any()))
                .willReturn(Optional.empty());
        
        // when & then
        mockMvc.perform(put("/api/todos/999")
                .contentType(MediaType.APPLICATION_JSON)
                .content(objectMapper.writeValueAsString(requestDto)))
                .andExpect(status().isNotFound())
                .andExpected(jsonPath("$.success").value(false))
                .andDo(print());
        
        verify(todoService).updateTodo(eq(999L), any(), any(), any());
    }
    
    @Test
    @DisplayName("PATCH /api/todos/{id}/complete - 할 일 완료 처리 성공")
    void markAsCompleted_Success() throws Exception {
        // given
        given(todoService.markAsCompleted(1L)).willReturn(true);
        
        // when & then
        mockMvc.perform(patch("/api/todos/1/complete")
                .contentType(MediaType.APPLICATION_JSON))
                .andExpect(status().isOk())
                .andExpected(jsonPath("$.success").value(true))
                .andExpected(jsonPath("$.message").value("할 일이 완료되었습니다."))
                .andDo(print());
        
        verify(todoService).markAsCompleted(1L);
    }
    
    @Test
    @DisplayName("DELETE /api/todos/{id} - 할 일 삭제 성공")
    void deleteTodo_Success() throws Exception {
        // given
        given(todoService.deleteTodo(1L)).willReturn(true);
        
        // when & then
        mockMvc.perform(delete("/api/todos/1")
                .contentType(MediaType.APPLICATION_JSON))
                .andExpect(status().isOk())
                .andExpected(jsonPath("$.success").value(true))
                .andExpected(jsonPath("$.message").value("할 일이 삭제되었습니다."))
                .andDo(print());
        
        verify(todoService).deleteTodo(1L);
    }
    
    @Test
    @DisplayName("GET /api/todos/search - 제목으로 할 일 검색 성공")
    void searchTodos_Success() throws Exception {
        // given
        String keyword = "할 일";
        List<Todo> searchResult = Arrays.asList(todo1, todo2);
        given(todoService.searchTodosByTitle(keyword)).willReturn(searchResult);
        
        // when & then
        mockMvc.perform(get("/api/todos/search")
                .param("keyword", keyword)
                .contentType(MediaType.APPLICATION_JSON))
                .andExpect(status().isOk())
                .andExpected(jsonPath("$.success").value(true))
                .andExpected(jsonPath("$.data").isArray())
                .andExpected(jsonPath("$.data.length()").value(2))
                .andDo(print());
        
        verify(todoService).searchTodosByTitle(keyword);
    }
    
    @Test
    @DisplayName("GET /api/todos/stats - 통계 조회 성공")
    void getStats_Success() throws Exception {
        // given
        given(todoService.getCompletedCount()).willReturn(5L);
        given(todoService.getIncompleteCount()).willReturn(3L);
        
        // when & then
        mockMvc.perform(get("/api/todos/stats")
                .contentType(MediaType.APPLICATION_JSON))
                .andExpect(status().isOk())
                .andExpected(jsonPath("$.success").value(true))
                .andExpected(jsonPath("$.data.completedCount").value(5))
                .andExpected(jsonPath("$.data.incompleteCount").value(3))
                .andExpected(jsonPath("$.data.totalCount").value(8))
                .andDo(print());
        
        verify(todoService).getCompletedCount();
        verify(todoService).getIncompleteCount();
    }
}