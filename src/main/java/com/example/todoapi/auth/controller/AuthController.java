package com.example.todoapi.auth.controller;

import com.example.todoapi.auth.dto.LoginRequestDto;
import com.example.todoapi.auth.dto.LoginResponseDto;
import com.example.todoapi.auth.entity.UserSession;
import com.example.todoapi.auth.service.SessionService;
import com.example.todoapi.dto.ApiResponseDto;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.UUID;

@RestController
@RequestMapping("/api/auth")
@RequiredArgsConstructor
@Slf4j
public class AuthController {
    
    private final SessionService sessionService;
    
    @PostMapping("/login")
    public ResponseEntity<ApiResponseDto<LoginResponseDto>> login(
            @Valid @RequestBody LoginRequestDto loginRequest,
            HttpServletRequest request) {
        
        log.info("로그인 요청: username={}", loginRequest.getUsername());
        
        // 실제 프로젝트에서는 인증 로직 구현 필요
        if (!"admin".equals(loginRequest.getUsername()) || !"password".equals(loginRequest.getPassword())) {
            return ResponseEntity.badRequest().body(
                    ApiResponseDto.error("잘못된 사용자명 또는 비밀번호입니다")
            );
        }
        
        // JWT 토큰 생성 (실제로는 JWT 라이브러리 사용)
        String accessToken = "access_token_" + UUID.randomUUID().toString();
        String refreshToken = "refresh_token_" + UUID.randomUUID().toString();
        
        String userAgent = request.getHeader("User-Agent");
        String ipAddress = getClientIpAddress(request);
        
        String sessionId = sessionService.createSession(
                loginRequest.getUsername(),
                accessToken,
                refreshToken,
                userAgent,
                ipAddress
        );
        
        LoginResponseDto response = LoginResponseDto.of(
                accessToken,
                refreshToken,
                3600, // 1시간
                loginRequest.getUsername()
        );
        
        return ResponseEntity.ok(
                ApiResponseDto.success("로그인 성공", response)
        );
    }
    
    @PostMapping("/logout/{sessionId}")
    public ResponseEntity<ApiResponseDto<Void>> logout(@PathVariable String sessionId) {
        log.info("로그아웃 요청: sessionId={}", sessionId);
        
        sessionService.invalidateSession(sessionId);
        
        return ResponseEntity.ok(
                ApiResponseDto.success("로그아웃 성공", null)
        );
    }
    
    @GetMapping("/sessions/{username}")
    public ResponseEntity<ApiResponseDto<List<UserSession>>> getUserSessions(@PathVariable String username) {
        log.info("사용자 세션 조회: username={}", username);
        
        List<UserSession> sessions = sessionService.getUserSessions(username);
        
        return ResponseEntity.ok(
                ApiResponseDto.success("사용자 세션 조회 성공", sessions)
        );
    }
    
    @PostMapping("/logout-all/{username}")
    public ResponseEntity<ApiResponseDto<Void>> logoutAll(@PathVariable String username) {
        log.info("모든 세션 로그아웃 요청: username={}", username);
        
        sessionService.invalidateAllUserSessions(username);
        
        return ResponseEntity.ok(
                ApiResponseDto.success("모든 세션 로그아웃 성공", null)
        );
    }
    
    @PostMapping("/blacklist/{token}")
    public ResponseEntity<ApiResponseDto<Void>> addToBlacklist(@PathVariable String token) {
        log.info("토큰 블랙리스트 추가 요청");
        
        sessionService.addToBlacklist(token, 3600); // 1시간
        
        return ResponseEntity.ok(
                ApiResponseDto.success("토큰이 블랙리스트에 추가되었습니다", null)
        );
    }
    
    @GetMapping("/blacklist/check/{token}")
    public ResponseEntity<ApiResponseDto<Boolean>> checkBlacklist(@PathVariable String token) {
        log.info("토큰 블랙리스트 확인 요청");
        
        boolean isBlacklisted = sessionService.isBlacklisted(token);
        
        return ResponseEntity.ok(
                ApiResponseDto.success("토큰 블랙리스트 확인 완료", isBlacklisted)
        );
    }
    
    private String getClientIpAddress(HttpServletRequest request) {
        String[] headers = {"X-Forwarded-For", "X-Real-IP", "Proxy-Client-IP", 
                           "WL-Proxy-Client-IP", "HTTP_CLIENT_IP", "HTTP_X_FORWARDED_FOR"};
        
        for (String header : headers) {
            String ip = request.getHeader(header);
            if (ip != null && !ip.isEmpty() && !"unknown".equalsIgnoreCase(ip)) {
                return ip.split(",")[0];
            }
        }
        
        return request.getRemoteAddr();
    }
}