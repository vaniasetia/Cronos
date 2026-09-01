package com.cronos.repository;

import com.cronos.domain.JobExecution;
import com.cronos.domain.enums.ExecutionStatus;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.time.Instant;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

@Repository
public interface JobExecutionRepository extends JpaRepository<JobExecution, UUID> {

    List<JobExecution> findByJobIdOrderByCreatedAtDesc(UUID jobId);

    Page<JobExecution> findByStatus(ExecutionStatus status, Pageable pageable);

    Page<JobExecution> findAll(Pageable pageable);

    /**
     * Claim the next PENDING execution atomically using PostgreSQL's
     * SELECT ... FOR UPDATE SKIP LOCKED to prevent double-execution in distributed mode.
     */
    @Query(value = """
        SELECT * FROM job_executions e
        JOIN jobs j ON j.id = e.job_id
        WHERE e.status = 'PENDING'
          AND e.scheduled_for <= :now
        ORDER BY j.priority ASC, e.scheduled_for ASC
        LIMIT 1
        FOR UPDATE OF e SKIP LOCKED
        """, nativeQuery = true)
    Optional<JobExecution> claimNextPendingExecution(@Param("now") Instant now);

    /**
     * Find RUNNING executions held by workers that are now considered dead.
     */
    @Query("""
        SELECT e FROM JobExecution e
        WHERE e.status = 'RUNNING'
          AND e.worker.id IN :deadWorkerIds
        """)
    List<JobExecution> findRunningByWorkerIds(@Param("deadWorkerIds") List<UUID> deadWorkerIds);

    @Modifying
    @Query("""
        UPDATE JobExecution e
        SET e.status = 'PENDING', e.worker = null, e.startedAt = null
        WHERE e.id IN :ids
        """)
    int resetToPending(@Param("ids") List<UUID> ids);

    long countByJobIdAndStatus(UUID jobId, ExecutionStatus status);

    /**
     * Count failed attempts for a specific job to decide retry eligibility.
     */
    @Query("""
        SELECT COUNT(e) FROM JobExecution e
        WHERE e.job.id = :jobId
          AND e.status = 'FAILED'
          AND e.attemptNumber = :attemptNumber
        """)
    long countByJobIdAndAttemptNumber(@Param("jobId") UUID jobId,
                                      @Param("attemptNumber") int attemptNumber);

    @Modifying
    @Query("""
        UPDATE JobExecution e
        SET e.status = :status, e.finishedAt = :finishedAt, e.errorMessage = :error
        WHERE e.id = :id
        """)
    int updateStatus(@Param("id") UUID id,
                     @Param("status") ExecutionStatus status,
                     @Param("finishedAt") Instant finishedAt,
                     @Param("error") String error);
}
