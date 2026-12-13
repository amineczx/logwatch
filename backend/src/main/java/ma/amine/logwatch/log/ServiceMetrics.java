package ma.amine.logwatch.log;

/** Figures for one service over a time window. */
public record ServiceMetrics(String service, long total, long errors, long timedLogs, double avgDurationMs) {

    public double errorRate() {
        return total == 0 ? 0 : (double) errors / total;
    }
}
