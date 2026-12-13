package ma.amine.logwatch.log;

import static org.assertj.core.api.Assertions.assertThat;

import java.time.Instant;
import org.junit.jupiter.api.Test;

class LogServiceTest {

    @Test
    void periodFilterDeclaresADateFormatAcceptingWholeSeconds() {
        Instant from = Instant.parse("2026-01-01T12:00:00Z");

        String query = LogService.toQuery(new LogSearch(null, null, from, null, null)).toString();

        assertThat(query).contains("2026-01-01T12:00:00Z", "strict_date_optional_time_nanos");
    }
}
