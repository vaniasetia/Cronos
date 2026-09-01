package com.cronos.api;

import com.cronos.dto.ApiResponse;
import com.cronos.dto.WorkerResponse;
import com.cronos.service.WorkerService;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.UUID;

@RestController
@RequestMapping("/api/v1/workers")
@RequiredArgsConstructor
public class WorkerController {

    private final WorkerService workerService;

    @GetMapping
    public ResponseEntity<ApiResponse<List<WorkerResponse>>> listWorkers() {
        return ResponseEntity.ok(ApiResponse.ok(workerService.listWorkers()));
    }

    @GetMapping("/{id}")
    public ResponseEntity<ApiResponse<WorkerResponse>> getWorker(@PathVariable UUID id) {
        return ResponseEntity.ok(ApiResponse.ok(workerService.getWorker(id)));
    }
}
