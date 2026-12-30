package com.portfolio.notify.presentation.controller;

import java.util.List;
import java.util.Map;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
public class OpenApiController {
    @GetMapping("/v3/api-docs")
    public Map<String, Object> openApi() {
        Map<String, Object> response = Map.of("description", "Created notification attempt", "content", Map.of("application/json", Map.of("schema", Map.of("$ref", "#/components/schemas/Notification"))));
        Map<String, Object> ok = Map.of("description", "Successful response");
        Map<String, Object> request = Map.of("required", true, "content", Map.of("application/json", Map.of("schema", Map.of("$ref", "#/components/schemas/NotificationRequest"))));
        Map<String, Object> paths = Map.of(
                "/api/health", Map.of("get", Map.of("summary", "Backend health", "responses", Map.of("200", ok))),
                "/api/notifications/send", Map.of("post", Map.of("summary", "Create a demo notification", "requestBody", request, "responses", Map.of("201", response))),
                "/api/notifications", Map.of("get", Map.of("summary", "Search notification history", "responses", Map.of("200", ok))),
                "/api/notifications/{id}", Map.of("get", Map.of("summary", "Get a notification", "responses", Map.of("200", ok, "404", Map.of("description", "Not found")))),
                "/api/notifications/stats", Map.of("get", Map.of("summary", "Dashboard metrics", "responses", Map.of("200", ok))),
                "/api/notifications/channels", Map.of("get", Map.of("summary", "List channel status", "responses", Map.of("200", ok))),
                "/api/notifications/channels/{channel}/config", Map.of("put", Map.of("summary", "Update demo channel controls", "responses", Map.of("200", ok))));
        return Map.of("openapi", "3.0.3", "info", Map.of("title", "Notification Dispatch Engine API", "version", "1.0.0", "description", "Demo-safe notification dispatch and history API."),
                "servers", List.of(Map.of("url", "http://localhost:8080")), "paths", paths,
                "components", Map.of("schemas", Map.of(
                        "NotificationRequest", Map.of("type", "object", "required", List.of("channel", "recipient", "message"), "properties", Map.of(
                                "channel", Map.of("type", "string", "enum", List.of("EMAIL", "SMS", "SLACK", "WHATSAPP")),
                                "recipient", Map.of("type", "string"), "subject", Map.of("type", "string"), "message", Map.of("type", "string"))),
                        "Notification", Map.of("type", "object", "properties", Map.of("id", Map.of("type", "integer", "format", "int64"), "channel", Map.of("type", "string"), "status", Map.of("type", "string", "enum", List.of("SUCCESS", "FAILED")), "demo", Map.of("type", "boolean"))))));
    }
}
