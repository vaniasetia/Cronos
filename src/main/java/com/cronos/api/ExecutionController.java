package com.cronos.api;

import com.cronos.dto.ApiResponse;
import com.cronos.dto.ExecutionResponse;
import com.cronos.service.ExecutionService;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.web.PageableDefault;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.UUID;

@RestController
@RequiredArgsConstructor
public class ExecutionController {

    private final ExecutionService executionService;

    @GetMapping("/api/v1/executions")
    public ResponseEntity<ApiResponse<Page<ExecutionResponse>>> listExecutions(
            @PageableDefault(size = 20, sort = "createdAt") Pageable pageable) {
        return ResponseEntity.ok(ApiResponse.ok(executionService.listAll(pageable)));
    }

    @GetMapping("/api/v1/executions/{id}")
    public ResponseEntity<ApiResponse<ExecutionResponse>> getExecution(@PathVariable UUID id) {
        return ResponseEntity.ok(ApiResponse.ok(executionService.getById(id)));
    }

    @GetMapping("/api/v1/jobs/{jobId}/executions")
    public ResponseEntity<ApiResponse<List<ExecutionResponse>>> getJobExecutions(@PathVariable UUID jobId) {
        return ResponseEntity.ok(ApiResponse.ok(executionService.getByJobId(jobId)));
    }
}
