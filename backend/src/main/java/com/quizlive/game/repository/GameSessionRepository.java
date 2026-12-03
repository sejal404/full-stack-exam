package com.quizlive.game.repository;

import com.quizlive.game.entity.GameSession;
import com.quizlive.game.model.GamePhase;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

@Repository
public interface GameSessionRepository extends JpaRepository<GameSession, UUID> {
    Optional<GameSession> findByPin(String pin);
    boolean existsByPin(String pin);
    List<GameSession> findByHostIdOrderByCreatedAtDesc(UUID hostId);
    List<GameSession> findByHostIdAndPhaseNot(UUID hostId, GamePhase phase);
    List<GameSession> findAllByOrderByCreatedAtDesc();
    long countByPhaseNot(GamePhase phase);
}
