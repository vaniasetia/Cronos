package com.cronos.domain;

import com.cronos.domain.enums.JobStatus;
import com.cronos.domain.enums.JobType;
import io.hypersistence.utils.hibernate.type.json.JsonType;
import jakarta.persistence.*;
import lombok.*;
import org.hibernate.annotations.Type;
import org.hibernate.annotations.UpdateTimestamp;

import java.time.Instant;
import java.util.Map;
import java.util.UUID;

@Entity
@Table(name = "jobs")
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class Job {

    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    private UUID id;

    @Column(nullable = false)
    private String name;

    @Column(columnDefinition = "TEXT")
    private String description;

    @Enumerated(EnumType.STRING)
    @Column(name = "job_type", nullable = false, length = 20)
    private JobType jobType;

    @Column(name = "cron_expression", length = 100)
    private String cronExpression;

    @Column(name = "scheduled_at")
    private Instant scheduledAt;

    @Column(name = "next_run_at")
    private Instant nextRunAt;

    /**
     * Priority: 1 = highest, 10 = lowest.
     * Jobs with lower numeric priority values are executed first.
     */
    @Column(nullable = false)
    @Builder.Default
    private int priority = 5;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    @Builder.Default
    private JobStatus status = JobStatus.ACTIVE;

    /**
     * Shell command to execute (e.g. "python /scripts/report.py --date today").
     */
    @Column(nullable = false, columnDefinition = "TEXT")
    private String command;

    @Column(name = "max_retries", nullable = false)
    @Builder.Default
    private int maxRetries = 3;

    @Column(name = "retry_delay_sec", nullable = false)
    @Builder.Default
    private int retryDelaySec = 60;

    @Column(name = "timeout_sec", nullable = false)
    @Builder.Default
    private int timeoutSec = 300;

    /**
     * Arbitrary JSON payload passed to the shell command via environment variable CRONOS_PAYLOAD.
     */
    @Type(JsonType.class)
    @Column(columnDefinition = "jsonb")
    private Map<String, Object> payload;

    @Column(name = "created_at", nullable = false, updatable = false)
    @Builder.Default
    private Instant createdAt = Instant.now();

    @UpdateTimestamp
    @Column(name = "updated_at", nullable = false)
    private Instant updatedAt;
}
