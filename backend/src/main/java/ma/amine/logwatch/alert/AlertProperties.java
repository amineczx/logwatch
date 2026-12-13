package ma.amine.logwatch.alert;

import java.time.Duration;
import org.springframework.boot.context.properties.ConfigurationProperties;

/** Detection rules, see logwatch.alerts in application.yml. */
@ConfigurationProperties("logwatch.alerts")
public record AlertProperties(Duration interval, ErrorRate errorRate, ErrorSpike errorSpike,
                              SlowResponse slowResponse) {

    public record ErrorRate(double threshold, Duration window, long minLogs) {
    }

    public record ErrorSpike(long maxErrors, Duration window) {
    }

    public record SlowResponse(double thresholdMs, Duration window, long minLogs) {
    }
}
