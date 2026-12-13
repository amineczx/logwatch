package ma.amine.logwatch.generator;

import java.time.Duration;
import java.time.Instant;
import java.util.Random;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import ma.amine.logwatch.log.LogService;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.context.annotation.Profile;
import org.springframework.stereotype.Component;

/** In the dev profile, fills the last 24 hours so dashboards are not empty. */
@Slf4j
@Component
@Profile("dev")
@RequiredArgsConstructor
public class HistorySeeder implements ApplicationRunner {

    static final int COUNT = 2000;

    private final LogService logService;

    @Override
    public void run(ApplicationArguments args) {
        Instant now = Instant.now();
        // Older logs already there: a restart must not duplicate the history.
        if (logService.count(now.minus(Duration.ofHours(24)), now.minus(Duration.ofHours(1))) > 0) {
            log.info("History already present, not seeding");
            return;
        }
        logService.saveAll(new FakeLogGenerator(new Random()).history(now, Duration.ofHours(24), COUNT));
        log.info("Seeded {} fake logs over the last 24 hours", COUNT);
    }
}
