package com.example.lottery.web;

import com.google.gson.JsonSyntaxException;
import com.sun.net.httpserver.HttpExchange;

import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.util.Arrays;
import java.util.List;
import java.util.UUID;
import java.util.stream.Collectors;

public final class RequestParser {
    private RequestParser() {
    }

    public static List<String> pathParts(String path) {
        return Arrays.stream(path.split("/"))
                .filter(part -> !part.isBlank())
                .collect(Collectors.toList());
    }

    public static UUID parseUuid(String value, String fieldName) {
        try {
            return UUID.fromString(value);
        } catch (IllegalArgumentException e) {
            throw new ApiException(400, "validation_error", fieldName + " must be a valid UUID");
        }
    }

    public static <T> T readBody(HttpExchange exchange, Class<T> type) throws IOException {
        String body = readText(exchange.getRequestBody());
        if (body.isBlank()) {
            throw new ApiException(400, "validation_error", "Request body is required");
        }
        try {
            T value = Json.fromJson(body, type);
            if (value == null) {
                throw new ApiException(400, "validation_error", "Request body is invalid JSON");
            }
            return value;
        } catch (JsonSyntaxException e) {
            throw new ApiException(400, "validation_error", "Request body is invalid JSON");
        }
    }

    private static String readText(InputStream inputStream) throws IOException {
        return new String(inputStream.readAllBytes(), StandardCharsets.UTF_8);
    }
}
