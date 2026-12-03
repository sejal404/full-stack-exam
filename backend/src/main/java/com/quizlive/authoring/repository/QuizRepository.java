package com.quizlive.authoring.repository;

import com.quizlive.authoring.entity.Quiz;
import com.quizlive.core.entity.User;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.UUID;

@Repository
public interface QuizRepository extends JpaRepository<Quiz, UUID> {
    Page<Quiz> findByHostAndDeletedFalseOrderByUpdatedAtDesc(User host, Pageable pageable);
    List<Quiz> findByDeletedFalseOrderByUpdatedAtDesc();
    long countByDeletedFalse();
}
