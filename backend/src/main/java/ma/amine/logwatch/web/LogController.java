package ma.amine.logwatch.web;

import jakarta.validation.Valid;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.Size;
import java.time.Duration;
import java.time.Instant;
import java.util.List;
import java.util.Map;
import lombok.RequiredArgsConstructor;
import ma.amine.logwatch.log.LogEntry;
import ma.amine.logwatch.log.LogLevel;
import ma.amine.logwatch.log.LogPage;
import ma.amine.logwatch.log.LogSearch;
import ma.amine.logwatch.log.LogService;
import ma.amine.logwatch.log.LogStats;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.server.ResponseStatusException;

@RestController
@RequestMapping("/api")
@RequiredArgsConstructor
public class LogController {

    /** Elasticsearch refuses to page beyond this window. */
    private static final int MAX_WINDOW = 10_000;

    private final LogService logService;

    @PostMapping("/logs")
    @ResponseStatus(HttpStatus.CREATED)
    public LogEntry ingest(@Valid @RequestBody LogRequest request) {
        return logService.saveAll(List.of(request.toEntry(Instant.now()))).get(0);
    }

    @PostMapping("/logs/batch")
    @ResponseStatus(HttpStatus.CREATED)
    public Map<String, Integer> ingestBatch(
            @RequestBody @NotEmpty @Size(max = 1000) List<@Valid LogRequest> requests) {
        Instant now = Instant.now();
        int ingested = logService.saveAll(requests.stream().map(r -> r.toEntry(now)).toList()).size();
        return Map.of("ingested", ingested);
    }

    @GetMapping("/logs")
    public LogPage search(
            @RequestParam(required = false) String service,
            @RequestParam(required = false) LogLevel level,
            @RequestParam(required = false) Instant from,
            @RequestParam(required = false) Instant to,
            @RequestParam(required = false) String q,
            @RequestParam(defaultValue = "0") @Min(0) int page,
            @RequestParam(defaultValue = "20") @Min(1) @Max(200) int size) {
        checkPeriod(from, to);
        if ((page + 1L) * size > MAX_WINDOW) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST,
                    "Only the first " + MAX_WINDOW + " results can be paged");
        }
        return logService.search(new LogSearch(service, level, from, to, q), page, size);
    }

    /** Defaults to the last 24 hours. */
    @GetMapping("/stats")
    public LogStats stats(
            @RequestParam(required = false) Instant from,
            @RequestParam(required = false) Instant to) {
        Instant end = to != null ? to : Instant.now();
        Instant start = from != null ? from : end.minus(Duration.ofHours(24));
        checkPeriod(start, end);
        return logService.stats(start, end);
    }

    private static void checkPeriod(Instant from, Instant to) {
        if (from != null && to != null && from.isAfter(to)) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "'from' must be before 'to'");
        }
    }
}
