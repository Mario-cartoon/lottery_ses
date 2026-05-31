package com.example.lottery.http;

import com.example.lottery.service.LotteryService;
import com.example.lottery.web.ApiException;
import com.example.lottery.web.Json;
import com.example.lottery.web.RequestParser;
import com.sun.net.httpserver.HttpExchange;
import com.sun.net.httpserver.HttpHandler;

import java.io.IOException;
import java.util.List;
import java.util.Map;
import java.util.UUID;

public final class LotteryHttpHandler implements HttpHandler {
    private final LotteryService service;

    public LotteryHttpHandler(LotteryService service) {
        this.service = service;
    }

    @Override
    public void handle(HttpExchange exchange) throws IOException {
        try {
            route(exchange);
        } catch (ApiException e) {
            Json.write(exchange, e.statusCode(), Map.of(
                    "error", e.error(),
                    "message", e.getMessage()
            ));
        } catch (Exception e) {
            Json.write(exchange, 500, Map.of(
                    "error", "internal_error",
                    "message", "Unexpected server error"
            ));
        } finally {
            exchange.close();
        }
    }

    private void route(HttpExchange exchange) throws IOException {
        String method = exchange.getRequestMethod().toUpperCase();
        String path = exchange.getRequestURI().getPath();
        List<String> parts = RequestParser.pathParts(path);

        if ("GET".equals(method) && parts.size() == 1 && "draws".equals(parts.get(0))) {
            Json.write(exchange, 200, Map.of("items", service.getActiveDraws()));
            return;
        }

        if ("POST".equals(method) && parts.size() == 1 && "draws".equals(parts.get(0))) {
            Json.write(exchange, 201, service.createDraw());
            return;
        }

        if (parts.size() == 3 && "draws".equals(parts.get(0)) && "tickets".equals(parts.get(2)) && "POST".equals(method)) {
            UUID drawId = RequestParser.parseUuid(parts.get(1), "drawId");
            var body = RequestParser.readBody(exchange, CreateTicketRequest.class);
            Json.write(exchange, 201, service.createTicket(drawId, body.userId(), body.numbers()));
            return;
        }

        if (parts.size() == 3 && "draws".equals(parts.get(0)) && "complete".equals(parts.get(2)) && "POST".equals(method)) {
            UUID drawId = RequestParser.parseUuid(parts.get(1), "drawId");
            Json.write(exchange, 200, service.completeDraw(drawId));
            return;
        }

        if (parts.size() == 2 && "tickets".equals(parts.get(0)) && "GET".equals(method)) {
            UUID ticketId = RequestParser.parseUuid(parts.get(1), "ticketId");
            Json.write(exchange, 200, service.getTicket(ticketId));
            return;
        }

        if ("OPTIONS".equals(method)) {
            exchange.getResponseHeaders().set("Allow", "GET,POST,OPTIONS");
            exchange.sendResponseHeaders(204, -1);
            return;
        }

        throw new ApiException(404, "not_found", "Endpoint not found");
    }

    public record CreateTicketRequest(String userId, List<Integer> numbers) {
    }
}
