package com.example.todoapi.auth.service;

import com.example.todoapi.auth.entity.UserSession;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.redis.core.RedisTemplate;
import org.springframework.stereotype.Service;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.TimeUnit;
import java.util.stream.Collectors;

@Service
@RequiredArgsConstructor
@Slf4j
public class SessionService {
    
    private final RedisTemplate<String, Object> redisTemplate;
    
    private static final String SESSION_KEY_PREFIX = "session:";
    private static final String USER_SESSIONS_KEY_PREFIX = "user:sessions:";
    private static final String BLACKLIST_KEY_PREFIX = "blacklist:";
    private static final long SESSION_EXPIRE_HOURS = 24;
    
    public String createSession(String username, String accessToken, String refreshToken,
                               String userAgent, String ipAddress) {
        String sessionId = UUID.randomUUID().toString();
        
        UserSession session = UserSession.builder()
                .sessionId(sessionId)
                .username(username)
                .accessToken(accessToken)
                .refreshToken(refreshToken)
                .loginTime(LocalDateTime.now())
                .lastAccessTime(LocalDateTime.now())
                .userAgent(userAgent)
                .ipAddress(ipAddress)
                .active(true)
                .build();
        
        String sessionKey = SESSION_KEY_PREFIX + sessionId;
        String userSessionsKey = USER_SESSIONS_KEY_PREFIX + username;
        
        redisTemplate.opsForValue().set(sessionKey, session, SESSION_EXPIRE_HOURS, TimeUnit.HOURS);
        redisTemplate.opsForSet().add(userSessionsKey, sessionId);
        redisTemplate.expire(userSessionsKey, SESSION_EXPIRE_HOURS, TimeUnit.HOURS);
        
        log.info("사용자 세션 생성: username={}, sessionId={}", username, sessionId);
        return sessionId;
    }
    
    public UserSession getSession(String sessionId) {
        String sessionKey = SESSION_KEY_PREFIX + sessionId;
        UserSession session = (UserSession) redisTemplate.opsForValue().get(sessionKey);
        
        if (session != null && session.isActive()) {
            session.updateLastAccess();
            redisTemplate.opsForValue().set(sessionKey, session, SESSION_EXPIRE_HOURS, TimeUnit.HOURS);
            return session;
        }
        
        return null;
    }
    
    public List<UserSession> getUserSessions(String username) {
        String userSessionsKey = USER_SESSIONS_KEY_PREFIX + username;
        Set<Object> sessionIds = redisTemplate.opsForSet().members(userSessionsKey);
        
        if (sessionIds == null) return List.of();
        
        return sessionIds.stream()
                .map(sessionId -> getSession((String) sessionId))
                .filter(session -> session != null && session.isActive())
                .collect(Collectors.toList());
    }
    
    public void invalidateSession(String sessionId) {
        String sessionKey = SESSION_KEY_PREFIX + sessionId;
        UserSession session = (UserSession) redisTemplate.opsForValue().get(sessionKey);
        
        if (session != null) {
            session.deactivate();
            redisTemplate.opsForValue().set(sessionKey, session, 1, TimeUnit.HOURS);
            
            String userSessionsKey = USER_SESSIONS_KEY_PREFIX + session.getUsername();
            redisTemplate.opsForSet().remove(userSessionsKey, sessionId);
            
            log.info("세션 무효화: sessionId={}, username={}", sessionId, session.getUsername());
        }
    }
    
    public void invalidateAllUserSessions(String username) {
        List<UserSession> sessions = getUserSessions(username);
        
        sessions.forEach(session -> invalidateSession(session.getSessionId()));
        
        String userSessionsKey = USER_SESSIONS_KEY_PREFIX + username;
        redisTemplate.delete(userSessionsKey);
        
        log.info("사용자의 모든 세션 무효화: username={}, 세션 수={}", username, sessions.size());
    }
    
    public void addToBlacklist(String token, long expireSeconds) {
        String blacklistKey = BLACKLIST_KEY_PREFIX + token;
        redisTemplate.opsForValue().set(blacklistKey, "blacklisted", expireSeconds, TimeUnit.SECONDS);
        log.info("토큰을 블랙리스트에 추가: token={}", token.substring(0, 10) + "...");
    }
    
    public boolean isBlacklisted(String token) {
        String blacklistKey = BLACKLIST_KEY_PREFIX + token;
        return redisTemplate.hasKey(blacklistKey);
    }
}