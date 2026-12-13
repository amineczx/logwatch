package ma.amine.logwatch.log;

import java.time.Instant;

/** Search filters; a null field means "no filter". */
public record LogSearch(String service, LogLevel level, Instant from, Instant to, String q) {
}
