package ma.amine.logwatch.web;

import static org.mockito.ArgumentMatchers.anyList;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.util.List;
import ma.amine.logwatch.log.LogEntry;
import ma.amine.logwatch.log.LogService;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.http.MediaType;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;

@WebMvcTest(LogController.class)
class LogControllerTest {

    private static final String VALID =
            "{\"service\":\"auth-service\",\"level\":\"INFO\",\"message\":\"ok\"}";

    @Autowired
    private MockMvc mockMvc;

    @MockitoBean
    private LogService logService;

    @Test
    void acceptsValidLog() throws Exception {
        when(logService.saveAll(anyList())).thenReturn(List.of(new LogEntry()));
        send("/api/logs", VALID).andExpect(status().isCreated());
    }

    @Test
    void rejectsInvalidLogs() throws Exception {
        send("/api/logs", "{\"level\":\"INFO\",\"message\":\"ok\"}").andExpect(status().isBadRequest());
        send("/api/logs", VALID.replace("INFO", "FATAL")).andExpect(status().isBadRequest());
        send("/api/logs", VALID.replace("\"ok\"", "\" \"")).andExpect(status().isBadRequest());
        verifyNoInteractions(logService);
    }

    @Test
    void rejectsEmptyOrPartlyInvalidBatch() throws Exception {
        send("/api/logs/batch", "[]").andExpect(status().isBadRequest());
        send("/api/logs/batch", "[" + VALID + ",{}]").andExpect(status().isBadRequest());
        verifyNoInteractions(logService);
    }

    @Test
    void rejectsBadSearchParameters() throws Exception {
        mockMvc.perform(get("/api/logs?size=500")).andExpect(status().isBadRequest());
        mockMvc.perform(get("/api/logs?page=100&size=200")).andExpect(status().isBadRequest());
        mockMvc.perform(get("/api/stats?from=2026-01-02T00:00:00Z&to=2026-01-01T00:00:00Z"))
                .andExpect(status().isBadRequest());
        verifyNoInteractions(logService);
    }

    private ResultActions send(String url, String body) throws Exception {
        return mockMvc.perform(post(url).contentType(MediaType.APPLICATION_JSON).content(body));
    }
}
