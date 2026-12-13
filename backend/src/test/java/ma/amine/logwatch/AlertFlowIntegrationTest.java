package ma.amine.logwatch;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.time.Duration;
import java.time.Instant;
import java.util.Collections;
import ma.amine.logwatch.alert.Alert;
import ma.amine.logwatch.alert.AlertService;
import ma.amine.logwatch.alert.AlertStatus;
import ma.amine.logwatch.log.LogEntry;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.testcontainers.service.connection.ServiceConnection;
import org.springframework.data.elasticsearch.core.ElasticsearchOperations;
import org.springframework.data.elasticsearch.core.mapping.IndexCoordinates;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.testcontainers.elasticsearch.ElasticsearchContainer;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;

/** Ingestion, detection, resolution against a real Elasticsearch. Needs Docker. */
@SpringBootTest(properties = "logwatch.alerts.interval=1h")
@AutoConfigureMockMvc
@Testcontainers(disabledWithoutDocker = true)
class AlertFlowIntegrationTest {

    @Container
    @ServiceConnection
    static final ElasticsearchContainer ELASTICSEARCH =
            new ElasticsearchContainer("docker.elastic.co/elasticsearch/elasticsearch:8.19.26")
                    .withEnv("xpack.security.enabled", "false")
                    .withEnv("xpack.ml.enabled", "false")
                    .withEnv("ES_JAVA_OPTS", "-Xms256m -Xmx256m");

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private AlertService alertService;

    @Autowired
    private ElasticsearchOperations operations;

    @Test
    void errorBurstOpensAlertsOnceThenResolvesThem() throws Exception {
        String error = "{\"service\":\"it-service\",\"level\":\"ERROR\",\"message\":\"boom\",\"durationMs\":2000}";
        mockMvc.perform(post("/api/logs/batch").contentType(MediaType.APPLICATION_JSON)
                        .content("[" + String.join(",", Collections.nCopies(30, error)) + "]"))
                .andExpect(status().isCreated());
        operations.indexOps(IndexCoordinates.of(LogEntry.INDEX_PATTERN)).refresh();

        alertService.evaluate(Instant.now());
        alertService.evaluate(Instant.now());

        mockMvc.perform(get("/api/alerts?status=ACTIVE&service=it-service"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(3));
        String id = alertService.find(AlertStatus.ACTIVE, "it-service").get(0).getId();
        mockMvc.perform(post("/api/alerts/" + id + "/acknowledge"))
                .andExpect(jsonPath("$.status").value("ACKNOWLEDGED"));

        alertService.evaluate(Instant.now().plus(Duration.ofMinutes(10)));

        assertThat(alertService.find(null, "it-service")).hasSize(3)
                .extracting(Alert::getStatus).containsOnly(AlertStatus.RESOLVED);
        mockMvc.perform(post("/api/alerts/" + id + "/acknowledge")).andExpect(status().isConflict());
        mockMvc.perform(post("/api/alerts/unknown/acknowledge")).andExpect(status().isNotFound());
    }
}
