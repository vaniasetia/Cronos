package com.cronos.domain;

import com.cronos.domain.enums.WorkerStatus;
import jakarta.persistence.*;
import lombok.*;

import java.time.Instant;
import java.util.UUID;

@Entity
@Table(name = "workers")
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class Worker {

    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    private UUID id;

    @Column(name = "host_name", nullable = false)
    private String hostName;

    @Column(name = "ip_address", length = 45)
    private String ipAddress;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    @Builder.Default
    private WorkerStatus status = WorkerStatus.ACTIVE;

    @Column(name = "max_threads", nullable = false)
    @Builder.Default
    private int maxThreads = 10;

    @Column(name = "last_heartbeat", nullable = false)
    @Builder.Default
    private Instant lastHeartbeat = Instant.now();

    @Column(name = "registered_at", nullable = false, updatable = false)
    @Builder.Default
    private Instant registeredAt = Instant.now();
}
