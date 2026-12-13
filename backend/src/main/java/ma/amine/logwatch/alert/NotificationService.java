package ma.amine.logwatch.alert;

import java.time.Duration;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.web.client.RestTemplateBuilder;
import org.springframework.stereotype.Service;
import org.springframework.web.client.RestClientException;
import org.springframework.web.client.RestTemplate;

/** Logs every alert change and, when a webhook URL is set, posts it as JSON. */
@Slf4j
@Service
public class NotificationService {

    private final RestTemplate restTemplate;
    private final String webhookUrl;

    public NotificationService(RestTemplateBuilder builder,
                               @Value("${logwatch.notification.webhook-url:}") String webhookUrl) {
        this.restTemplate = builder
                .connectTimeout(Duration.ofSeconds(3))
                .readTimeout(Duration.ofSeconds(3))
                .build();
        this.webhookUrl = webhookUrl;
    }

    public void send(Alert alert) {
        log.warn("ALERT {} [{}] {} {}: {}", alert.getStatus(), alert.getSeverity(), alert.getRule(),
                alert.getService(), alert.getMessage());
        if (webhookUrl.isBlank()) {
            return;
        }
        try {
            restTemplate.postForEntity(webhookUrl, alert, Void.class);
        } catch (RestClientException e) {
            // The URL may hold a secret token: log the failure type only.
            log.error("Webhook notification failed: {}", e.getClass().getSimpleName());
        }
    }
}
