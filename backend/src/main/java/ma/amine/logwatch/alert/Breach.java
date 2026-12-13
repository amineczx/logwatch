package ma.amine.logwatch.alert;

/** A rule currently violated by a service. */
public record Breach(AlertRule rule, String service, Severity severity, String message) {
}
