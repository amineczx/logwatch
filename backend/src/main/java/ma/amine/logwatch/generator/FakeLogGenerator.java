package ma.amine.logwatch.generator;

import java.time.Duration;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Random;
import ma.amine.logwatch.log.LogEntry;
import ma.amine.logwatch.log.LogLevel;

/** Builds realistic fake logs: about 5% errors, with occasional spikes on one service. */
public class FakeLogGenerator {

    static final List<String> SERVICES =
            List.of("auth-service", "payment-service", "order-service", "notification-service");

    static final double ERROR_RATE = 0.05;
    static final double SPIKE_ERROR_RATE = 0.6;
    /** Chance for a spike to start on a given live tick (about one every 2 minutes). */
    private static final double SPIKE_START_CHANCE = 1.0 / 120;
    private static final Duration SPIKE_DURATION = Duration.ofSeconds(30);

    private record Messages(List<String> debug, List<String> info, List<String> warn, List<String> error) {
    }

    private static final Map<String, Messages> MESSAGES = Map.of(
            "auth-service", new Messages(
                    List.of("Token signature verified", "Session cache hit"),
                    List.of("User logged in successfully", "Access token refreshed", "User logged out"),
                    List.of("Failed login attempt: wrong password", "Token close to expiry"),
                    List.of("Connection refused: user database on port 5432",
                            "Authentication timeout after 3000 ms")),
            "payment-service", new Messages(
                    List.of("Payment payload validated", "Currency rate loaded from cache"),
                    List.of("Payment authorized", "Payment captured", "Refund processed"),
                    List.of("Payment provider slow to respond", "Retrying payment capture"),
                    List.of("Payment failed: card declined", "Payment failed: insufficient funds",
                            "Timeout calling payment provider after 5000 ms")),
            "order-service", new Messages(
                    List.of("Cart recalculated", "Stock lookup executed"),
                    List.of("Order created", "Order confirmed", "Order shipped"),
                    List.of("Low stock for requested item", "Slow query on orders table"),
                    List.of("Order failed: payment-service timeout", "Connection refused: inventory API",
                            "Database deadlock while saving order")),
            "notification-service", new Messages(
                    List.of("Email template rendered", "Message queued"),
                    List.of("Email sent", "SMS sent", "Push notification delivered"),
                    List.of("SMTP server slow to respond", "Retrying SMS delivery"),
                    List.of("Connection refused: SMTP server on port 587",
                            "SMS gateway timeout after 10000 ms")));

    private final Random random;
    private String spikeService;
    private Instant spikeEnd = Instant.MIN;

    public FakeLogGenerator(Random random) {
        this.random = random;
    }

    /** Live traffic for one second: 2 to 5 logs, sometimes starting a spike. */
    public List<LogEntry> tick(Instant now) {
        if (!inSpike(now) && random.nextDouble() < SPIKE_START_CHANCE) {
            startSpike(randomOf(SERVICES), now);
        }
        int count = 2 + random.nextInt(4);
        List<LogEntry> logs = new ArrayList<>(count);
        for (int i = 0; i < count; i++) {
            logs.add(next(now));
        }
        return logs;
    }

    /** Past traffic spread over [end - period, end), including a few error spikes. */
    public List<LogEntry> history(Instant end, Duration period, int count) {
        List<LogEntry> logs = new ArrayList<>(count);
        long millis = period.toMillis();
        int spikes = 3;
        int perSpike = count / 40;
        for (int s = 0; s < spikes; s++) {
            String service = randomOf(SERVICES);
            Instant start = end.minusMillis(millis * (s + 1) / (spikes + 1));
            for (int i = 0; i < perSpike; i++) {
                logs.add(entry(start.plusSeconds(random.nextInt(300)), service, SPIKE_ERROR_RATE));
            }
        }
        while (logs.size() < count) {
            Instant at = end.minusMillis(1 + (long) (random.nextDouble() * (millis - 1)));
            logs.add(entry(at, randomOf(SERVICES), ERROR_RATE));
        }
        return logs;
    }

    void startSpike(String service, Instant now) {
        spikeService = service;
        spikeEnd = now.plus(SPIKE_DURATION);
    }

    boolean inSpike(Instant now) {
        return now.isBefore(spikeEnd);
    }

    LogEntry next(Instant now) {
        String service = randomOf(SERVICES);
        double errorRate = inSpike(now) && service.equals(spikeService) ? SPIKE_ERROR_RATE : ERROR_RATE;
        return entry(now, service, errorRate);
    }

    private LogEntry entry(Instant at, String service, double errorRate) {
        LogLevel level = level(errorRate);
        Messages messages = MESSAGES.get(service);
        List<String> choices = switch (level) {
            case DEBUG -> messages.debug();
            case INFO -> messages.info();
            case WARN -> messages.warn();
            case ERROR -> messages.error();
        };
        long duration = level == LogLevel.ERROR ? 1000 + random.nextInt(4000) : 5 + random.nextInt(400);
        return LogEntry.builder()
                .timestamp(at)
                .service(service)
                .level(level)
                .message(randomOf(choices))
                .traceId(String.format("%016x", random.nextLong()))
                .host(service + "-" + (1 + random.nextInt(2)))
                .durationMs(duration)
                .build();
    }

    private LogLevel level(double errorRate) {
        double draw = random.nextDouble();
        if (draw < errorRate) {
            return LogLevel.ERROR;
        }
        if (draw < errorRate + 0.10) {
            return LogLevel.WARN;
        }
        if (draw < errorRate + 0.25) {
            return LogLevel.DEBUG;
        }
        return LogLevel.INFO;
    }

    private String randomOf(List<String> values) {
        return values.get(random.nextInt(values.size()));
    }
}
