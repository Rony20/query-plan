package com.queryPlan.server;


import com.queryPlan.service.QueryService;
import io.netty.bootstrap.ServerBootstrap;
import io.netty.channel.Channel;
import io.netty.channel.ChannelOption;
import io.netty.channel.EventLoopGroup;
import io.netty.channel.nio.NioEventLoopGroup;
import io.netty.channel.socket.nio.NioServerSocketChannel;
import io.netty.handler.logging.LogLevel;
import io.netty.handler.logging.LoggingHandler;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

public class QueryCacheServer {
    private static final Logger logger = LoggerFactory.getLogger(QueryCacheServer.class);

    private final int port;
    private final int cacheCapacity;
    private QueryService queryService;
    private EventLoopGroup bossGroup;
    private EventLoopGroup workerGroup;
    private Channel serverChannel;


    public QueryCacheServer(int port, int cacheCapacity) {
        this.port = port;
        this.cacheCapacity = cacheCapacity;
    }

    public void start() throws InterruptedException {

        this.queryService = new QueryService(cacheCapacity);

        bossGroup = new NioEventLoopGroup(1);
        workerGroup = new NioEventLoopGroup();

        ServerBootstrap server = new ServerBootstrap();
        server.group(bossGroup, workerGroup)
                .channel(NioServerSocketChannel.class)
                .handler(new LoggingHandler(LogLevel.INFO))
                .childHandler(new ServerInitializer(queryService))
                .option(ChannelOption.SO_BACKLOG, 128)
                .childOption(ChannelOption.SO_KEEPALIVE, true)
                .childOption(ChannelOption.TCP_NODELAY, true);

        try {
            serverChannel = server.bind(port).sync().channel();

            System.out.println("Netty HTTP Server started on port: " + port);

            serverChannel.closeFuture().sync();
        } finally {
            shutdown();
        }
    }

    public void shutdown() {
        logger.info("Shutting down Query Plan Cache Server...");

        if (workerGroup != null) {
            workerGroup.shutdownGracefully();
        }
        if (bossGroup != null) {
            bossGroup.shutdownGracefully();
        }

        logger.info("Server shutdown complete");
    }

    public static void main(String[] args) {
        int port = 8090;
        int cacheCapacity = 1000;

        QueryCacheServer server = new QueryCacheServer(port, cacheCapacity);
        try {
            server.start();
        } catch (InterruptedException e) {
            System.err.println("Server interrupted: " + e.getMessage());
            Thread.currentThread().interrupt();
        }
    }
}