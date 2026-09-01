package com.cronos.service;

import com.cronos.domain.JobExecution;
import com.cronos.domain.enums.ExecutionStatus;
import com.cronos.domain.enums.WorkerStatus;
import com.cronos.repository.JobExecutionRepository;
import com.cronos.repository.WorkerRepository;
import jakarta.transaction.Transactional;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Service;

import java.time.Instant;
import java.util.List;
import java.util.UUID;

/**
 * Dual responsibility:
 * 1. Send this node's heartbeat to the DB every ${cronos.worker.heartbeat-interval-ms}.
 * 2. Detect dead workers and recover their stuck RUNNING executions back to PENDING.
 */
@Service
@RequiredArgsConstructor
@Slf4j
public class HeartbeatService {

    private final WorkerService workerService;
    private final WorkerRepository workerRepository;
    private final JobExecutionRepository jobExecutionRepository;

    @Value("${cronos.worker.dead-threshold-seconds:30}")
    private long deadThresholdSeconds;

    /**
     * Send this node's heartbeat every 10 seconds.
     */
    @Scheduled(fixedDelayString = "${cronos.worker.heartbeat-interval-ms:10000}")
    public void sendHeartbeat() {
        workerService.sendHeartbeat();
    }

    /**
     * Scan for dead workers every 15 seconds and recover their executions.
     */
    @Scheduled(fixedDelay = 15_000)
    @Transactional
    public void detectAndRecoverDeadWorkers() {
        Instant threshold = Instant.now().minusSeconds(deadThresholdSeconds);
        var deadWorkers = workerRepository.findDeadWorkers(threshold);

        if (deadWorkers.isEmpty()) {
            return;
        }

        List<UUID> deadIds = deadWorkers.stream().map(w -> w.getId()).toList();
        log.warn("Detected {} dead worker(s): {}", deadIds.size(), deadIds);

        // Mark workers as DEAD
        workerRepository.markAsDead(deadIds);

        // Find their RUNNING executions and reset to PENDING for re-pickup
        List<JobExecution> stuck = jobExecutionRepository.findRunningByWorkerIds(deadIds);
        if (!stuck.isEmpty()) {
            List<UUID> stuckIds = stuck.stream().map(JobExecution::getId).toList();
            int recovered = jobExecutionRepository.resetToPending(stuckIds);
            log.warn("Recovered {} stuck execution(s) back to PENDING", recovered);
        }
    }
}
