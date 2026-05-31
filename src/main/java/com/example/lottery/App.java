package com.example.lottery;

import com.example.lottery.config.AppConfig;
import com.example.lottery.db.Database;
import com.example.lottery.http.LotteryHttpHandler;
import com.example.lottery.repository.DrawRepository;
import com.example.lottery.repository.TicketRepository;
import com.example.lottery.service.LotteryService;
import com.sun.net.httpserver.HttpServer;

import java.io.IOException;
import java.net.InetSocketAddress;
import java.sql.SQLException;
import java.time.Duration;
import java.time.Instant;

public final class App {
    public static void main(String[] args) throws Exception {
        AppConfig config = AppConfig.fromEnv();
        Database database = new Database(config.jdbcUrl(), config.dbUser(), config.dbPassword());
        waitForDatabase(database);
        database.initSchema();

        DrawRepository drawRepository = new DrawRepository();
        TicketRepository ticketRepository = new TicketRepository();
        LotteryService service = new LotteryService(database, drawRepository, ticketRepository);
        LotteryHttpHandler handler = new LotteryHttpHandler(service);

        HttpServer server = HttpServer.create(new InetSocketAddress(config.port()), 0);
        server.createContext("/", handler);
        server.setExecutor(java.util.concurrent.Executors.newFixedThreadPool(Math.max(4, Runtime.getRuntime().availableProcessors())));
        server.start();

        System.out.printf("Lottery service started on port %d at %s%n", config.port(), Instant.now());
    }

    private static void waitForDatabase(Database database) throws InterruptedException {
        Instant deadline = Instant.now().plus(Duration.ofSeconds(60));
        while (true) {
            try {
                database.testConnection();
                return;
            } catch (SQLException e) {
                if (Instant.now().isAfter(deadline)) {
                    throw new IllegalStateException("Database is unavailable", e);
                }
                Thread.sleep(1000);
            }
        }
    }
}
