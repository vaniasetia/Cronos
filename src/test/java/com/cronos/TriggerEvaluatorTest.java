package com.cronos;

import com.cronos.scheduler.TriggerEvaluator;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.within;

class TriggerEvaluatorTest {

    private final TriggerEvaluator evaluator = new TriggerEvaluator();

    @Test
    void everyMinuteCron_returnsNextMinute() {
        Instant now = Instant.parse("2024-01-01T10:00:00Z");
        Optional<Instant> next = evaluator.nextCronTime("* * * * *", now);
        assertThat(next).isPresent();
        assertThat(next.get()).isAfter(now);
        assertThat(next.get()).isCloseTo(now.plusSeconds(60), within(5, ChronoUnit.SECONDS));
    }

    @Test
    void sixFieldCron_withSeconds_parsedCorrectly() {
        Instant now = Instant.parse("2024-01-01T10:00:00Z");
        Optional<Instant> next = evaluator.nextCronTime("0 * * * * *", now); // every minute at second 0
        assertThat(next).isPresent();
        assertThat(next.get()).isAfter(now);
    }

    @Test
    void invalidCron_returnsEmpty() {
        Optional<Instant> next = evaluator.nextCronTime("invalid cron expression!!!!", Instant.now());
        assertThat(next).isEmpty();
    }

    @ParameterizedTest
    @CsvSource({
        "'* * * * *', true",
        "'0 9 * * 1', true",
        "'0 0 1 1 *', true",
        "'0 0 0 0 0 0 0', false",
        "'bad expression', false"
    })
    void isValidCron(String expr, boolean expected) {
        assertThat(evaluator.isValidCron(expr)).isEqualTo(expected);
    }
}
