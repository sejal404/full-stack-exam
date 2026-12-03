package com.quizlive.game.repository;

import com.quizlive.game.entity.Answer;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

@Repository
public interface AnswerRepository extends JpaRepository<Answer, UUID> {
    boolean existsByGameSessionIdAndParticipantIdAndQuestionId(UUID gameSessionId, UUID participantId, UUID questionId);
    Optional<Answer> findByGameSessionIdAndParticipantIdAndQuestionId(UUID gameSessionId, UUID participantId, UUID questionId);
    List<Answer> findByGameSessionIdAndQuestionId(UUID gameSessionId, UUID questionId);
    List<Answer> findByGameSessionId(UUID gameSessionId);
    List<Answer> findByParticipantId(UUID participantId);
    long countByGameSessionIdAndQuestionId(UUID gameSessionId, UUID questionId);
}
