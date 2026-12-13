package ma.amine.logwatch.generator;

import static org.assertj.core.api.Assertions.assertThat;

import java.time.Duration;
import java.time.Instant;
import java.util.List;
import java.util.Random;
import java.util.stream.IntStream;
import ma.amine.logwatch.log.LogEntry;
import ma.amine.logwatch.log.LogLevel;
import org.junit.jupiter.api.Test;

class FakeLogGeneratorTest {

    private static final Instant NOW = Instant.parse("2026-01-01T12:00:00Z");

    private final FakeLogGenerator generator = new FakeLogGenerator(new Random(42));

    @Test
    void producesAboutFivePercentErrorsAcrossAllServices() {
        List<LogEntry> logs = IntStream.range(0, 20_000).mapToObj(i -> generator.next(NOW)).toList();

        assertThat(errorRate(logs)).isBetween(0.04, 0.06);
        assertThat(logs).extracting(LogEntry::getService).containsOnlyElementsOf(FakeLogGenerator.SERVICES)
                .containsAll(FakeLogGenerator.SERVICES);
    }

    @Test
    void spikeRaisesErrorsOfOneServiceThenEnds() {
        generator.startSpike("payment-service", NOW);
        List<LogEntry> logs = IntStream.range(0, 4_000).mapToObj(i -> generator.next(NOW)).toList();

        assertThat(errorRate(logs.stream().filter(l -> l.getService().equals("payment-service")).toList()))
                .isGreaterThan(0.5);
        assertThat(generator.inSpike(NOW.plusSeconds(31))).isFalse();
    }

    @Test
    void historyStaysInsideThePeriod() {
        List<LogEntry> logs = generator.history(NOW, Duration.ofHours(24), 2000);

        assertThat(logs).hasSize(2000).allSatisfy(log -> assertThat(log.getTimestamp())
                .isBetween(NOW.minus(Duration.ofHours(24)), NOW));
    }

    private static double errorRate(List<LogEntry> logs) {
        return logs.stream().filter(l -> l.getLevel() == LogLevel.ERROR).count() / (double) logs.size();
    }
}
