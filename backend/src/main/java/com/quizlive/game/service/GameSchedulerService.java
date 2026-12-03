package com.quizlive.game.service;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.scheduling.TaskScheduler;
import org.springframework.stereotype.Service;

import java.time.Instant;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ScheduledFuture;

@Service
@RequiredArgsConstructor
@Slf4j
public class GameSchedulerService {

    private final TaskScheduler taskScheduler;
    private final Map<UUID, ScheduledFuture<?>> scheduledTasks = new ConcurrentHashMap<>();

    public void scheduleAt(UUID gameId, long deadlineEpochMs, Runnable task) {
        cancel(gameId);
        ScheduledFuture<?> future = taskScheduler.schedule(() -> {
            try {
                task.run();
            } catch (Exception e) {
                log.error("Error in scheduled game phase transition for game {}: {}", gameId, e.getMessage(), e);
            }
        }, Instant.ofEpochMilli(deadlineEpochMs));
        scheduledTasks.put(gameId, future);
    }

    public void cancel(UUID gameId) {
        ScheduledFuture<?> existing = scheduledTasks.remove(gameId);
        if (existing != null) {
            existing.cancel(false);
        }
    }
}
