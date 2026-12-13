package ma.amine.logwatch.alert;

/** ACKNOWLEDGED alerts are still open: the condition has not disappeared yet. */
public enum AlertStatus {
    ACTIVE, ACKNOWLEDGED, RESOLVED
}
