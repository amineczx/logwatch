package ma.amine.logwatch.generator;

import java.time.Instant;
import java.util.Random;
import ma.amine.logwatch.log.LogService;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.scheduling.annotation.EnableScheduling;
import org.springframework.scheduling.annotation.Scheduled;

/** Live fake traffic, enabled with logwatch.generator.enabled=true. */
@Configuration
@EnableScheduling
@ConditionalOnProperty(name = "logwatch.generator.enabled", havingValue = "true")
public class GeneratorConfig {

    private final LogService logService;
    private final FakeLogGenerator generator = new FakeLogGenerator(new Random());

    public GeneratorConfig(LogService logService) {
        this.logService = logService;
    }

    @Scheduled(fixedRate = 1000)
    void emit() {
        logService.saveAll(generator.tick(Instant.now()));
    }
}
