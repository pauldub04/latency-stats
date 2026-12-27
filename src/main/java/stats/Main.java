package stats;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.DeserializationFeature;
import com.fasterxml.jackson.databind.MapperFeature;
import com.fasterxml.jackson.databind.json.JsonMapper;
import com.sun.net.httpserver.HttpExchange;
import com.sun.net.httpserver.HttpServer;

import java.io.IOException;
import java.net.InetSocketAddress;
import java.util.Map;
import java.util.concurrent.Executors;

public class Main {
    private static final int MAX_BYTES = 64 * 1024;
    private static final JsonMapper JSON = JsonMapper.builder()
            .disable(MapperFeature.ALLOW_COERCION_OF_SCALARS)
            .disable(DeserializationFeature.ACCEPT_FLOAT_AS_INT)
            .enable(DeserializationFeature.FAIL_ON_NULL_FOR_PRIMITIVES)
            .enable(DeserializationFeature.FAIL_ON_TRAILING_TOKENS)
            .build();

    private record Request(int[] latencies) {}

    public static void main(String[] args) throws IOException {
        var server = HttpServer.create(new InetSocketAddress(8080), 0);
        server.createContext("/", Main::handle);
        server.setExecutor(Executors.newFixedThreadPool(4));
        server.start();
    }

    static void handle(HttpExchange exchange) throws IOException {
        try (exchange) {
            String path = exchange.getRequestURI().getPath();
            String method = switch (path) {
                case "/health" -> "GET";
                case "/stats" -> "POST";
                default -> null;
            };
            if (method == null) {
                send(exchange, 404, Map.of("error", "Not found"));
            } else if (!method.equals(exchange.getRequestMethod())) {
                exchange.getResponseHeaders().set("Allow", method);
                send(exchange, 405, Map.of("error", "Method not allowed"));
            } else if (path.equals("/health")) {
                send(exchange, 200, Map.of("status", "ok"));
            } else {
                stats(exchange);
            }
        }
    }

    private static void stats(HttpExchange exchange) throws IOException {
        byte[] body = exchange.getRequestBody().readNBytes(MAX_BYTES + 1);
        if (body.length > MAX_BYTES) {
            send(exchange, 413, Map.of("error", "Request exceeds 64 KiB"));
            return;
        }

        Stats result;
        try {
            Request request = JSON.readValue(body, Request.class);
            if (request == null || request.latencies() == null) {
                throw new IllegalArgumentException("Missing latencies");
            }
            result = Stats.calculate(request.latencies());
        } catch (JsonProcessingException | IllegalArgumentException e) {
            send(exchange, 400, Map.of("error", "Expected a non-empty array of non-negative integers in latencies"));
            return;
        }
        send(exchange, 200, result);
    }

    private static void send(HttpExchange exchange, int status, Object response) throws IOException {
        byte[] bytes = JSON.writeValueAsBytes(response);
        exchange.getResponseHeaders().set("Content-Type", "application/json");
        exchange.sendResponseHeaders(status, bytes.length);
        exchange.getResponseBody().write(bytes);
    }
}
