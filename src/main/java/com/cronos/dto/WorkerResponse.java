package com.cronos.dto;

import com.cronos.domain.Worker;
import com.cronos.domain.enums.WorkerStatus;
import lombok.Data;

import java.time.Instant;
import java.util.UUID;

@Data
public class WorkerResponse {

    private UUID id;
    private String hostName;
    private String ipAddress;
    private WorkerStatus status;
    private int maxThreads;
    private Instant lastHeartbeat;
    private Instant registeredAt;

    public static WorkerResponse fromEntity(Worker w) {
        WorkerResponse r = new WorkerResponse();
        r.setId(w.getId());
        r.setHostName(w.getHostName());
        r.setIpAddress(w.getIpAddress());
        r.setStatus(w.getStatus());
        r.setMaxThreads(w.getMaxThreads());
        r.setLastHeartbeat(w.getLastHeartbeat());
        r.setRegisteredAt(w.getRegisteredAt());
        return r;
    }
}
