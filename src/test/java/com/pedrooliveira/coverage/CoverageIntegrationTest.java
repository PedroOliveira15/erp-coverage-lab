package com.pedrooliveira.coverage;

import com.jayway.jsonpath.JsonPath;
import com.pedrooliveira.coverage.simulator.SimulatedErp;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.Test;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.web.server.LocalServerPort;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;

import java.io.IOException;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.time.Duration;

import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.api.Assertions.assertAll;

@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
class CoverageIntegrationTest {

    private static SimulatedErp erp;

    @LocalServerPort
    private int port;

    @DynamicPropertySource
    static void stubConfiguration(DynamicPropertyRegistry properties) throws IOException {
        erp = SimulatedErp.start(0);
        properties.add("erp.base-url", erp::baseUrl);
    }

    @AfterAll
    static void stopStub() {
        if (erp != null) {
            erp.close();
        }
    }

    @Test
    void confirmsCoverageForAddressInsideTheServiceRange() throws Exception {
        HttpResponse<String> response = lookup("00000-100", 120);
        assertThat(response.statusCode()).isEqualTo(200);
        assertThat(JsonPath.<Boolean>read(response.body(), "$.covered")).isTrue();
    }

    @Test
    void returnsNotCoveredForAddressOutsideTheServiceRange() throws Exception {
        HttpResponse<String> response = lookup("00000100", 250);
        assertThat(response.statusCode()).isEqualTo(200);
        assertThat(JsonPath.<Boolean>read(response.body(), "$.covered")).isFalse();
    }

    @Test
    void reportsErpOutageWithoutReturningACoverageDecision() throws Exception {
        assertErpUnavailable(lookup("00000-900", 120));
    }

    @Test
    void reportsErpTimeoutWithoutReturningACoverageDecision() throws Exception {
        assertErpUnavailable(lookup("00000-901", 120));
    }

    @Test
    void reportsAnIncompleteErpResponseAsUnavailable() throws Exception {
        assertErpUnavailable(lookup("00000-902", 120));
    }

    @Test
    void rejectsInvalidAddressesWithBadRequest() throws Exception {
        HttpResponse<String> response = lookup("00000-900", 0);
        assertThat(response.statusCode()).isEqualTo(400);
        assertThat(JsonPath.<String>read(response.body(), "$.code")).isEqualTo("INVALID_ADDRESS");
    }

    private HttpResponse<String> lookup(String postalCode, int number) throws Exception {
        String body = """
                {"postalCode":"%s","number":%d}
                """.formatted(postalCode, number);
        HttpRequest request = HttpRequest.newBuilder(URI.create("http://127.0.0.1:" + port + "/api/coverage"))
                .timeout(Duration.ofSeconds(8))
                .header("Content-Type", "application/json")
                .POST(HttpRequest.BodyPublishers.ofString(body))
                .build();
        try (HttpClient client = HttpClient.newHttpClient()) {
            return client.send(request, HttpResponse.BodyHandlers.ofString());
        }
    }

    private static void assertErpUnavailable(HttpResponse<String> response) {
        assertAll(
                () -> assertThat(response.statusCode()).isEqualTo(503),
                () -> assertThat(response.headers().firstValue("Content-Type")).hasValueSatisfying(
                        value -> assertThat(value).startsWith("application/problem+json")),
                () -> assertThat(JsonPath.<String>read(response.body(), "$.code")).isEqualTo("ERP_UNAVAILABLE"),
                () -> assertThat(response.body()).doesNotContain("covered", "SIMULATED_OUTAGE")
        );
    }
}
