package com.cronos.service;

import com.cronos.domain.JobExecution;
import com.cronos.dto.ExecutionResponse;
import com.cronos.repository.JobExecutionRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;

import java.util.List;
import java.util.UUID;

@Service
@RequiredArgsConstructor
public class ExecutionService {

    private final JobExecutionRepository executionRepository;

    public Page<ExecutionResponse> listAll(Pageable pageable) {
        return executionRepository.findAll(pageable).map(ExecutionResponse::fromEntity);
    }

    public ExecutionResponse getById(UUID id) {
        return executionRepository.findById(id)
                .map(ExecutionResponse::fromEntity)
                .orElseThrow(() -> new com.cronos.exception.CronosException("Execution not found: " + id));
    }

    public List<ExecutionResponse> getByJobId(UUID jobId) {
        return executionRepository.findByJobIdOrderByCreatedAtDesc(jobId)
                .stream()
                .map(ExecutionResponse::fromEntity)
                .toList();
    }
}
