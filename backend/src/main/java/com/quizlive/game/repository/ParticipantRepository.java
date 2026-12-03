package com.quizlive.game.repository;

import com.quizlive.game.entity.Participant;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

@Repository
public interface ParticipantRepository extends JpaRepository<Participant, UUID> {
    List<Participant> findByGameSessionIdOrderByScoreDescJoinedAtAsc(UUID gameSessionId);
    Optional<Participant> findByReconnectToken(String reconnectToken);
    Optional<Participant> findByIdAndGameSessionId(UUID id, UUID gameSessionId);
    long countByGameSessionId(UUID gameSessionId);
    long countByGameSessionIdAndConnectedTrue(UUID gameSessionId);
    List<Participant> findByUserIdOrderByJoinedAtDesc(UUID userId);
}
