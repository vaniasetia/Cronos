package com.cronos.executor;

import com.cronos.domain.Job;
import com.cronos.domain.JobExecution;
import com.cronos.domain.Worker;
import com.cronos.domain.enums.ExecutionStatus;
import com.cronos.domain.enums.JobStatus;
import com.cronos.domain.enums.JobType;
import com.cronos.repository.JobExecutionRepository;
import com.cronos.repository.JobRepository;
import com.cronos.scheduler.TriggerEvaluator;
import com.fasterxml.jackson.databind.ObjectMapper;
import lombok.extern.slf4j.Slf4j;

import java.io.BufferedReader;
import java.io.InputStreamReader;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.TimeUnit;

/**
 * A Runnable executed by the worker thread pool for a single job execution attempt.
 *
 * <p>Responsibilities:
 * <ul>
 *   <li>Run the shell command with a configurable timeout</li>
 *   <li>Capture stdout/stderr</li>
 *   <li>Handle retries with exponential backoff</li>
 *   <li>Update execution status in the DB</li>
 *   <li>Update the job's next_run_at for recurring jobs</li>
 * </ul>
 */
@Slf4j
public class JobExecutorTask implements Runnable {

    private final Job job;
    private final JobExecution execution;
    private final Worker worker;
    private final JobExecutionRepository executionRepository;
    private final JobRepository jobRepository;
    private final TriggerEvaluator triggerEvaluator;
    private final ObjectMapper objectMapper;

    public JobExecutorTask(Job job,
                           JobExecution execution,
                           Worker worker,
                           JobExecutionRepository executionRepository,
                           JobRepository jobRepository,
                           TriggerEvaluator triggerEvaluator,
                           ObjectMapper objectMapper) {
        this.job = job;
        this.execution = execution;
        this.worker = worker;
        this.executionRepository = executionRepository;
        this.jobRepository = jobRepository;
        this.triggerEvaluator = triggerEvaluator;
        this.objectMapper = objectMapper;
    }

    @Override
    public void run() {
        log.info("[Job:{}][Exec:{}] Starting attempt #{} — command: {}",
                job.getId(), execution.getId(), execution.getAttemptNumber(), job.getCommand());

        // Mark as RUNNING
        execution.setStatus(ExecutionStatus.RUNNING);
        execution.setStartedAt(Instant.now());
        execution.setWorker(worker);
        executionRepository.save(execution);

        try {
            runWithRetry();
        } catch (Exception ex) {
            log.error("[Job:{}][Exec:{}] Unexpected error in executor task", job.getId(), execution.getId(), ex);
            markFailed(execution, "Unexpected error: " + ex.getMessage());
        }
    }

    // ── private helpers ────────────────────────────────────────────────────────

    private void runWithRetry() {
        int maxAttempts = job.getMaxRetries() + 1; // 1 initial + N retries

        for (int attempt = execution.getAttemptNumber(); attempt <= maxAttempts; attempt++) {
            execution.setAttemptNumber(attempt);
            executionRepository.save(execution);

            boolean success = executeCommand();
            if (success) {
                return; // done
            }

            if (attempt < maxAttempts) {
                long delaySec = calculateBackoff(attempt, job.getRetryDelaySec());
                log.warn("[Job:{}] Attempt {}/{} failed. Retrying in {}s...",
                        job.getId(), attempt, maxAttempts, delaySec);
                sleep(delaySec * 1000);
            } else {
                log.error("[Job:{}] All {} attempts exhausted. Marking FAILED.", job.getId(), maxAttempts);
                markFailed(execution, "All retry attempts exhausted.");
            }
        }
    }

    /**
     * Execute the shell command.
     *
     * @return true if exit code == 0
     */
    private boolean executeCommand() {
        List<String> cmd = buildCommand(job.getCommand());
        ProcessBuilder pb = new ProcessBuilder(cmd);
        pb.redirectErrorStream(true); // merge stderr into stdout

        // Expose payload as environment variable
        if (job.getPayload() != null && !job.getPayload().isEmpty()) {
            try {
                pb.environment().put("CRONOS_PAYLOAD", objectMapper.writeValueAsString(job.getPayload()));
            } catch (Exception ex) {
                log.warn("Could not serialize payload to env var: {}", ex.getMessage());
            }
        }
        pb.environment().put("CRONOS_JOB_ID", job.getId().toString());
        pb.environment().put("CRONOS_EXECUTION_ID", execution.getId().toString());

        Process process = null;
        try {
            process = pb.start();

            // Read output (with cap to avoid OOM on chatty processes)
            StringBuilder outputBuilder = new StringBuilder();
            try (BufferedReader reader = new BufferedReader(
                    new InputStreamReader(process.getInputStream()))) {
                String line;
                int lineCount = 0;
                while ((line = reader.readLine()) != null && lineCount < 10_000) {
                    outputBuilder.append(line).append('\n');
                    lineCount++;
                }
            }

            boolean finished = process.waitFor(job.getTimeoutSec(), TimeUnit.SECONDS);

            if (!finished) {
                process.destroyForcibly();
                String msg = "Timed out after " + job.getTimeoutSec() + "s";
                log.warn("[Job:{}] {}", job.getId(), msg);
                execution.setStatus(ExecutionStatus.TIMEOUT);
                execution.setFinishedAt(Instant.now());
                execution.setExitCode(-1);
                execution.setOutput(outputBuilder.toString());
                execution.setErrorMessage(msg);
                executionRepository.save(execution);
                return false;
            }

            int exitCode = process.exitValue();
            execution.setExitCode(exitCode);
            execution.setOutput(outputBuilder.toString());
            execution.setFinishedAt(Instant.now());

            if (exitCode == 0) {
                execution.setStatus(ExecutionStatus.COMPLETED);
                executionRepository.save(execution);
                log.info("[Job:{}][Exec:{}] Completed successfully (exit=0)", job.getId(), execution.getId());

                // For ONE_TIME jobs, mark the job itself as COMPLETED
                if (job.getJobType() == JobType.ONE_TIME) {
                    jobRepository.updateStatus(job.getId(), JobStatus.COMPLETED, Instant.now());
                }
                return true;
            } else {
                execution.setErrorMessage("Process exited with code " + exitCode);
                executionRepository.save(execution);
                log.warn("[Job:{}] Command failed with exit code {}", job.getId(), exitCode);
                return false;
            }
        } catch (Exception ex) {
            if (process != null) process.destroyForcibly();
            log.error("[Job:{}] Exception running command: {}", job.getId(), ex.getMessage());
            execution.setErrorMessage("Exception: " + ex.getMessage());
            executionRepository.save(execution);
            return false;
        }
    }

    private void markFailed(JobExecution exec, String message) {
        exec.setStatus(ExecutionStatus.FAILED);
        exec.setFinishedAt(Instant.now());
        exec.setErrorMessage(message);
        executionRepository.save(exec);
    }

    /**
     * Exponential backoff: delay = retryDelaySec * 2^(attempt-1), capped at 1 hour.
     */
    private long calculateBackoff(int attempt, int baseDelaySec) {
        long delay = (long) (baseDelaySec * Math.pow(2, attempt - 1));
        return Math.min(delay, 3600L);
    }

    /**
     * Build a cross-platform command list.
     * On Windows, wraps with cmd.exe /c; on Unix uses sh -c.
     */
    private List<String> buildCommand(String command) {
        List<String> cmd = new ArrayList<>();
        String os = System.getProperty("os.name", "").toLowerCase();
        if (os.contains("win")) {
            cmd.add("cmd.exe");
            cmd.add("/c");
        } else {
            cmd.add("sh");
            cmd.add("-c");
        }
        cmd.add(command);
        return cmd;
    }

    private void sleep(long ms) {
        try {
            Thread.sleep(ms);
        } catch (InterruptedException ex) {
            Thread.currentThread().interrupt();
        }
    }
}
