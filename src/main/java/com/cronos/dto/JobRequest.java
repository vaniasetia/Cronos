package com.cronos.dto;

import com.cronos.domain.enums.JobType;
import jakarta.validation.constraints.*;
import lombok.Data;

import java.time.Instant;
import java.util.Map;

@Data
public class JobRequest {

    @NotBlank(message = "Job name is required")
    @Size(max = 255)
    private String name;

    private String description;

    @NotNull(message = "jobType is required: CRON or ONE_TIME")
    private JobType jobType;

    // Required for CRON jobs
    private String cronExpression;

    // Required for ONE_TIME jobs
    private Instant scheduledAt;

    @NotBlank(message = "command is required (shell command to execute)")
    private String command;

    @Min(value = 1, message = "Priority must be between 1 (highest) and 10 (lowest)")
    @Max(value = 10)
    private int priority = 5;

    @Min(value = 0)
    @Max(value = 10)
    private int maxRetries = 3;

    @Min(value = 1)
    private int retryDelaySec = 60;

    @Min(value = 1)
    private int timeoutSec = 300;

    private Map<String, Object> payload;
}
