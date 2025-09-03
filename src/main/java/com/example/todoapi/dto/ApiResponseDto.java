package com.example.todoapi.dto;

import com.fasterxml.jackson.annotation.JsonFormat;
import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.LocalDateTime;

@Data
@NoArgsConstructor
@AllArgsConstructor
public class ApiResponseDto<T> {
    
    private boolean success;
    private String message;
    private T data;
    
    @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss")
    private LocalDateTime timestamp = LocalDateTime.now();
    
    // 성공 응답 정적 팩토리 메서드
    public static <T> ApiResponseDto<T> success(T data) {
        ApiResponseDto<T> response = new ApiResponseDto<>();
        response.success = true;
        response.message = "성공";
        response.data = data;
        return response;
    }
    
    public static <T> ApiResponseDto<T> success(String message, T data) {
        ApiResponseDto<T> response = new ApiResponseDto<>();
        response.success = true;
        response.message = message;
        response.data = data;
        return response;
    }
    
    // 실패 응답 정적 팩토리 메서드
    public static <T> ApiResponseDto<T> error(String message) {
        ApiResponseDto<T> response = new ApiResponseDto<>();
        response.success = false;
        response.message = message;
        response.data = null;
        return response;
    }
    
    public static <T> ApiResponseDto<T> error(String message, T data) {
        ApiResponseDto<T> response = new ApiResponseDto<>();
        response.success = false;
        response.message = message;
        response.data = data;
        return response;
    }
}