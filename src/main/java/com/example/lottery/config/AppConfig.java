package com.example.lottery.config;

public record AppConfig(String jdbcUrl, String dbUser, String dbPassword, int port) {
    public static AppConfig fromEnv() {
        String jdbcUrl = envOrDefault("DATABASE_URL", "jdbc:postgresql://localhost:5432/lottery");
        String dbUser = envOrDefault("DATABASE_USER", "lottery");
        String dbPassword = envOrDefault("DATABASE_PASSWORD", "lottery");
        int port = Integer.parseInt(envOrDefault("PORT", "8080"));
        return new AppConfig(jdbcUrl, dbUser, dbPassword, port);
    }

    private static String envOrDefault(String key, String fallback) {
        String value = System.getenv(key);
        return value == null || value.isBlank() ? fallback : value;
    }
}
