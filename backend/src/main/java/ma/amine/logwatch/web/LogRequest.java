package ma.amine.logwatch.web;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.PositiveOrZero;
import jakarta.validation.constraints.Size;
import java.time.Instant;
import ma.amine.logwatch.log.LogEntry;
import ma.amine.logwatch.log.LogLevel;

/** Incoming log. The timestamp defaults to the reception time. */
public record LogRequest(
        Instant timestamp,
        @NotBlank @Size(max = 100) @Pattern(regexp = "[a-zA-Z0-9._-]+") String service,
        @NotNull LogLevel level,
        @NotBlank @Size(max = 4000) String message,
        @Size(max = 100) String traceId,
        @Size(max = 255) String host,
        @PositiveOrZero Long durationMs) {

    LogEntry toEntry(Instant receivedAt) {
        return LogEntry.builder()
                .timestamp(timestamp != null ? timestamp : receivedAt)
                .service(service)
                .level(level)
                .message(message)
                .traceId(traceId)
                .host(host)
                .durationMs(durationMs)
                .build();
    }
}
