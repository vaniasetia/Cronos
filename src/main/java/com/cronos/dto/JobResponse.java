package com.cronos.dto;

import com.cronos.domain.Job;
import com.cronos.domain.enums.JobStatus;
import com.cronos.domain.enums.JobType;
import lombok.Data;

import java.time.Instant;
import java.util.Map;
import java.util.UUID;

@Data
public class JobResponse {

    private UUID id;
    private String name;
    private String description;
    private JobType jobType;
    private String cronExpression;
    private Instant scheduledAt;
    private Instant nextRunAt;
    private int priority;
    private JobStatus status;
    private String command;
    private int maxRetries;
    private int retryDelaySec;
    private int timeoutSec;
    private Map<String, Object> payload;
    private Instant createdAt;
    private Instant updatedAt;

    public static JobResponse fromEntity(Job job) {
        JobResponse r = new JobResponse();
        r.setId(job.getId());
        r.setName(job.getName());
        r.setDescription(job.getDescription());
        r.setJobType(job.getJobType());
        r.setCronExpression(job.getCronExpression());
        r.setScheduledAt(job.getScheduledAt());
        r.setNextRunAt(job.getNextRunAt());
        r.setPriority(job.getPriority());
        r.setStatus(job.getStatus());
        r.setCommand(job.getCommand());
        r.setMaxRetries(job.getMaxRetries());
        r.setRetryDelaySec(job.getRetryDelaySec());
        r.setTimeoutSec(job.getTimeoutSec());
        r.setPayload(job.getPayload());
        r.setCreatedAt(job.getCreatedAt());
        r.setUpdatedAt(job.getUpdatedAt());
        return r;
    }
}
