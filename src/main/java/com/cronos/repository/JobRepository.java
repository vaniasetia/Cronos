package com.cronos.repository;

import com.cronos.domain.Job;
import com.cronos.domain.enums.JobStatus;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.time.Instant;
import java.util.List;
import java.util.UUID;

@Repository
public interface JobRepository extends JpaRepository<Job, UUID> {

    /**
     * Find all jobs that are due to run: status ACTIVE and next_run_at <= now.
     * Ordered by priority ASC (1 = highest) then by next_run_at ASC.
     */
    @Query("""
        SELECT j FROM Job j
        WHERE j.status = 'ACTIVE'
          AND j.nextRunAt <= :now
        ORDER BY j.priority ASC, j.nextRunAt ASC
        LIMIT :limit
        """)
    List<Job> findDueJobs(@Param("now") Instant now, @Param("limit") int limit);

    List<Job> findByStatus(JobStatus status);

    @Modifying
    @Query("UPDATE Job j SET j.status = :status, j.updatedAt = :now WHERE j.id = :id")
    int updateStatus(@Param("id") UUID id,
                     @Param("status") JobStatus status,
                     @Param("now") Instant now);

    @Modifying
    @Query("UPDATE Job j SET j.nextRunAt = :nextRunAt, j.updatedAt = :now WHERE j.id = :id")
    int updateNextRunAt(@Param("id") UUID id,
                        @Param("nextRunAt") Instant nextRunAt,
                        @Param("now") Instant now);
}
