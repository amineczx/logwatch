package ma.amine.logwatch.alert;

import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.Set;
import java.util.stream.Collectors;

/** Decides which alerts to open and resolve, never opening the same one twice. */
public final class AlertReconciler {

    public record Changes(List<Alert> opened, List<Alert> resolved) {
    }

    private record Key(AlertRule rule, String service) {
    }

    private AlertReconciler() {
    }

    public static Changes reconcile(List<Breach> breaches, List<Alert> openAlerts, Instant now) {
        Set<Key> open = openAlerts.stream()
                .map(a -> new Key(a.getRule(), a.getService()))
                .collect(Collectors.toSet());
        Set<Key> breached = breaches.stream()
                .map(b -> new Key(b.rule(), b.service()))
                .collect(Collectors.toSet());

        List<Alert> opened = new ArrayList<>();
        for (Breach breach : breaches) {
            if (open.add(new Key(breach.rule(), breach.service()))) {
                opened.add(Alert.builder()
                        .rule(breach.rule())
                        .service(breach.service())
                        .severity(breach.severity())
                        .status(AlertStatus.ACTIVE)
                        .message(breach.message())
                        .triggeredAt(now)
                        .build());
            }
        }

        List<Alert> resolved = openAlerts.stream()
                .filter(a -> !breached.contains(new Key(a.getRule(), a.getService())))
                .peek(a -> {
                    a.setStatus(AlertStatus.RESOLVED);
                    a.setResolvedAt(now);
                })
                .toList();
        return new Changes(opened, resolved);
    }
}
