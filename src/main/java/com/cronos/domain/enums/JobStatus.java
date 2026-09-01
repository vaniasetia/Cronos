package com.cronos.domain.enums;

public enum JobStatus {
    ACTIVE,
    PAUSED,
    CANCELLED,
    COMPLETED   // for ONE_TIME jobs after successful execution
}
