package ma.amine.logwatch.alert;

import java.time.Instant;
import lombok.RequiredArgsConstructor;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

@Component
@RequiredArgsConstructor
public class AlertScheduler {

    private final AlertService alertService;

    @Scheduled(fixedDelayString = "${logwatch.alerts.interval}", initialDelayString = "${logwatch.alerts.interval}")
    void run() {
        alertService.evaluate(Instant.now());
    }
}
