package ma.amine.logwatch.log;

import java.time.Instant;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;
import org.springframework.data.annotation.Id;
import org.springframework.data.elasticsearch.annotations.DateFormat;
import org.springframework.data.elasticsearch.annotations.Document;
import org.springframework.data.elasticsearch.annotations.Field;
import org.springframework.data.elasticsearch.annotations.FieldType;
import org.springframework.data.elasticsearch.annotations.WriteTypeHint;

/** One log line. Stored in one index per UTC day (logs-yyyy.MM.dd). */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
@Document(indexName = LogEntry.INDEX_PATTERN, createIndex = false, writeTypeHint = WriteTypeHint.FALSE)
public class LogEntry {

    public static final String INDEX_PATTERN = "logs-*";

    @Id
    private String id;

    @Field(type = FieldType.Date, format = DateFormat.date_time)
    private Instant timestamp;

    @Field(type = FieldType.Keyword)
    private String service;

    @Field(type = FieldType.Keyword)
    private LogLevel level;

    @Field(type = FieldType.Text)
    private String message;

    @Field(type = FieldType.Keyword)
    private String traceId;

    @Field(type = FieldType.Keyword)
    private String host;

    @Field(type = FieldType.Long)
    private Long durationMs;
}
