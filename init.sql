-- todoapp 데이터베이스가 없다면 생성
CREATE DATABASE IF NOT EXISTS todoapp;
USE todoapp;

-- 초기 테스트 데이터는 Spring Boot가 테이블 생성 후 추가 예정
-- (data.sql 파일 또는 @PostConstruct 사용)