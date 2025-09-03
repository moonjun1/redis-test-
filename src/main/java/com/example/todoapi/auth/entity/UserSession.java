package com.example.todoapi.auth.entity;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.io.Serializable;
import java.time.LocalDateTime;

@Data
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class UserSession implements Serializable {
    
    private String sessionId;
    private String username;
    private String accessToken;
    private String refreshToken;
    private LocalDateTime loginTime;
    private LocalDateTime lastAccessTime;
    private String userAgent;
    private String ipAddress;
    private boolean active;
    
    public void updateLastAccess() {
        this.lastAccessTime = LocalDateTime.now();
    }
    
    public void deactivate() {
        this.active = false;
    }
}