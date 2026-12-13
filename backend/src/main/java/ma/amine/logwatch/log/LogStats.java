package ma.amine.logwatch.log;

import java.time.Instant;
import java.util.Map;

public record LogStats(Instant from, Instant to, long total,
                       Map<String, Long> byLevel, Map<String, Long> byService) {
}
