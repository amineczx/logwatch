package ma.amine.logwatch.alert;

import static org.assertj.core.api.Assertions.assertThat;

import java.time.Duration;
import java.util.List;
import ma.amine.logwatch.log.ServiceMetrics;
import org.junit.jupiter.api.Test;

class RuleEvaluatorTest {

    private final RuleEvaluator evaluator = new RuleEvaluator(new AlertProperties(
            Duration.ofSeconds(30),
            new AlertProperties.ErrorRate(0.10, Duration.ofMinutes(5), 20),
            new AlertProperties.ErrorSpike(20, Duration.ofMinutes(1)),
            new AlertProperties.SlowResponse(800, Duration.ofMinutes(5), 20)));

    @Test
    void errorRateNeedsMoreThanTheThresholdAndEnoughTraffic() {
        assertThat(evaluator.errorRate(List.of(metrics(100, 11, 0))))
                .extracting(Breach::rule).containsExactly(AlertRule.ERROR_RATE);
        assertThat(evaluator.errorRate(List.of(metrics(100, 10, 0)))).isEmpty();
        assertThat(evaluator.errorRate(List.of(metrics(5, 5, 0)))).isEmpty();
    }

    @Test
    void spikeNeedsMoreThanTwentyErrors() {
        assertThat(evaluator.errorSpike(List.of(metrics(100, 21, 0))))
                .extracting(Breach::severity).containsExactly(Severity.CRITICAL);
        assertThat(evaluator.errorSpike(List.of(metrics(100, 20, 0)))).isEmpty();
    }

    @Test
    void slowResponseComparesTheAverageWithTheThreshold() {
        assertThat(evaluator.slowResponse(List.of(metrics(100, 0, 801))))
                .extracting(Breach::rule).containsExactly(AlertRule.SLOW_RESPONSE);
        assertThat(evaluator.slowResponse(List.of(metrics(100, 0, 800)))).isEmpty();
        assertThat(evaluator.slowResponse(List.of(metrics(5, 0, 5000)))).isEmpty();
    }

    private static ServiceMetrics metrics(long total, long errors, double avgDurationMs) {
        return new ServiceMetrics("payment-service", total, errors, total, avgDurationMs);
    }
}
