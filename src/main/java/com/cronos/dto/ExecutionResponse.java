package com.cronos.dto;

import com.cronos.domain.JobExecution;
import com.cronos.domain.enums.ExecutionStatus;
import lombok.Data;

import java.time.Instant;
import java.util.UUID;

@Data
public class ExecutionResponse {

    private UUID id;
    private UUID jobId;
    private String jobName;
    private UUID workerId;
    private String workerHost;
    private ExecutionStatus status;
    private int attemptNumber;
    private Instant scheduledFor;
    private Instant startedAt;
    private Instant finishedAt;
    private Integer exitCode;
    private String output;
    private String errorMessage;
    private Instant createdAt;

    public static ExecutionResponse fromEntity(JobExecution e) {
        ExecutionResponse r = new ExecutionResponse();
        r.setId(e.getId());
        r.setJobId(e.getJob().getId());
        r.setJobName(e.getJob().getName());
        if (e.getWorker() != null) {
            r.setWorkerId(e.getWorker().getId());
            r.setWorkerHost(e.getWorker().getHostName());
        }
        r.setStatus(e.getStatus());
        r.setAttemptNumber(e.getAttemptNumber());
        r.setScheduledFor(e.getScheduledFor());
        r.setStartedAt(e.getStartedAt());
        r.setFinishedAt(e.getFinishedAt());
        r.setExitCode(e.getExitCode());
        r.setOutput(e.getOutput());
        r.setErrorMessage(e.getErrorMessage());
        r.setCreatedAt(e.getCreatedAt());
        return r;
    }
}
