package com.neome.server;

import com.google.gson.Gson;
import com.neome.dto.MsgQuery;
import com.neome.dto.SigCacheMetrics;
import com.neome.dto.SigQueryResult;
import org.junit.jupiter.api.*;

import java.io.IOException;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.time.Duration;

import static org.junit.jupiter.api.Assertions.*;

@DisplayName("QueryCacheServer Integration Tests")
@TestMethodOrder(MethodOrderer.OrderAnnotation.class)
class QueryCacheServerIntegrationTest {

    private static QueryCacheServer server;
    private static HttpClient httpClient;
    private static Gson gson;
    private static final String BASE_URL = "http://localhost:8090";

    @BeforeAll
    static void startServer() throws Exception {
        gson = new Gson();
        httpClient = HttpClient.newBuilder()
            .connectTimeout(Duration.ofSeconds(5))
            .build();

        server = new QueryCacheServer(9091, 100);

        // Start server in a separate thread
        new Thread(() -> {
            try {
                server.start();
            } catch (Exception e) {
                e.printStackTrace();
            }
        }).start();

        // Wait for server to start
        Thread.sleep(2000);
    }

    @AfterAll
    static void stopServer() {
        if (server != null) {
            server.shutdown();
        }
    }

    @Test
    @Order(1)
    @DisplayName("Should execute valid SQL query via HTTP endpoint")
    void testExecuteValidQuery() throws Exception {
        MsgQuery request = new MsgQuery("SELECT * FROM users WHERE id = 123");

        String jsonRequest = gson.toJson(request);

        HttpRequest httpRequest = HttpRequest.newBuilder()
            .uri(URI.create(BASE_URL + "/api/v1/execute"))
            .header("Content-Type", "application/json")
            .POST(HttpRequest.BodyPublishers.ofString(jsonRequest))
            .build();

        HttpResponse<String> response = httpClient.send(httpRequest, HttpResponse.BodyHandlers.ofString());

        assertEquals(200, response.statusCode());

        SigQueryResult result = gson.fromJson(response.body(), SigQueryResult.class);
        assertTrue(result.isSuccess());
        assertNotNull(result.getPlan());
        assertNotNull(result.getNormalizedQuery());
        assertFalse(result.isCacheHit()); // First execution should be cache miss
    }

    @Test
    @Order(2)
    @DisplayName("Should return cache hit on second execution")
    void testCacheHit() throws Exception {
        String sql = "SELECT * FROM products WHERE price > 100";

        MsgQuery request = new MsgQuery(sql);
        String jsonRequest = gson.toJson(request);

        HttpRequest httpRequest = HttpRequest.newBuilder()
            .uri(URI.create(BASE_URL + "/api/v1/execute"))
            .header("Content-Type", "application/json")
            .POST(HttpRequest.BodyPublishers.ofString(jsonRequest))
            .build();

        // First execution
        HttpResponse<String> response1 = httpClient.send(httpRequest, HttpResponse.BodyHandlers.ofString());
        SigQueryResult result1 = gson.fromJson(response1.body(), SigQueryResult.class);
        assertFalse(result1.isCacheHit());

        // Second execution - should hit cache
        HttpResponse<String> response2 = httpClient.send(httpRequest, HttpResponse.BodyHandlers.ofString());
        SigQueryResult result2 = gson.fromJson(response2.body(), SigQueryResult.class);
        assertTrue(result2.isCacheHit());
    }

    @Test
    @Order(3)
    @DisplayName("Should retrieve cache metrics via HTTP endpoint")
    void testGetMetrics() throws Exception {
        HttpRequest httpRequest = HttpRequest.newBuilder()
            .uri(URI.create(BASE_URL + "/api/v1/metrics"))
            .GET()
            .build();

        HttpResponse<String> response = httpClient.send(httpRequest, HttpResponse.BodyHandlers.ofString());

        assertEquals(200, response.statusCode());

        SigCacheMetrics metrics = gson.fromJson(response.body(), SigCacheMetrics.class);
        assertNotNull(metrics);
        assertTrue(metrics.getTotalQueries() >= 0);
        assertTrue(metrics.getHits() >= 0);
        assertTrue(metrics.getMisses() >= 0);
    }

    @Test
    @Order(4)
    @DisplayName("Should return error for invalid SQL")
    void testInvalidSql() throws Exception {
        MsgQuery request = new MsgQuery("INVALID SQL QUERY");

        String jsonRequest = gson.toJson(request);

        HttpRequest httpRequest = HttpRequest.newBuilder()
            .uri(URI.create(BASE_URL + "/api/v1/execute"))
            .header("Content-Type", "application/json")
            .POST(HttpRequest.BodyPublishers.ofString(jsonRequest))
            .build();

        HttpResponse<String> response = httpClient.send(httpRequest, HttpResponse.BodyHandlers.ofString());

        assertEquals(200, response.statusCode()); // Server responds with 200 but includes error in body

        SigQueryResult result = gson.fromJson(response.body(), SigQueryResult.class);
        assertFalse(result.isSuccess());
        assertNotNull(result.getErrorMessage());
    }

    @Test
    @Order(5)
    @DisplayName("Should return 404 for unknown endpoint")
    void testUnknownEndpoint() throws Exception {
        HttpRequest httpRequest = HttpRequest.newBuilder()
            .uri(URI.create(BASE_URL + "/api/v1/unknown"))
            .GET()
            .build();

        HttpResponse<String> response = httpClient.send(httpRequest, HttpResponse.BodyHandlers.ofString());

        assertEquals(404, response.statusCode());
    }

    @Test
    @Order(6)
    @DisplayName("Should return 405 for wrong HTTP method")
    void testWrongHttpMethod() throws Exception {
        HttpRequest httpRequest = HttpRequest.newBuilder()
            .uri(URI.create(BASE_URL + "/api/v1/execute"))
            .GET()
            .build();

        HttpResponse<String> response = httpClient.send(httpRequest, HttpResponse.BodyHandlers.ofString());

        assertEquals(405, response.statusCode());
    }

    @Test
    @Order(7)
    @DisplayName("Should handle malformed JSON request")
    void testMalformedJson() throws Exception {
        String malformedJson = "{invalid json}";

        HttpRequest httpRequest = HttpRequest.newBuilder()
            .uri(URI.create(BASE_URL + "/api/v1/execute"))
            .header("Content-Type", "application/json")
            .POST(HttpRequest.BodyPublishers.ofString(malformedJson))
            .build();

        HttpResponse<String> response = httpClient.send(httpRequest, HttpResponse.BodyHandlers.ofString());

        assertEquals(400, response.statusCode());
    }

    @Test
    @Order(8)
    @DisplayName("Should handle concurrent requests")
    void testConcurrentRequests() throws Exception {
        int threadCount = 10;
        Thread[] threads = new Thread[threadCount];

        for (int i = 0; i < threadCount; i++) {
            final int threadId = i;
            threads[i] = new Thread(() -> {
                try {
                    MsgQuery request = new MsgQuery("SELECT * FROM table" + threadId + " WHERE id = 1");

                    String jsonRequest = gson.toJson(request);

                    HttpRequest httpRequest = HttpRequest.newBuilder()
                        .uri(URI.create(BASE_URL + "/api/v1/execute"))
                        .header("Content-Type", "application/json")
                        .POST(HttpRequest.BodyPublishers.ofString(jsonRequest))
                        .build();

                    HttpResponse<String> response = httpClient.send(httpRequest, HttpResponse.BodyHandlers.ofString());

                    assertEquals(200, response.statusCode());
                } catch (IOException | InterruptedException e) {
                    fail("Concurrent request failed: " + e.getMessage());
                }
            });
            threads[i].start();
        }

        for (Thread thread : threads) {
            thread.join();
        }
    }

    @Test
    @Order(9)
    @DisplayName("Should normalize semantically equivalent queries")
    void testSemanticEquivalence() throws Exception {
        String sql1 = "SELECT name FROM users WHERE id = 1 AND age = 25";
        String sql2 = "SELECT name FROM users WHERE age = 25 AND id = 1";

        MsgQuery request1 = new MsgQuery(sql1);

        MsgQuery request2 = new MsgQuery(sql2);

        HttpRequest httpRequest1 = HttpRequest.newBuilder()
            .uri(URI.create(BASE_URL + "/api/v1/execute"))
            .header("Content-Type", "application/json")
            .POST(HttpRequest.BodyPublishers.ofString(gson.toJson(request1)))
            .build();

        HttpRequest httpRequest2 = HttpRequest.newBuilder()
            .uri(URI.create(BASE_URL + "/api/v1/execute"))
            .header("Content-Type", "application/json")
            .POST(HttpRequest.BodyPublishers.ofString(gson.toJson(request2)))
            .build();

        HttpResponse<String> response1 = httpClient.send(httpRequest1, HttpResponse.BodyHandlers.ofString());
        HttpResponse<String> response2 = httpClient.send(httpRequest2, HttpResponse.BodyHandlers.ofString());

        SigQueryResult result1 = gson.fromJson(response1.body(), SigQueryResult.class);
        SigQueryResult result2 = gson.fromJson(response2.body(), SigQueryResult.class);

        // Both should succeed
        assertTrue(result1.isSuccess());
        assertTrue(result2.isSuccess());

        // Normalized queries should match
        assertEquals(result1.getNormalizedQuery(), result2.getNormalizedQuery());
    }

    @Test
    @Order(10)
    @DisplayName("Should update metrics correctly")
    void testMetricsAccuracy() throws Exception {
        // Get initial metrics
        HttpRequest metricsRequest = HttpRequest.newBuilder()
            .uri(URI.create(BASE_URL + "/api/v1/metrics"))
            .GET()
            .build();

        HttpResponse<String> initialResponse = httpClient.send(metricsRequest, HttpResponse.BodyHandlers.ofString());
        SigCacheMetrics initialMetrics = gson.fromJson(initialResponse.body(), SigCacheMetrics.class);

        // Execute a new query
        MsgQuery request = new MsgQuery("SELECT * FROM metrics_test WHERE id = 999");

        HttpRequest queryRequest = HttpRequest.newBuilder()
            .uri(URI.create(BASE_URL + "/api/v1/execute"))
            .header("Content-Type", "application/json")
            .POST(HttpRequest.BodyPublishers.ofString(gson.toJson(request)))
            .build();

        httpClient.send(queryRequest, HttpResponse.BodyHandlers.ofString());

        // Get updated metrics
        HttpResponse<String> updatedResponse = httpClient.send(metricsRequest, HttpResponse.BodyHandlers.ofString());
        SigCacheMetrics updatedMetrics = gson.fromJson(updatedResponse.body(), SigCacheMetrics.class);

        // Total queries should have increased by 1
        assertEquals(initialMetrics.getTotalQueries() + 1, updatedMetrics.getTotalQueries());
    }
}
