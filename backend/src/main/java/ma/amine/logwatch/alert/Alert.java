package ma.amine.logwatch.alert;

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
import org.springframework.data.elasticsearch.annotations.Setting;
import org.springframework.data.elasticsearch.annotations.WriteTypeHint;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
@Document(indexName = "alerts", createIndex = false, writeTypeHint = WriteTypeHint.FALSE)
@Setting(replicas = 0)
public class Alert {

    @Id
    private String id;

    @Field(type = FieldType.Keyword)
    private AlertRule rule;

    @Field(type = FieldType.Keyword)
    private String service;

    @Field(type = FieldType.Keyword)
    private Severity severity;

    @Field(type = FieldType.Keyword)
    private AlertStatus status;

    @Field(type = FieldType.Text)
    private String message;

    @Field(type = FieldType.Date, format = DateFormat.date_time)
    private Instant triggeredAt;

    @Field(type = FieldType.Date, format = DateFormat.date_time)
    private Instant acknowledgedAt;

    @Field(type = FieldType.Date, format = DateFormat.date_time)
    private Instant resolvedAt;
}
