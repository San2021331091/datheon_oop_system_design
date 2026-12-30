package com.portfolio.notify.presentation;

import static org.hamcrest.Matchers.hasSize;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;
import com.portfolio.notify.application.port.NotificationRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;
import com.fasterxml.jackson.databind.ObjectMapper;

@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
class NotificationApiIntegrationTest {
    @Autowired MockMvc mvc;
    @Autowired JdbcTemplate jdbcTemplate;
    @Autowired ObjectMapper objectMapper;

    @BeforeEach
    void clearHistory() {
        jdbcTemplate.update("DELETE FROM notification_history");
        jdbcTemplate.update("UPDATE channel_configuration SET enabled = TRUE, simulate_failure = FALSE");
    }

    @Test
    void healthAndChannelsAreAvailable() throws Exception {
        mvc.perform(get("/api/health")).andExpect(status().isOk()).andExpect(jsonPath("$.status").value("UP"));
        mvc.perform(get("/api/notifications/channels")).andExpect(status().isOk()).andExpect(jsonPath("$", hasSize(4)));
    }

    @Test
    void sendsPersistsAndReturnsDemoNotification() throws Exception {
        mvc.perform(post("/api/notifications/send").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"channel\":\"EMAIL\",\"recipient\":\"demo@example.com\",\"subject\":\"Welcome\",\"message\":\"Hello\"}"))
                .andExpect(status().isCreated()).andExpect(jsonPath("$.status").value("SUCCESS"))
                .andExpect(jsonPath("$.demo").value(true)).andExpect(jsonPath("$.id").isNumber());
        mvc.perform(get("/api/notifications")).andExpect(status().isOk()).andExpect(jsonPath("$", hasSize(1)));
        mvc.perform(get("/api/notifications/stats")).andExpect(status().isOk()).andExpect(jsonPath("$.total").value(1));
    }

    @Test
    void validationFailuresReturnHelpfulClientErrors() throws Exception {
        mvc.perform(post("/api/notifications/send").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"channel\":\"EMAIL\",\"recipient\":\"not-an-email\",\"message\":\"Hello\"}"))
                .andExpect(status().isBadRequest()).andExpect(jsonPath("$.message").exists());
    }

    @Test
    void invalidChannelReturnsBadRequest() throws Exception {
        mvc.perform(post("/api/notifications/send").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"channel\":\"TELEGRAM\",\"recipient\":\"demo@example.com\",\"subject\":\"Welcome\",\"message\":\"Hello\"}"))
                .andExpect(status().isBadRequest());
    }

    @Test
    void emptyJsonRequestReturnsBadRequest() throws Exception {
        mvc.perform(post("/api/notifications/send").contentType(MediaType.APPLICATION_JSON).content("null"))
                .andExpect(status().isBadRequest());
    }

    @Test
    void notificationDetailsCanBeReadById() throws Exception {
        MvcResult result = mvc.perform(post("/api/notifications/send").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"channel\":\"EMAIL\",\"recipient\":\"detail@example.com\",\"subject\":\"Details\",\"message\":\"Read this\"}"))
                .andExpect(status().isCreated()).andReturn();
        long id = objectMapper.readTree(result.getResponse().getContentAsString()).get("id").asLong();
        mvc.perform(get("/api/notifications/" + id)).andExpect(status().isOk())
                .andExpect(jsonPath("$.id").value(id)).andExpect(jsonPath("$.recipient").value("detail@example.com"));
    }

    @Test
    void disabledChannelRejectsNewDispatches() throws Exception {
        mvc.perform(put("/api/notifications/channels/SMS/config").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"enabled\":false,\"simulateFailure\":false}"))
                .andExpect(status().isOk()).andExpect(jsonPath("$.enabled").value(false));
        mvc.perform(post("/api/notifications/send").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"channel\":\"SMS\",\"recipient\":\"+1 555 010 0100\",\"message\":\"Hello\"}"))
                .andExpect(status().isConflict());
    }

    @Test
    void channelFailureCanBeConfiguredAndIsSavedToHistory() throws Exception {
        mvc.perform(put("/api/notifications/channels/EMAIL/config").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"enabled\":true,\"simulateFailure\":true}"))
                .andExpect(status().isOk()).andExpect(jsonPath("$.simulateFailure").value(true));
        mvc.perform(post("/api/notifications/send").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"channel\":\"EMAIL\",\"recipient\":\"demo@example.com\",\"subject\":\"Welcome\",\"message\":\"Hello\"}"))
                .andExpect(status().isCreated()).andExpect(jsonPath("$.status").value("FAILED"));
    }

    @Test
    void openApiDocumentIsPublished() throws Exception {
        mvc.perform(get("/v3/api-docs")).andExpect(status().isOk()).andExpect(jsonPath("$.openapi").value("3.0.3"));
    }
}
