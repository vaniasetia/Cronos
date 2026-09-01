package com.cronos.repository;

import com.cronos.domain.Worker;
import com.cronos.domain.enums.WorkerStatus;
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
public interface WorkerRepository extends JpaRepository<Worker, UUID> {

    Optional<Worker> findByHostName(String hostName);

    List<Worker> findByStatus(WorkerStatus status);

    /**
     * Find workers whose last heartbeat is older than the given threshold — considered dead.
     */
    @Query("SELECT w FROM Worker w WHERE w.status = 'ACTIVE' AND w.lastHeartbeat < :threshold")
    List<Worker> findDeadWorkers(@Param("threshold") Instant threshold);

    @Modifying
    @Query("UPDATE Worker w SET w.lastHeartbeat = :now WHERE w.id = :id")
    int updateHeartbeat(@Param("id") UUID id, @Param("now") Instant now);

    @Modifying
    @Query("UPDATE Worker w SET w.status = 'DEAD' WHERE w.id IN :ids")
    int markAsDead(@Param("ids") List<UUID> ids);
}
