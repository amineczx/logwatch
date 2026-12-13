package ma.amine.logwatch.alert;

import co.elastic.clients.elasticsearch._types.query_dsl.Query;
import jakarta.annotation.PostConstruct;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import lombok.RequiredArgsConstructor;
import ma.amine.logwatch.log.LogService;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.data.elasticsearch.client.elc.NativeQuery;
import org.springframework.data.elasticsearch.core.ElasticsearchOperations;
import org.springframework.data.elasticsearch.core.IndexOperations;
import org.springframework.data.elasticsearch.core.RefreshPolicy;
import org.springframework.data.elasticsearch.core.SearchHit;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.web.server.ResponseStatusException;

@Service
@RequiredArgsConstructor
public class AlertService {

    private static final int MAX_RESULTS = 500;

    private final ElasticsearchOperations operations;
    private final LogService logService;
    private final RuleEvaluator evaluator;
    private final NotificationService notifications;

    @PostConstruct
    void createIndex() {
        IndexOperations indexOps = operations.indexOps(Alert.class);
        if (!indexOps.exists()) {
            indexOps.createWithMapping();
        }
    }

    /** Synchronized with acknowledge so that neither overwrites the other. */
    public synchronized void evaluate(Instant now) {
        List<Breach> breaches = evaluator.evaluate(window -> logService.serviceMetrics(now.minus(window), now));
        var changes = AlertReconciler.reconcile(breaches, openAlerts(), now);
        changes.opened().forEach(alert -> notifications.send(save(alert)));
        changes.resolved().forEach(alert -> notifications.send(save(alert)));
    }

    /** Newest first; null filters are ignored. */
    public List<Alert> find(AlertStatus status, String service) {
        List<Query> filters = new ArrayList<>();
        if (status != null) {
            filters.add(Query.of(q -> q.term(t -> t.field("status").value(status.name()))));
        }
        if (service != null) {
            filters.add(Query.of(q -> q.term(t -> t.field("service").value(service))));
        }
        return search(Query.of(q -> q.bool(b -> b.filter(filters))));
    }

    public synchronized Alert acknowledge(String id) {
        Alert alert = operations.get(id, Alert.class);
        if (alert == null) {
            throw new ResponseStatusException(HttpStatus.NOT_FOUND, "Unknown alert");
        }
        if (alert.getStatus() == AlertStatus.RESOLVED) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "Alert already resolved");
        }
        if (alert.getStatus() == AlertStatus.ACTIVE) {
            alert.setStatus(AlertStatus.ACKNOWLEDGED);
            alert.setAcknowledgedAt(Instant.now());
            save(alert);
        }
        return alert;
    }

    private List<Alert> openAlerts() {
        Query resolved = Query.of(q -> q.term(t -> t.field("status").value(AlertStatus.RESOLVED.name())));
        return search(Query.of(q -> q.bool(b -> b.mustNot(resolved))));
    }

    private List<Alert> search(Query query) {
        NativeQuery nativeQuery = NativeQuery.builder()
                .withQuery(query)
                .withPageable(PageRequest.of(0, MAX_RESULTS, Sort.by(Sort.Direction.DESC, "triggeredAt")))
                .build();
        return operations.search(nativeQuery, Alert.class).getSearchHits().stream()
                .map(SearchHit::getContent)
                .toList();
    }

    /** Refreshed immediately so the next evaluation sees it and opens no duplicate. */
    private Alert save(Alert alert) {
        return operations.withRefreshPolicy(RefreshPolicy.IMMEDIATE).save(alert);
    }
}
