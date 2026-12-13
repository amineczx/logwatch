package ma.amine.logwatch.log;

import co.elastic.clients.elasticsearch._types.aggregations.Aggregate;
import co.elastic.clients.elasticsearch._types.aggregations.Aggregation;
import co.elastic.clients.elasticsearch._types.query_dsl.Operator;
import co.elastic.clients.elasticsearch._types.query_dsl.Query;
import java.time.Instant;
import java.time.ZoneOffset;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.data.elasticsearch.client.elc.ElasticsearchAggregations;
import org.springframework.data.elasticsearch.client.elc.NativeQuery;
import org.springframework.data.elasticsearch.core.ElasticsearchOperations;
import org.springframework.data.elasticsearch.core.SearchHit;
import org.springframework.data.elasticsearch.core.SearchHits;
import org.springframework.data.elasticsearch.core.mapping.IndexCoordinates;
import org.springframework.stereotype.Service;

@Service
@RequiredArgsConstructor
public class LogService {

    private static final DateTimeFormatter DAY =
            DateTimeFormatter.ofPattern("yyyy.MM.dd").withZone(ZoneOffset.UTC);
    private static final IndexCoordinates ALL = IndexCoordinates.of(LogEntry.INDEX_PATTERN);

    private final ElasticsearchOperations operations;

    public List<LogEntry> saveAll(List<LogEntry> entries) {
        Map<String, List<LogEntry>> byIndex = entries.stream()
                .collect(Collectors.groupingBy(e -> "logs-" + DAY.format(e.getTimestamp())));
        List<LogEntry> saved = new ArrayList<>(entries.size());
        byIndex.forEach((index, batch) ->
                operations.save(batch, IndexCoordinates.of(index)).forEach(saved::add));
        return saved;
    }

    public LogPage search(LogSearch search, int page, int size) {
        NativeQuery query = NativeQuery.builder()
                .withQuery(toQuery(search))
                .withPageable(PageRequest.of(page, size, Sort.by(Sort.Direction.DESC, "timestamp")))
                .withTrackTotalHits(true)
                .build();
        SearchHits<LogEntry> hits = operations.search(query, LogEntry.class, ALL);
        List<LogEntry> content = hits.getSearchHits().stream().map(SearchHit::getContent).toList();
        return new LogPage(content, page, size, hits.getTotalHits());
    }

    public long count(Instant from, Instant to) {
        return search(new LogSearch(null, null, from, to, null), 0, 1).totalElements();
    }

    public LogStats stats(Instant from, Instant to) {
        NativeQuery query = NativeQuery.builder()
                .withQuery(toQuery(new LogSearch(null, null, from, to, null)))
                .withAggregation("byLevel", Aggregation.of(a -> a.terms(t -> t.field("level").size(10))))
                .withAggregation("byService", Aggregation.of(a -> a.terms(t -> t.field("service").size(100))))
                .withMaxResults(0)
                .withTrackTotalHits(true)
                .build();
        SearchHits<LogEntry> hits = operations.search(query, LogEntry.class, ALL);
        ElasticsearchAggregations aggregations = (ElasticsearchAggregations) hits.getAggregations();
        return new LogStats(from, to, hits.getTotalHits(),
                buckets(aggregations, "byLevel"), buckets(aggregations, "byService"));
    }

    /** Per-service totals, errors and average duration between two instants. */
    public List<ServiceMetrics> serviceMetrics(Instant from, Instant to) {
        Query errors = Query.of(q -> q.term(t -> t.field("level").value(LogLevel.ERROR.name())));
        NativeQuery query = NativeQuery.builder()
                .withQuery(toQuery(new LogSearch(null, null, from, to, null)))
                .withAggregation("services", Aggregation.of(a -> a
                        .terms(t -> t.field("service").size(100))
                        .aggregations("errors", Aggregation.of(e -> e.filter(errors)))
                        .aggregations("timed", Aggregation.of(c -> c.valueCount(v -> v.field("durationMs"))))
                        .aggregations("duration", Aggregation.of(d -> d.avg(v -> v.field("durationMs"))))))
                .withMaxResults(0)
                .build();
        SearchHits<LogEntry> hits = operations.search(query, LogEntry.class, ALL);
        ElasticsearchAggregations aggregations = (ElasticsearchAggregations) hits.getAggregations();
        if (aggregations == null || aggregations.get("services") == null) {
            return List.of();
        }
        Aggregate services = aggregations.get("services").aggregation().getAggregate();
        if (!services.isSterms()) {
            return List.of();
        }
        return services.sterms().buckets().array().stream().map(bucket -> {
            long timed = (long) bucket.aggregations().get("timed").valueCount().value();
            double average = timed == 0 ? 0 : bucket.aggregations().get("duration").avg().value();
            return new ServiceMetrics(bucket.key().stringValue(), bucket.docCount(),
                    bucket.aggregations().get("errors").filter().docCount(), timed, average);
        }).toList();
    }

    private static Map<String, Long> buckets(ElasticsearchAggregations aggregations, String name) {
        Map<String, Long> counts = new LinkedHashMap<>();
        if (aggregations == null || aggregations.get(name) == null) {
            return counts;
        }
        Aggregate aggregate = aggregations.get(name).aggregation().getAggregate();
        // With no index yet, Elasticsearch returns no typed buckets.
        if (aggregate.isSterms()) {
            aggregate.sterms().buckets().array()
                    .forEach(b -> counts.put(b.key().stringValue(), b.docCount()));
        }
        return counts;
    }

    static Query toQuery(LogSearch search) {
        List<Query> filters = new ArrayList<>();
        if (search.service() != null) {
            filters.add(Query.of(q -> q.term(t -> t.field("service").value(search.service()))));
        }
        if (search.level() != null) {
            filters.add(Query.of(q -> q.term(t -> t.field("level").value(search.level().name()))));
        }
        if (search.from() != null || search.to() != null) {
            filters.add(Query.of(q -> q.range(r -> r.date(d -> {
                // Instant.toString() may omit millis, which the field format requires.
                d.field("timestamp").format("strict_date_optional_time_nanos");
                if (search.from() != null) {
                    d.gte(search.from().toString());
                }
                if (search.to() != null) {
                    d.lte(search.to().toString());
                }
                return d;
            }))));
        }
        if (search.q() != null && !search.q().isBlank()) {
            filters.add(Query.of(q -> q.match(m -> m.field("message").query(search.q()).operator(Operator.And))));
        }
        return Query.of(q -> q.bool(b -> b.filter(filters)));
    }
}
