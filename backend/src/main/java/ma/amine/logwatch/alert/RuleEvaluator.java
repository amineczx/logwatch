package ma.amine.logwatch.alert;

import java.time.Duration;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import ma.amine.logwatch.log.ServiceMetrics;
import org.springframework.stereotype.Component;

/** Pure rule logic: figures in, breaches out. */
@Component
public class RuleEvaluator {

    private final AlertProperties properties;

    public RuleEvaluator(AlertProperties properties) {
        this.properties = properties;
    }

    public List<Breach> errorRate(List<ServiceMetrics> metrics) {
        var rule = properties.errorRate();
        return metrics.stream()
                .filter(m -> m.total() >= rule.minLogs() && m.errorRate() > rule.threshold())
                .map(m -> new Breach(AlertRule.ERROR_RATE, m.service(), Severity.WARNING, String.format(Locale.ROOT,
                        "Error rate %.1f%% over %s (limit %.1f%%)",
                        m.errorRate() * 100, text(rule.window()), rule.threshold() * 100)))
                .toList();
    }

    public List<Breach> errorSpike(List<ServiceMetrics> metrics) {
        var rule = properties.errorSpike();
        return metrics.stream()
                .filter(m -> m.errors() > rule.maxErrors())
                .map(m -> new Breach(AlertRule.ERROR_SPIKE, m.service(), Severity.CRITICAL, String.format(Locale.ROOT,
                        "%d errors in %s (limit %d)", m.errors(), text(rule.window()), rule.maxErrors())))
                .toList();
    }

    public List<Breach> slowResponse(List<ServiceMetrics> metrics) {
        var rule = properties.slowResponse();
        return metrics.stream()
                .filter(m -> m.timedLogs() >= rule.minLogs() && m.avgDurationMs() > rule.thresholdMs())
                .map(m -> new Breach(AlertRule.SLOW_RESPONSE, m.service(), Severity.WARNING, String.format(Locale.ROOT,
                        "Average response time %.0f ms over %s (limit %.0f ms)",
                        m.avgDurationMs(), text(rule.window()), rule.thresholdMs())))
                .toList();
    }

    /** All breaches, one call to the metrics source per rule window. */
    public List<Breach> evaluate(java.util.function.Function<Duration, List<ServiceMetrics>> metricsFor) {
        List<Breach> breaches = new ArrayList<>();
        breaches.addAll(errorRate(metricsFor.apply(properties.errorRate().window())));
        breaches.addAll(errorSpike(metricsFor.apply(properties.errorSpike().window())));
        breaches.addAll(slowResponse(metricsFor.apply(properties.slowResponse().window())));
        return breaches;
    }

    private static String text(Duration window) {
        return window.toMinutes() + " min";
    }
}
