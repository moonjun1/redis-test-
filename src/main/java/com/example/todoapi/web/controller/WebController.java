package com.example.todoapi.web.controller;

import com.example.todoapi.dto.TodoResponseDto;
import com.example.todoapi.entity.Todo;
import com.example.todoapi.monitoring.dto.CacheStatsDto;
import com.example.todoapi.monitoring.service.CacheMonitoringService;
import com.example.todoapi.service.TodoService;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;

import java.util.List;

@Controller
@RequiredArgsConstructor
public class WebController {
    
    private final TodoService todoService;
    private final CacheMonitoringService cacheMonitoringService;
    
    @GetMapping("/")
    public String index(Model model) {
        List<Todo> todos = todoService.getAllTodos();
        List<TodoResponseDto> todoResponses = todos.stream()
                .map(TodoResponseDto::from)
                .toList();
        
        CacheStatsDto cacheStats = cacheMonitoringService.getCacheStats();
        
        model.addAttribute("todos", todoResponses);
        model.addAttribute("cacheStats", cacheStats);
        
        return "index";
    }
    
    @GetMapping("/dashboard")
    public String dashboard(Model model) {
        CacheStatsDto cacheStats = cacheMonitoringService.getCacheStats();
        model.addAttribute("cacheStats", cacheStats);
        
        return "dashboard";
    }
    
    @GetMapping("/todos")
    public String todos(Model model) {
        List<Todo> todos = todoService.getAllTodos();
        List<TodoResponseDto> todoResponses = todos.stream()
                .map(TodoResponseDto::from)
                .toList();
        
        model.addAttribute("todos", todoResponses);
        
        return "todos";
    }
    
    @GetMapping("/notifications")
    public String notifications() {
        return "notifications";
    }
}