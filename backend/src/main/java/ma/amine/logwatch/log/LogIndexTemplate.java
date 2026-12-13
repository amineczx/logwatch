package ma.amine.logwatch.log;

import jakarta.annotation.PostConstruct;
import lombok.RequiredArgsConstructor;
import org.springframework.data.elasticsearch.core.ElasticsearchOperations;
import org.springframework.data.elasticsearch.core.IndexOperations;
import org.springframework.data.elasticsearch.core.index.Settings;
import org.springframework.data.elasticsearch.core.index.PutIndexTemplateRequest;
import org.springframework.stereotype.Component;

/** Registers the mapping applied to every daily logs-* index. */
@Component
@RequiredArgsConstructor
public class LogIndexTemplate {

    private final ElasticsearchOperations operations;

    @PostConstruct
    void register() {
        IndexOperations indexOps = operations.indexOps(LogEntry.class);
        Settings settings = new Settings();
        settings.put("index.number_of_replicas", 0);
        indexOps.putIndexTemplate(PutIndexTemplateRequest.builder()
                .withName("logwatch-logs")
                .withIndexPatterns(LogEntry.INDEX_PATTERN)
                .withSettings(settings)
                .withMapping(indexOps.createMapping())
                .build());
    }
}
