package com.cronos.scheduler;

import lombok.extern.slf4j.Slf4j;
import org.springframework.scheduling.support.CronExpression;
import org.springframework.stereotype.Component;

import java.time.Instant;
import java.time.ZoneOffset;
import java.time.ZonedDateTime;
import java.util.Optional;

/**
 * Evaluates when a job should next run, given its cron expression or one-time schedule.
 */
@Component
@Slf4j
public class TriggerEvaluator {

    /**
     * Calculate the next execution time for a cron expression.
     *
     * @param expression Spring-style cron (6 fields: sec min hour dom month dow)
     *                   or standard 5-field cron (min hour dom month dow).
     * @param from       calculate next time AFTER this instant
     * @return next run time, empty if expression is invalid
     */
    public Optional<Instant> nextCronTime(String expression, Instant from) {
        try {
            // Normalise: if user gives 5-field cron, prepend "0" for seconds
            String normalized = normalizeCron(expression);
            CronExpression cronExpr = CronExpression.parse(normalized);
            ZonedDateTime next = cronExpr.next(ZonedDateTime.ofInstant(from, ZoneOffset.UTC));
            if (next == null) {
                return Optional.empty();
            }
            return Optional.of(next.toInstant());
        } catch (IllegalArgumentException ex) {
            log.error("Invalid cron expression '{}': {}", expression, ex.getMessage());
            return Optional.empty();
        }
    }

    /**
     * Validate a cron expression without computing next time.
     */
    public boolean isValidCron(String expression) {
        try {
            CronExpression.parse(normalizeCron(expression));
            return true;
        } catch (IllegalArgumentException e) {
            return false;
        }
    }

    /**
     * Spring's CronExpression requires 6 fields (with seconds).
     * Many users write standard 5-field crons, so we auto-add "0 " prefix.
     */
    private String normalizeCron(String expression) {
        if (expression == null) return "";
        String trimmed = expression.trim();
        long fieldCount = trimmed.chars().filter(c -> c == ' ').count() + 1;
        if (fieldCount == 5) {
            return "0 " + trimmed;  // prepend seconds = 0
        }
        return trimmed;
    }
}
