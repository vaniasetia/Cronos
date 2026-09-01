package com.cronos.service;

import com.cronos.domain.Job;
import com.cronos.domain.enums.JobStatus;
import com.cronos.domain.enums.JobType;
import com.cronos.dto.JobRequest;
import com.cronos.dto.JobResponse;
import com.cronos.exception.CronosException;
import com.cronos.repository.JobRepository;
import com.cronos.scheduler.TriggerEvaluator;
import jakarta.transaction.Transactional;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;

import java.time.Instant;
import java.util.UUID;

@Service
@RequiredArgsConstructor
@Slf4j
public class JobService {

    private final JobRepository jobRepository;
    private final TriggerEvaluator triggerEvaluator;

    @Transactional
    public JobResponse createJob(JobRequest request) {
        validate(request);

        Job job = Job.builder()
                .name(request.getName())
                .description(request.getDescription())
                .jobType(request.getJobType())
                .cronExpression(request.getCronExpression())
                .scheduledAt(request.getScheduledAt())
                .command(request.getCommand())
                .priority(request.getPriority())
                .maxRetries(request.getMaxRetries())
                .retryDelaySec(request.getRetryDelaySec())
                .timeoutSec(request.getTimeoutSec())
                .payload(request.getPayload())
                .status(JobStatus.ACTIVE)
                .build();

        // Set initial next_run_at
        Instant nextRun = computeNextRun(job, Instant.now());
        job.setNextRunAt(nextRun);

        Job saved = jobRepository.save(job);
        log.info("Created job '{}' ({}), next run: {}", saved.getName(), saved.getId(), nextRun);
        return JobResponse.fromEntity(saved);
    }

    public Page<JobResponse> listJobs(Pageable pageable) {
        return jobRepository.findAll(pageable).map(JobResponse::fromEntity);
    }

    public JobResponse getJob(UUID id) {
        return JobResponse.fromEntity(findById(id));
    }

    @Transactional
    public JobResponse updateJob(UUID id, JobRequest request) {
        validate(request);
        Job job = findById(id);

        job.setName(request.getName());
        job.setDescription(request.getDescription());
        job.setJobType(request.getJobType());
        job.setCronExpression(request.getCronExpression());
        job.setScheduledAt(request.getScheduledAt());
        job.setCommand(request.getCommand());
        job.setPriority(request.getPriority());
        job.setMaxRetries(request.getMaxRetries());
        job.setRetryDelaySec(request.getRetryDelaySec());
        job.setTimeoutSec(request.getTimeoutSec());
        job.setPayload(request.getPayload());

        Instant nextRun = computeNextRun(job, Instant.now());
        job.setNextRunAt(nextRun);

        return JobResponse.fromEntity(jobRepository.save(job));
    }

    @Transactional
    public void deleteJob(UUID id) {
        Job job = findById(id);
        job.setStatus(JobStatus.CANCELLED);
        jobRepository.save(job);
        log.info("Cancelled job '{}'", id);
    }

    @Transactional
    public JobResponse pauseJob(UUID id) {
        Job job = findById(id);
        if (job.getStatus() != JobStatus.ACTIVE) {
            throw new CronosException("Job is not ACTIVE; cannot pause.");
        }
        job.setStatus(JobStatus.PAUSED);
        return JobResponse.fromEntity(jobRepository.save(job));
    }

    @Transactional
    public JobResponse resumeJob(UUID id) {
        Job job = findById(id);
        if (job.getStatus() != JobStatus.PAUSED) {
            throw new CronosException("Job is not PAUSED; cannot resume.");
        }
        job.setStatus(JobStatus.ACTIVE);
        // Recalculate next run from now
        job.setNextRunAt(computeNextRun(job, Instant.now()));
        return JobResponse.fromEntity(jobRepository.save(job));
    }

    public Job findById(UUID id) {
        return jobRepository.findById(id)
                .orElseThrow(() -> new CronosException("Job not found: " + id));
    }

    // ── internal helpers ───────────────────────────────────────────────────────

    private Instant computeNextRun(Job job, Instant from) {
        if (job.getJobType() == JobType.CRON) {
            return triggerEvaluator.nextCronTime(job.getCronExpression(), from)
                    .orElseThrow(() -> new CronosException(
                            "Cannot parse cron expression: " + job.getCronExpression()));
        } else {
            // ONE_TIME — run exactly at scheduledAt
            return job.getScheduledAt();
        }
    }

    private void validate(JobRequest req) {
        if (req.getJobType() == JobType.CRON) {
            if (req.getCronExpression() == null || req.getCronExpression().isBlank()) {
                throw new CronosException("cronExpression is required for CRON jobs.");
            }
            if (!triggerEvaluator.isValidCron(req.getCronExpression())) {
                throw new CronosException("Invalid cron expression: " + req.getCronExpression());
            }
        } else if (req.getJobType() == JobType.ONE_TIME) {
            if (req.getScheduledAt() == null) {
                throw new CronosException("scheduledAt is required for ONE_TIME jobs.");
            }
        }
    }
}
