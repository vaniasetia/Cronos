package com.cronos.service;

import com.cronos.domain.Worker;
import com.cronos.domain.enums.WorkerStatus;
import com.cronos.dto.WorkerResponse;
import com.cronos.repository.WorkerRepository;
import jakarta.annotation.PostConstruct;
import jakarta.transaction.Transactional;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;

import java.net.InetAddress;
import java.time.Instant;
import java.util.List;
import java.util.UUID;

/**
 * Manages the lifecycle of the current worker node: registration and heartbeat.
 */
@Service
@RequiredArgsConstructor
@Slf4j
public class WorkerService {

    private final WorkerRepository workerRepository;

    @Value("${cronos.worker.thread-pool-size:10}")
    private int maxThreads;

    /** The UUID of this worker node in the DB — set on startup. */
    private UUID currentWorkerId;

    @PostConstruct
    public void registerSelf() {
        try {
            InetAddress local = InetAddress.getLocalHost();
            String hostName = local.getHostName();
            String ipAddress = local.getHostAddress();

            Worker worker = workerRepository.findByHostName(hostName)
                    .map(existing -> {
                        existing.setStatus(WorkerStatus.ACTIVE);
                        existing.setLastHeartbeat(Instant.now());
                        existing.setMaxThreads(maxThreads);
                        return existing;
                    })
                    .orElseGet(() -> Worker.builder()
                            .hostName(hostName)
                            .ipAddress(ipAddress)
                            .maxThreads(maxThreads)
                            .status(WorkerStatus.ACTIVE)
                            .build());

            Worker saved = workerRepository.save(worker);
            this.currentWorkerId = saved.getId();
            log.info("Worker registered — id={}, host={}, ip={}", currentWorkerId, hostName, ipAddress);
        } catch (Exception ex) {
            log.error("Failed to register worker node", ex);
        }
    }

    @Transactional
    public void sendHeartbeat() {
        if (currentWorkerId != null) {
            int updated = workerRepository.updateHeartbeat(currentWorkerId, Instant.now());
            if (updated == 0) {
                log.warn("Heartbeat update returned 0 rows — re-registering");
                registerSelf();
            }
        }
    }

    public UUID getCurrentWorkerId() {
        return currentWorkerId;
    }

    public Worker getCurrentWorker() {
        return workerRepository.findById(currentWorkerId)
                .orElseThrow(() -> new IllegalStateException("Current worker not found"));
    }

    public List<WorkerResponse> listWorkers() {
        return workerRepository.findAll().stream()
                .map(WorkerResponse::fromEntity)
                .toList();
    }

    public WorkerResponse getWorker(UUID id) {
        return workerRepository.findById(id)
                .map(WorkerResponse::fromEntity)
                .orElseThrow();
    }
}
