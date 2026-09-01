package com.cronos.api;

import com.cronos.dto.ApiResponse;
import com.cronos.dto.JobRequest;
import com.cronos.dto.JobResponse;
import com.cronos.service.JobService;
import com.cronos.service.SchedulerService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.web.PageableDefault;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.UUID;

@RestController
@RequestMapping("/api/v1/jobs")
@RequiredArgsConstructor
public class JobController {

    private final JobService jobService;
    private final SchedulerService schedulerService;

    @PostMapping
    public ResponseEntity<ApiResponse<JobResponse>> createJob(@Valid @RequestBody JobRequest request) {
        JobResponse response = jobService.createJob(request);
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(ApiResponse.ok("Job created successfully", response));
    }

    @GetMapping
    public ResponseEntity<ApiResponse<Page<JobResponse>>> listJobs(
            @PageableDefault(size = 20, sort = "createdAt") Pageable pageable) {
        return ResponseEntity.ok(ApiResponse.ok(jobService.listJobs(pageable)));
    }

    @GetMapping("/{id}")
    public ResponseEntity<ApiResponse<JobResponse>> getJob(@PathVariable UUID id) {
        return ResponseEntity.ok(ApiResponse.ok(jobService.getJob(id)));
    }

    @PutMapping("/{id}")
    public ResponseEntity<ApiResponse<JobResponse>> updateJob(
            @PathVariable UUID id,
            @Valid @RequestBody JobRequest request) {
        return ResponseEntity.ok(ApiResponse.ok("Job updated", jobService.updateJob(id, request)));
    }

    @DeleteMapping("/{id}")
    public ResponseEntity<ApiResponse<Void>> deleteJob(@PathVariable UUID id) {
        jobService.deleteJob(id);
        return ResponseEntity.ok(ApiResponse.ok("Job cancelled", null));
    }

    @PostMapping("/{id}/pause")
    public ResponseEntity<ApiResponse<JobResponse>> pauseJob(@PathVariable UUID id) {
        return ResponseEntity.ok(ApiResponse.ok("Job paused", jobService.pauseJob(id)));
    }

    @PostMapping("/{id}/resume")
    public ResponseEntity<ApiResponse<JobResponse>> resumeJob(@PathVariable UUID id) {
        return ResponseEntity.ok(ApiResponse.ok("Job resumed", jobService.resumeJob(id)));
    }

    @PostMapping("/{id}/trigger")
    public ResponseEntity<ApiResponse<Void>> triggerNow(@PathVariable UUID id) {
        schedulerService.triggerNow(jobService.findById(id));
        return ResponseEntity.ok(ApiResponse.ok("Job triggered immediately", null));
    }
}
