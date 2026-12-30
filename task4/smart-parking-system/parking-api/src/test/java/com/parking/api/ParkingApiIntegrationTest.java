package com.parking.api;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.http.HttpMethod;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.request.MockMvcRequestBuilders;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.Callable;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicInteger;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Full-stack tests against the embedded H2 fallback database.
 *
 * PARKING_ENV_FILE points at a nonexistent file so no real DATABASE_URL is
 * picked up from a .env file; the system properties are set in a static block
 * because DatabaseEnvironmentPostProcessor reads the environment before
 * @SpringBootTest properties are applied. The H2 database is a file under the
 * module directory and survives between runs, so every test uses a unique
 * registration number and exits its vehicles again.
 *
 * The server still starts on a random port, but requests go through MockMvc
 * instead of a real HTTP client so the tests do not depend on loopback TCP
 * being available in restricted CI sandboxes. MockMvc dispatches through the
 * real DispatcherServlet, controllers, services and database, and concurrent
 * perform() calls run on separate threads with separate transactions.
 */
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT, properties = {
        "PARKING_ENV_FILE=/nonexistent/smart-parking-test.env",
        "PARKING_DB_SCHEMA=smart_parking"
})
@AutoConfigureMockMvc
class ParkingApiIntegrationTest {

    static {
        System.setProperty("PARKING_ENV_FILE", "/nonexistent/smart-parking-test.env");
        System.setProperty("PARKING_DB_SCHEMA", "smart_parking");
        // Blank beats any DATABASE_URL from the process environment (system
        // properties outrank system environment in Spring's property sources),
        // forcing the H2 fallback in DatabaseEnvironmentPostProcessor.
        System.setProperty("DATABASE_URL", "");
    }

    private static final String RUN = UUID.randomUUID().toString().substring(0, 8).toUpperCase();
    private static final AtomicInteger SEQUENCE = new AtomicInteger();

    @Autowired
    private MockMvc mockMvc;

    private final ObjectMapper mapper = new ObjectMapper();

    private String uniqueRegistration(String tag) {
        return tag + RUN + SEQUENCE.incrementAndGet();
    }

    private ResponseEntity<String> exchange(HttpMethod method, String path, String jsonBody) {
        try {
            var request = MockMvcRequestBuilders.request(method, path)
                    .contentType(MediaType.APPLICATION_JSON);
            if (jsonBody != null) {
                request.content(jsonBody);
            }
            var result = mockMvc.perform(request).andReturn();
            if (result.getResponse().getStatus() >= 500 && result.getResolvedException() != null) {
                // The API error body deliberately hides internal causes; surface them in test output.
                result.getResolvedException().printStackTrace(System.err);
            }
            return new ResponseEntity<>(result.getResponse().getContentAsString(),
                    HttpStatus.valueOf(result.getResponse().getStatus()));
        } catch (Exception e) {
            throw new IllegalStateException("MockMvc request failed: " + method + " " + path, e);
        }
    }

    private ResponseEntity<String> entry(String registration, String vehicleType) {
        return exchange(HttpMethod.POST, "/api/parking/entry",
                "{\"registrationNumber\":\"" + registration + "\",\"vehicleType\":\"" + vehicleType + "\"}");
    }

    private JsonNode entryOk(String registration, String vehicleType) throws Exception {
        ResponseEntity<String> response = entry(registration, vehicleType);
        assertThat(response.getStatusCode().value()).as("entry body: %s", response.getBody()).isEqualTo(201);
        return mapper.readTree(response.getBody());
    }

    private ResponseEntity<String> exit(String ticketNumber, String idempotencyKey) {
        return exchange(HttpMethod.POST, "/api/parking/exit",
                "{\"ticketNumber\":\"" + ticketNumber + "\",\"paymentMethod\":\"CASH\","
                        + "\"idempotencyKey\":\"" + idempotencyKey + "\"}");
    }

    private void exitQuietly(String ticketNumber) {
        if (ticketNumber != null) {
            exit(ticketNumber, "cleanup-" + UUID.randomUUID());
        }
    }

    private JsonNode getOk(String path) throws Exception {
        ResponseEntity<String> response = exchange(HttpMethod.GET, path, null);
        assertThat(response.getStatusCode().value()).as("GET %s body: %s", path, response.getBody()).isEqualTo(200);
        return mapper.readTree(response.getBody());
    }

    @Test
    void entryReturns201WithTicket() throws Exception {
        String registration = uniqueRegistration("ENT");
        JsonNode ticket = entryOk(registration, "COMPACT_CAR");
        try {
            assertThat(ticket.get("ticketNumber").asText()).matches("PKG-\\d{4}-\\d{6}");
            assertThat(ticket.get("registrationNumber").asText()).isEqualTo(registration);
            assertThat(ticket.get("vehicleType").asText()).isEqualTo("COMPACT_CAR");
            assertThat(ticket.get("status").asText()).isEqualTo("ACTIVE");
            assertThat(ticket.get("floorNumber").asInt()).isGreaterThanOrEqualTo(1);
            assertThat(ticket.get("slotNumber").asText()).isNotBlank();
            assertThat(ticket.get("hourlyRate").asDouble()).isPositive();
        } finally {
            exitQuietly(ticket.get("ticketNumber").asText());
        }
    }

    @Test
    void duplicateEntryForParkedVehicleReturns409() throws Exception {
        String registration = uniqueRegistration("DUP");
        JsonNode ticket = entryOk(registration, "COMPACT_CAR");
        try {
            ResponseEntity<String> duplicate = entry(registration, "COMPACT_CAR");

            assertThat(duplicate.getStatusCode().value()).isEqualTo(409);
            JsonNode error = mapper.readTree(duplicate.getBody());
            assertThat(error.get("status").asInt()).isEqualTo(409);
            assertThat(error.get("error").asText()).isEqualTo("CONFLICT");
            assertThat(error.get("message").asText()).contains(registration);
            assertThat(error.get("path").asText()).isEqualTo("/api/parking/entry");
        } finally {
            exitQuietly(ticket.get("ticketNumber").asText());
        }
    }

    @Test
    void estimateReturnsFeeForActiveTicket() throws Exception {
        String registration = uniqueRegistration("EST");
        JsonNode ticket = entryOk(registration, "COMPACT_CAR");
        try {
            JsonNode estimate = getOk("/api/parking/exit/estimate?ticketNumber="
                    + ticket.get("ticketNumber").asText());

            assertThat(estimate.get("ticketNumber").asText()).isEqualTo(ticket.get("ticketNumber").asText());
            assertThat(estimate.get("registrationNumber").asText()).isEqualTo(registration);
            assertThat(estimate.get("billableHours").asLong()).isGreaterThanOrEqualTo(1);
            assertThat(estimate.get("estimatedFee").asDouble()).isPositive();
        } finally {
            exitQuietly(ticket.get("ticketNumber").asText());
        }
    }

    @Test
    void exitReturnsReceiptAndFreesSlot() throws Exception {
        String registration = uniqueRegistration("EXT");
        JsonNode ticket = entryOk(registration, "COMPACT_CAR");
        String ticketNumber = ticket.get("ticketNumber").asText();
        int floorNumber = ticket.get("floorNumber").asInt();
        String slotNumber = ticket.get("slotNumber").asText();
        String idempotencyKey = "exit-" + UUID.randomUUID();

        ResponseEntity<String> response = exit(ticketNumber, idempotencyKey);
        assertThat(response.getStatusCode().value()).as("exit body: %s", response.getBody()).isEqualTo(200);
        JsonNode receipt = mapper.readTree(response.getBody());
        assertThat(receipt.get("ticketNumber").asText()).isEqualTo(ticketNumber);
        assertThat(receipt.get("registrationNumber").asText()).isEqualTo(registration);
        assertThat(receipt.get("paymentStatus").asText()).isEqualTo("SUCCESS");
        assertThat(receipt.get("ticketStatus").asText()).isEqualTo("COMPLETED");
        assertThat(receipt.get("totalAmount").asDouble()).isPositive();
        assertThat(receipt.get("receiptText").asText()).contains(ticketNumber);

        // Repeating the exit with the same idempotency key returns the same receipt.
        ResponseEntity<String> duplicate = exit(ticketNumber, idempotencyKey);
        assertThat(duplicate.getStatusCode().value()).isEqualTo(200);
        JsonNode duplicateReceipt = mapper.readTree(duplicate.getBody());
        assertThat(duplicateReceipt.get("totalAmount").asDouble())
                .isEqualTo(receipt.get("totalAmount").asDouble());

        JsonNode slots = getOk("/api/parking/slots");
        JsonNode freed = null;
        for (JsonNode slot : slots) {
            if (slot.get("floorNumber").asInt() == floorNumber
                    && slot.get("slotNumber").asText().equals(slotNumber)) {
                freed = slot;
            }
        }
        assertThat(freed).as("slot %s on floor %d", slotNumber, floorNumber).isNotNull();
        assertThat(freed.get("status").asText()).isEqualTo("AVAILABLE");
    }

    @Test
    void historyContainsCompletedTicket() throws Exception {
        String registration = uniqueRegistration("HIS");
        JsonNode ticket = entryOk(registration, "MOTORCYCLE");
        exitQuietly(ticket.get("ticketNumber").asText());

        JsonNode history = getOk("/api/tickets/history?search=" + registration);

        assertThat(history.get("total").asLong()).isGreaterThanOrEqualTo(1);
        JsonNode first = history.get("items").get(0);
        assertThat(first.get("registrationNumber").asText()).isEqualTo(registration);
        assertThat(first.get("status").asText()).isEqualTo("COMPLETED");
        assertThat(first.get("totalAmount").asDouble()).isPositive();
    }

    @Test
    void pricingCanBeUpdatedAndReadBack() throws Exception {
        JsonNode original = pricingFor("MOTORCYCLE");
        String update = "{\"hourlyRate\":25.00,\"peakMultiplier\":1.6000,"
                + "\"weekendMultiplier\":1.3000,\"active\":true}";
        try {
            ResponseEntity<String> response = exchange(HttpMethod.PUT, "/api/pricing/MOTORCYCLE", update);
            assertThat(response.getStatusCode().value()).as("pricing body: %s", response.getBody()).isEqualTo(200);
            JsonNode updated = mapper.readTree(response.getBody());
            assertThat(updated.get("vehicleType").asText()).isEqualTo("MOTORCYCLE");
            assertThat(updated.get("hourlyRate").asDouble()).isEqualTo(25.00);
            assertThat(updated.get("peakMultiplier").asDouble()).isEqualTo(1.6);
            assertThat(updated.get("weekendMultiplier").asDouble()).isEqualTo(1.3);
            assertThat(updated.get("active").asBoolean()).isTrue();

            JsonNode readBack = pricingFor("MOTORCYCLE");
            assertThat(readBack.get("hourlyRate").asDouble()).isEqualTo(25.00);
        } finally {
            String restore = "{\"hourlyRate\":" + original.get("hourlyRate").asText()
                    + ",\"peakMultiplier\":" + original.get("peakMultiplier").asText()
                    + ",\"weekendMultiplier\":" + original.get("weekendMultiplier").asText()
                    + ",\"active\":" + original.get("active").asBoolean() + "}";
            exchange(HttpMethod.PUT, "/api/pricing/MOTORCYCLE", restore);
        }
    }

    private JsonNode pricingFor(String vehicleType) throws Exception {
        for (JsonNode rule : getOk("/api/pricing")) {
            if (rule.get("vehicleType").asText().equals(vehicleType)) {
                return rule;
            }
        }
        throw new AssertionError("No pricing rule for " + vehicleType);
    }

    @Test
    void overviewReturnsLotSummary() throws Exception {
        JsonNode overview = getOk("/api/parking/overview");

        assertThat(overview.get("lotName").asText()).isNotBlank();
        assertThat(overview.get("totalCapacity").asInt()).isPositive();
        assertThat(overview.get("availableSlots").asInt()
                + overview.get("occupiedSlots").asInt()
                + overview.get("outOfServiceSlots").asInt())
                .isLessThanOrEqualTo(overview.get("totalCapacity").asInt());
        assertThat(overview.get("currency").asText()).isNotBlank();
        assertThat(overview.get("floors").size()).isGreaterThanOrEqualTo(1);
        assertThat(overview.get("weeklyRevenue").size()).isEqualTo(7);
    }

    @Test
    void reportEndpointsReturnData() throws Exception {
        JsonNode revenue = getOk("/api/reports/revenue?period=DAILY");
        assertThat(revenue.get("period").asText()).isEqualTo("DAILY");
        assertThat(revenue.get("days").size()).isEqualTo(1);
        assertThat(revenue.get("totalRevenue").asDouble()).isGreaterThanOrEqualTo(0);

        JsonNode occupancy = getOk("/api/reports/occupancy");
        assertThat(occupancy.get("totalCapacity").asInt()).isPositive();
        assertThat(occupancy.get("floors").size()).isGreaterThanOrEqualTo(1);

        JsonNode vehicles = getOk("/api/reports/vehicles");
        assertThat(vehicles.size()).isEqualTo(4);

        JsonNode availability = getOk("/api/parking/availability");
        assertThat(availability.get("totalCapacity").asInt())
                .isEqualTo(occupancy.get("totalCapacity").asInt());
    }

    @Test
    void validationFailureReturnsErrorShape() throws Exception {
        ResponseEntity<String> response = exchange(HttpMethod.POST, "/api/parking/entry",
                "{\"registrationNumber\":\"\",\"vehicleType\":null}");

        assertThat(response.getStatusCode().value()).isEqualTo(400);
        JsonNode error = mapper.readTree(response.getBody());
        assertThat(error.get("timestamp").asText()).isNotBlank();
        assertThat(error.get("status").asInt()).isEqualTo(400);
        assertThat(error.get("error").asText()).isEqualTo("BAD_REQUEST");
        assertThat(error.get("message").asText())
                .containsAnyOf("registrationNumber", "vehicleType");
        assertThat(error.get("path").asText()).isEqualTo("/api/parking/entry");
    }

    @Test
    void invalidRegistrationReturns400() throws Exception {
        ResponseEntity<String> response = entry("!!", "COMPACT_CAR");

        assertThat(response.getStatusCode().value()).isEqualTo(400);
        JsonNode error = mapper.readTree(response.getBody());
        assertThat(error.get("status").asInt()).isEqualTo(400);
        assertThat(error.get("message").asText()).contains("Registration");
    }

    @Test
    void parallelEntriesForSameRegistrationSucceedExactlyOnce() throws Exception {
        String registration = uniqueRegistration("RACE");
        int threads = 8;
        List<Callable<ResponseEntity<String>>> calls = new ArrayList<>();
        for (int i = 0; i < threads; i++) {
            calls.add(() -> entry(registration, "COMPACT_CAR"));
        }

        List<ResponseEntity<String>> responses = runInParallel(calls);

        List<ResponseEntity<String>> successes = responses.stream()
                .filter(r -> r.getStatusCode().value() == 201).toList();
        List<ResponseEntity<String>> conflicts = responses.stream()
                .filter(r -> r.getStatusCode().value() == 409).toList();
        assertThat(successes).as("responses: %s", describe(responses)).hasSize(1);
        assertThat(conflicts).as("responses: %s", describe(responses)).hasSize(threads - 1);

        exitQuietly(mapper.readTree(successes.get(0).getBody()).get("ticketNumber").asText());
    }

    @Test
    void parallelEntriesForManyVehiclesNeverDoubleAssignSlot() throws Exception {
        int vehicles = 10;
        List<Callable<ResponseEntity<String>>> calls = new ArrayList<>();
        for (int i = 0; i < vehicles; i++) {
            String registration = uniqueRegistration("PAR");
            calls.add(() -> entry(registration, "COMPACT_CAR"));
        }

        List<ResponseEntity<String>> responses = runInParallel(calls);

        List<String> ticketNumbers = new ArrayList<>();
        try {
            assertThat(responses).as("responses: %s", describe(responses))
                    .allSatisfy(r -> assertThat(r.getStatusCode().value()).isEqualTo(201));
            List<String> assignedSlots = new ArrayList<>();
            for (ResponseEntity<String> response : responses) {
                JsonNode ticket = mapper.readTree(response.getBody());
                ticketNumbers.add(ticket.get("ticketNumber").asText());
                assignedSlots.add(ticket.get("floorNumber").asInt() + "/" + ticket.get("slotNumber").asText());
            }
            assertThat(assignedSlots).doesNotHaveDuplicates();
            assertThat(ticketNumbers).doesNotHaveDuplicates();
        } finally {
            ticketNumbers.forEach(this::exitQuietly);
        }
    }

    private List<ResponseEntity<String>> runInParallel(List<Callable<ResponseEntity<String>>> calls)
            throws Exception {
        ExecutorService executor = Executors.newFixedThreadPool(calls.size());
        CountDownLatch ready = new CountDownLatch(calls.size());
        CountDownLatch start = new CountDownLatch(1);
        try {
            List<Future<ResponseEntity<String>>> futures = new ArrayList<>();
            for (Callable<ResponseEntity<String>> call : calls) {
                futures.add(executor.submit(() -> {
                    ready.countDown();
                    start.await(10, TimeUnit.SECONDS);
                    return call.call();
                }));
            }
            assertThat(ready.await(10, TimeUnit.SECONDS)).isTrue();
            start.countDown();
            List<ResponseEntity<String>> responses = new ArrayList<>();
            for (Future<ResponseEntity<String>> future : futures) {
                responses.add(future.get(60, TimeUnit.SECONDS));
            }
            return responses;
        } finally {
            executor.shutdownNow();
        }
    }

    private String describe(List<ResponseEntity<String>> responses) {
        StringBuilder description = new StringBuilder();
        for (ResponseEntity<String> response : responses) {
            description.append(response.getStatusCode().value()).append(' ')
                    .append(response.getBody()).append("; ");
        }
        return description.toString();
    }
}
