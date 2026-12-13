package ma.amine.logwatch.web;

import java.util.List;
import lombok.RequiredArgsConstructor;
import ma.amine.logwatch.alert.Alert;
import ma.amine.logwatch.alert.AlertService;
import ma.amine.logwatch.alert.AlertStatus;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/alerts")
@RequiredArgsConstructor
public class AlertController {

    private final AlertService alertService;

    @GetMapping
    public List<Alert> list(@RequestParam(required = false) AlertStatus status,
                            @RequestParam(required = false) String service) {
        return alertService.find(status, service);
    }

    @PostMapping("/{id}/acknowledge")
    public Alert acknowledge(@PathVariable String id) {
        return alertService.acknowledge(id);
    }
}
