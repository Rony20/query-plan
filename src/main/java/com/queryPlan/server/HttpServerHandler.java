package com.queryPlan.server;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import com.google.gson.JsonSyntaxException;
import com.queryPlan.cache.CacheMetrics;
import com.queryPlan.dto.*;
import com.queryPlan.dto.base.Sig;
import com.queryPlan.service.QueryService;
import io.netty.buffer.Unpooled;
import io.netty.channel.ChannelFutureListener;
import io.netty.channel.ChannelHandlerContext;
import io.netty.channel.SimpleChannelInboundHandler;
import io.netty.handler.codec.http.*;
import io.netty.util.CharsetUtil;

import static io.netty.handler.codec.http.HttpResponseStatus.*;

public class HttpServerHandler extends SimpleChannelInboundHandler<FullHttpRequest> {

    private final Gson gson = new GsonBuilder().setPrettyPrinting().create();

    private final QueryService queryService;

    public HttpServerHandler(QueryService queryService) {
        this.queryService = queryService;
    }

    @Override
    protected void channelRead0(ChannelHandlerContext ctx, FullHttpRequest request) throws Exception {
        if (!request.decoderResult().isSuccess()) {
            sendErrorResponse(ctx, HttpResponseStatus.BAD_REQUEST, "Bad Request");
            return;
        }

        String uri = request.uri();
        if (uri.startsWith("/api/query/execute")) {
            handleExecutionRequest(ctx, request);
        } else if (uri.startsWith("/api/metrics")) {
            handleMatricsRequest(ctx, request);
        } else if (uri.startsWith("/api/cache/clear")) {
            handleCacheClearRequest(ctx, request);
        } else if (uri.startsWith("/api/cache/invalidate")) {
            handleCacheInvalidateRequest(ctx, request);
        } else {
            sendErrorResponse(ctx, NOT_FOUND, "Endpoint not found. Use /api/query/execute");
        }
    }

    private void handleCacheInvalidateRequest(ChannelHandlerContext ctx, FullHttpRequest request) {
        HttpMethod method = request.method();
        if (!HttpMethod.POST.equals(method)) {
            sendErrorResponse(ctx, HttpResponseStatus.METHOD_NOT_ALLOWED, "Method %s not allowed".formatted(method));
            return;
        }

        queryService.invalidateAll();
        sendJsonResponse(ctx, OK, new SigCacheClear(true));
    }

    private void handleCacheClearRequest(ChannelHandlerContext ctx, FullHttpRequest request) {
        HttpMethod method = request.method();
        if (!HttpMethod.POST.equals(method)) {
            sendErrorResponse(ctx, HttpResponseStatus.METHOD_NOT_ALLOWED, "Method %s not allowed".formatted(method));
            return;
        }

        queryService.clearCache();
        sendJsonResponse(ctx, OK, new SigCacheClear(true));
    }

    private void handleExecutionRequest(ChannelHandlerContext ctx, FullHttpRequest request) {
        try {
            HttpMethod method = request.method();
            if (!HttpMethod.POST.equals(method)) {
                sendErrorResponse(ctx, HttpResponseStatus.METHOD_NOT_ALLOWED, "Method %s not allowed".formatted(method));
                return;
            }

            String requestContent = request.content().toString(CharsetUtil.UTF_8);
            MsgQuery msgQuery = gson.fromJson(requestContent, MsgQuery.class);

            if (msgQuery == null) {
                sendErrorResponse(ctx, BAD_REQUEST, "Invalid JSON body");
                return;
            }

            String sql = msgQuery.getQuery();
            SigQueryResult result = queryService.execute(sql);
            sendJsonResponse(ctx, HttpResponseStatus.OK, result);
        } catch (JsonSyntaxException e) {
            sendErrorResponse(ctx, BAD_REQUEST, "Invalid JSON format: " + e.getMessage());
        } catch (Exception e) {
            sendErrorResponse(ctx, INTERNAL_SERVER_ERROR, "Internal server error: " + e.getMessage());
        }
    }

    private void handleMatricsRequest(ChannelHandlerContext ctx, FullHttpRequest request) {
        try {
            HttpMethod method = request.method();
            if (!HttpMethod.GET.equals(method)) {
                sendErrorResponse(ctx, HttpResponseStatus.METHOD_NOT_ALLOWED, "Method %s not allowed".formatted(method));
                return;
            }

            CacheMetrics metrics = queryService.getMetrics();
            SigCacheMetrics result = new SigCacheMetrics(metrics.getCacheHits(),
                    metrics.getCacheMisses(),
                    metrics.getTotalQueries(),
                    metrics.getCurrentCacheSize(),
                    metrics.getCacheEvictions(),
                    metrics.getCacheHitPercentage(),
                    metrics.getCacheMissPercentage(),
                    Math.round((metrics.getAverageNormalizationTimeMs() * 100.0) / 100.0),
                    Math.round((metrics.getAveragePlanGenerationTimeMs() * 100.0) / 100.0));
            sendJsonResponse(ctx, HttpResponseStatus.OK, result);
        } catch (JsonSyntaxException e) {
            sendErrorResponse(ctx, BAD_REQUEST, "Invalid JSON format: " + e.getMessage());
        } catch (Exception e) {
            sendErrorResponse(ctx, INTERNAL_SERVER_ERROR, "Internal server error: " + e.getMessage());
        }
    }

    private void sendJsonResponse(ChannelHandlerContext ctx, HttpResponseStatus status, Sig sig) {
        String jsonResponse = gson.toJson(sig);
        DefaultFullHttpResponse response = new DefaultFullHttpResponse(HttpVersion.HTTP_1_1, status, Unpooled.copiedBuffer(jsonResponse, CharsetUtil.UTF_8));

        response.headers().set(HttpHeaderNames.CONTENT_TYPE, "application/json; charset=UTF-8");
        response.headers().set(HttpHeaderNames.CONTENT_LENGTH, response.content().readableBytes());
        response.headers().set(HttpHeaderNames.CONNECTION, HttpHeaderValues.KEEP_ALIVE);

        ctx.writeAndFlush(response);
    }


    private void sendErrorResponse(ChannelHandlerContext ctx, HttpResponseStatus status, String message) {
        SigErrorResponse errorResponse = new SigErrorResponse(message, status.code());
        final String jsonResponse = gson.toJson(errorResponse);
        DefaultFullHttpResponse response = new DefaultFullHttpResponse(HttpVersion.HTTP_1_1,
                status, Unpooled.copiedBuffer(jsonResponse, CharsetUtil.UTF_8));

        response.headers().set(HttpHeaderNames.CONTENT_TYPE, "application/json; charset=UTF-8");
        response.headers().set(HttpHeaderNames.CONTENT_LENGTH, response.content().readableBytes());
        response.headers().set(HttpHeaderNames.CONNECTION, HttpHeaderValues.CLOSE);

        ctx.writeAndFlush(response).addListener(ChannelFutureListener.CLOSE);
    }
}