package com.cronos.service;

import com.cronos.domain.Job;
import com.cronos.domain.JobExecution;
import com.cronos.domain.Worker;
import com.cronos.domain.enums.ExecutionStatus;
import com.cronos.domain.enums.JobStatus;
import com.cronos.domain.enums.JobType;
import com.cronos.executor.JobExecutorTask;
import com.cronos.repository.JobExecutionRepository;
import com.cronos.repository.JobRepository;
import com.cronos.scheduler.TriggerEvaluator;
import com.fasterxml.jackson.databind.ObjectMapper;
import jakarta.transaction.Transactional;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Service;

import java.time.Instant;
import java.util.List;
import java.util.concurrent.Executor;
import java.util.concurrent.RejectedExecutionException;

/**
 * The scheduler loop: every ${cronos.scheduler.poll-interval-ms} milliseconds,
 * queries for due jobs, creates execution records, and submits them to the worker pool.
 *
 * <p>For distributed deployments: multiple nodes run this loop simultaneously.
 * Race conditions are prevented by PostgreSQL's SELECT ... FOR UPDATE SKIP LOCKED
 * in the execution claim query ({@link JobExecutionRepository#claimNextPendingExecution}).
 */
@Service
@Slf4j
public class SchedulerService {

    private final JobRepository jobRepository;
    private final JobExecutionRepository executionRepository;
    private final WorkerService workerService;
    private final TriggerEvaluator triggerEvaluator;
    private final ObjectMapper objectMapper;
    private final Executor jobExecutorPool;

    public SchedulerService(JobRepository jobRepository,
                            JobExecutionRepository executionRepository,
                            WorkerService workerService,
                            TriggerEvaluator triggerEvaluator,
                            ObjectMapper objectMapper,
                            @Qualifier("jobExecutorPool") Executor jobExecutorPool) {
        this.jobRepository = jobRepository;
        this.executionRepository = executionRepository;
        this.workerService = workerService;
        this.triggerEvaluator = triggerEvaluator;
        this.objectMapper = objectMapper;
        this.jobExecutorPool = jobExecutorPool;
    }

    @Value("${cronos.scheduler.max-jobs-per-poll:50}")
    private int maxJobsPerPoll;

    /**
     * Phase 1: Scan for ACTIVE jobs whose next_run_at has arrived.
     * Create PENDING execution records and advance their next_run_at.
     * Runs every poll-interval-ms.
     */
    @Scheduled(fixedDelayString = "${cronos.scheduler.poll-interval-ms:5000}")
    @Transactional
    public void enqueuesDueJobs() {
        Instant now = Instant.now();
        List<Job> dueJobs = jobRepository.findDueJobs(now, maxJobsPerPoll);

        if (dueJobs.isEmpty()) return;

        log.debug("Found {} due job(s) at {}", dueJobs.size(), now);

        for (Job job : dueJobs) {
            try {
                // Create a PENDING execution record
                JobExecution execution = JobExecution.builder()
                        .job(job)
                        .status(ExecutionStatus.PENDING)
                        .attemptNumber(1)
                        .scheduledFor(now)
                        .build();
                executionRepository.save(execution);

                // Advance next_run_at for CRON jobs; cancel ONE_TIME jobs
                advanceJob(job, now);

            } catch (Exception ex) {
                log.error("Failed to enqueue job '{}': {}", job.getId(), ex.getMessage(), ex);
            }
        }
    }

    /**
     * Phase 2: Dispatch PENDING executions to the thread pool.
     * Uses SELECT ... FOR UPDATE SKIP LOCKED for distributed safety.
     * Runs every 1 second to stay responsive.
     */
    @Scheduled(fixedDelay = 1_000)
    @Transactional
    public void dispatchPendingExecutions() {
        Worker worker = null;
        try {
            worker = workerService.getCurrentWorker();
        } catch (Exception ex) {
            log.warn("Worker not yet registered; skipping dispatch cycle.");
            return;
        }

        final Worker finalWorker = worker;
        Instant now = Instant.now();

        // Claim and dispatch up to maxJobsPerPoll executions per cycle
        for (int i = 0; i < maxJobsPerPoll; i++) {
            var optExecution = executionRepository.claimNextPendingExecution(now);
            if (optExecution.isEmpty()) break;

            JobExecution execution = optExecution.get();
            Job job = execution.getJob();

            try {
                jobExecutorPool.execute(new JobExecutorTask(
                        job, execution, finalWorker,
                        executionRepository, jobRepository,
                        triggerEvaluator, objectMapper));
                log.debug("Dispatched execution {} for job '{}'", execution.getId(), job.getName());
            } catch (RejectedExecutionException rex) {
                log.warn("Thread pool full — execution {} will retry next cycle", execution.getId());
                // Leave it in PENDING; it will be picked up next cycle
                break;
            }
        }
    }

    /**
     * Trigger an immediate run of a job regardless of its schedule.
     */
    @Transactional
    public void triggerNow(Job job) {
        JobExecution execution = JobExecution.builder()
                .job(job)
                .status(ExecutionStatus.PENDING)
                .attemptNumber(1)
                .scheduledFor(Instant.now())
                .build();
        executionRepository.save(execution);
        log.info("Manual trigger created for job '{}'", job.getId());
    }

    // ── private helpers ────────────────────────────────────────────────────────

    private void advanceJob(Job job, Instant now) {
        if (job.getJobType() == JobType.CRON) {
            triggerEvaluator.nextCronTime(job.getCronExpression(), now)
                    .ifPresentOrElse(
                            next -> jobRepository.updateNextRunAt(job.getId(), next, now),
                            () -> log.error("Cannot compute next cron time for job '{}'", job.getId())
                    );
        } else {
            // ONE_TIME job: mark as completed (execution handles the actual completion)
            // Null next_run_at so it won't be picked up again
            jobRepository.updateNextRunAt(job.getId(), null, now);
            jobRepository.updateStatus(job.getId(), JobStatus.PAUSED, now);
        }
    }
}
