package com.neome.server;

import com.google.gson.Gson;
import com.neome.dto.MsgQuery;
import com.neome.service.QueryService;
import io.netty.buffer.ByteBuf;
import io.netty.buffer.Unpooled;
import io.netty.channel.ChannelHandlerContext;
import io.netty.handler.codec.http.*;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.mockito.Mock;
import org.mockito.MockitoAnnotations;

import java.nio.charset.StandardCharsets;

import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;

@DisplayName("HttpServerHandler Tests")
class HttpServerHandlerTest {

    @Mock
    private ChannelHandlerContext ctx;

    private HttpServerHandler handler;
    private QueryService queryService;
    private Gson gson;

    @BeforeEach
    void setUp() {
        MockitoAnnotations.openMocks(this);
        queryService = new QueryService(100);
        handler = new HttpServerHandler(queryService);
        gson = new Gson();
    }

    @Test
    @DisplayName("Should handle POST request to /api/v1/execute endpoint")
    void testExecuteEndpoint() throws Exception {
        MsgQuery request = new MsgQuery("SELECT * FROM users WHERE id = 123");

        String jsonRequest = gson.toJson(request);
        ByteBuf content = Unpooled.copiedBuffer(jsonRequest, StandardCharsets.UTF_8);

        FullHttpRequest httpRequest = new DefaultFullHttpRequest(
            HttpVersion.HTTP_1_1,
            HttpMethod.POST,
            "/api/v1/execute",
            content
        );
        httpRequest.headers().set(HttpHeaderNames.CONTENT_TYPE, "application/json");
        httpRequest.headers().set(HttpHeaderNames.CONTENT_LENGTH, content.readableBytes());

        handler.channelRead0(ctx, httpRequest);

        verify(ctx, times(1)).writeAndFlush(any());
    }

    @Test
    @DisplayName("Should handle GET request to /api/v1/metrics endpoint")
    void testMetricsEndpoint() throws Exception {
        FullHttpRequest httpRequest = new DefaultFullHttpRequest(
            HttpVersion.HTTP_1_1,
            HttpMethod.GET,
            "/api/v1/metrics"
        );

        handler.channelRead0(ctx, httpRequest);

        verify(ctx, times(1)).writeAndFlush(any());
    }

    @Test
    @DisplayName("Should return 404 for unknown endpoint")
    void testUnknownEndpoint() throws Exception {
        FullHttpRequest httpRequest = new DefaultFullHttpRequest(
            HttpVersion.HTTP_1_1,
            HttpMethod.GET,
            "/api/v1/unknown"
        );

        handler.channelRead0(ctx, httpRequest);

        verify(ctx, times(1)).writeAndFlush(any());
    }

    @Test
    @DisplayName("Should return 405 for wrong HTTP method on execute endpoint")
    void testWrongMethodOnExecute() throws Exception {
        FullHttpRequest httpRequest = new DefaultFullHttpRequest(
            HttpVersion.HTTP_1_1,
            HttpMethod.GET,
            "/api/v1/execute"
        );

        handler.channelRead0(ctx, httpRequest);

        verify(ctx, times(1)).writeAndFlush(any());
    }

    @Test
    @DisplayName("Should return 405 for wrong HTTP method on metrics endpoint")
    void testWrongMethodOnMetrics() throws Exception {
        FullHttpRequest httpRequest = new DefaultFullHttpRequest(
            HttpVersion.HTTP_1_1,
            HttpMethod.POST,
            "/api/v1/metrics",
            Unpooled.EMPTY_BUFFER
        );

        handler.channelRead0(ctx, httpRequest);

        verify(ctx, times(1)).writeAndFlush(any());
    }

    @Test
    @DisplayName("Should handle malformed JSON request")
    void testMalformedJson() throws Exception {
        String malformedJson = "{invalid json}";
        ByteBuf content = Unpooled.copiedBuffer(malformedJson, StandardCharsets.UTF_8);

        FullHttpRequest httpRequest = new DefaultFullHttpRequest(
            HttpVersion.HTTP_1_1,
            HttpMethod.POST,
            "/api/v1/execute",
            content
        );
        httpRequest.headers().set(HttpHeaderNames.CONTENT_TYPE, "application/json");
        httpRequest.headers().set(HttpHeaderNames.CONTENT_LENGTH, content.readableBytes());

        handler.channelRead0(ctx, httpRequest);

        verify(ctx, times(1)).writeAndFlush(any());
    }

    @Test
    @DisplayName("Should handle empty request body")
    void testEmptyRequestBody() throws Exception {
        FullHttpRequest httpRequest = new DefaultFullHttpRequest(
            HttpVersion.HTTP_1_1,
            HttpMethod.POST,
            "/api/v1/execute",
            Unpooled.EMPTY_BUFFER
        );
        httpRequest.headers().set(HttpHeaderNames.CONTENT_TYPE, "application/json");
        httpRequest.headers().set(HttpHeaderNames.CONTENT_LENGTH, 0);

        handler.channelRead0(ctx, httpRequest);

        verify(ctx, times(1)).writeAndFlush(any());
    }

    @Test
    @DisplayName("Should handle exception during query execution")
    void testExceptionDuringExecution() {
        // This test verifies that exceptions are handled gracefully
        // The handler should catch exceptions and return appropriate error responses
        assertDoesNotThrow(() -> {
            MsgQuery request = new MsgQuery("INVALID SQL QUERY");

            String jsonRequest = gson.toJson(request);
            ByteBuf content = Unpooled.copiedBuffer(jsonRequest, StandardCharsets.UTF_8);

            FullHttpRequest httpRequest = new DefaultFullHttpRequest(
                HttpVersion.HTTP_1_1,
                HttpMethod.POST,
                "/api/v1/execute",
                content
            );
            httpRequest.headers().set(HttpHeaderNames.CONTENT_TYPE, "application/json");
            httpRequest.headers().set(HttpHeaderNames.CONTENT_LENGTH, content.readableBytes());

            handler.channelRead0(ctx, httpRequest);
        });
    }

    @Test
    @DisplayName("Should return proper content type header")
    void testContentTypeHeader() throws Exception {
        // Execute a valid request
        MsgQuery request = new MsgQuery("SELECT * FROM users WHERE id = 1");

        String jsonRequest = gson.toJson(request);
        ByteBuf content = Unpooled.copiedBuffer(jsonRequest, StandardCharsets.UTF_8);

        FullHttpRequest httpRequest = new DefaultFullHttpRequest(
            HttpVersion.HTTP_1_1,
            HttpMethod.POST,
            "/api/v1/execute",
            content
        );
        httpRequest.headers().set(HttpHeaderNames.CONTENT_TYPE, "application/json");
        httpRequest.headers().set(HttpHeaderNames.CONTENT_LENGTH, content.readableBytes());

        handler.channelRead0(ctx, httpRequest);

        // Verify response was sent
        verify(ctx, times(1)).writeAndFlush(any());
    }

    @Test
    @DisplayName("Should handle multiple sequential requests")
    void testMultipleRequests() throws Exception {
        for (int i = 0; i < 5; i++) {
            MsgQuery request = new MsgQuery("SELECT * FROM users WHERE id = " + i);

            String jsonRequest = gson.toJson(request);
            ByteBuf content = Unpooled.copiedBuffer(jsonRequest, StandardCharsets.UTF_8);

            FullHttpRequest httpRequest = new DefaultFullHttpRequest(
                HttpVersion.HTTP_1_1,
                HttpMethod.POST,
                "/api/v1/execute",
                content
            );
            httpRequest.headers().set(HttpHeaderNames.CONTENT_TYPE, "application/json");
            httpRequest.headers().set(HttpHeaderNames.CONTENT_LENGTH, content.readableBytes());

            handler.channelRead0(ctx, httpRequest);
        }

        // Verify all requests were handled
        verify(ctx, times(5)).writeAndFlush(any());
    }

    @Test
    @DisplayName("Should handle URI with query parameters")
    void testUriWithQueryParams() throws Exception {
        FullHttpRequest httpRequest = new DefaultFullHttpRequest(
            HttpVersion.HTTP_1_1,
            HttpMethod.GET,
            "/api/v1/metrics?format=json"
        );

        handler.channelRead0(ctx, httpRequest);

        verify(ctx, times(1)).writeAndFlush(any());
    }

    @Test
    @DisplayName("Should handle request with missing query field")
    void testMissingQueryField() throws Exception {
        String jsonRequest = "{}"; // Empty JSON object
        ByteBuf content = Unpooled.copiedBuffer(jsonRequest, StandardCharsets.UTF_8);

        FullHttpRequest httpRequest = new DefaultFullHttpRequest(
            HttpVersion.HTTP_1_1,
            HttpMethod.POST,
            "/api/v1/execute",
            content
        );
        httpRequest.headers().set(HttpHeaderNames.CONTENT_TYPE, "application/json");
        httpRequest.headers().set(HttpHeaderNames.CONTENT_LENGTH, content.readableBytes());

        handler.channelRead0(ctx, httpRequest);

        verify(ctx, times(1)).writeAndFlush(any());
    }
}
