package com.example.todoapi.repository;

import com.example.todoapi.entity.Todo;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.stereotype.Repository;

import java.util.List;

@Repository
public interface TodoRepository extends JpaRepository<Todo, Long> {
    
    // 완료된 할 일 목록 조회
    List<Todo> findByCompletedTrue();
    
    // 미완료 할 일 목록 조회  
    List<Todo> findByCompletedFalse();
    
    // 제목으로 검색 (대소문자 무시)
    List<Todo> findByTitleContainingIgnoreCase(String title);
    
    // 완료 상태별 개수 조회
    long countByCompleted(Boolean completed);
    
    // 커스텀 쿼리: 최신 할 일 목록 (생성일 내림차순)
    @Query("SELECT t FROM Todo t ORDER BY t.createdAt DESC")
    List<Todo> findAllOrderByCreatedAtDesc();
}