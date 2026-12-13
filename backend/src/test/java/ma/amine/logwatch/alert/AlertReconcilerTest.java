package ma.amine.logwatch.alert;

import static org.assertj.core.api.Assertions.assertThat;

import java.time.Instant;
import java.util.List;
import org.junit.jupiter.api.Test;

class AlertReconcilerTest {

    private static final Instant NOW = Instant.parse("2026-01-01T12:00:00Z");
    private static final Breach BREACH =
            new Breach(AlertRule.ERROR_SPIKE, "payment-service", Severity.CRITICAL, "25 errors");

    @Test
    void opensOneAlertThenNoDuplicateWhileItStaysOpen() {
        var first = AlertReconciler.reconcile(List.of(BREACH), List.of(), NOW);
        assertThat(first.opened()).hasSize(1);

        Alert alert = first.opened().get(0);
        alert.setStatus(AlertStatus.ACKNOWLEDGED);
        var second = AlertReconciler.reconcile(List.of(BREACH), List.of(alert), NOW.plusSeconds(30));

        assertThat(second.opened()).isEmpty();
        assertThat(second.resolved()).isEmpty();
    }

    @Test
    void resolvesWhenTheConditionDisappears() {
        Alert alert = AlertReconciler.reconcile(List.of(BREACH), List.of(), NOW).opened().get(0);

        var changes = AlertReconciler.reconcile(List.of(), List.of(alert), NOW.plusSeconds(60));

        assertThat(changes.resolved()).containsExactly(alert);
        assertThat(alert.getStatus()).isEqualTo(AlertStatus.RESOLVED);
        assertThat(alert.getResolvedAt()).isEqualTo(NOW.plusSeconds(60));
    }
}
