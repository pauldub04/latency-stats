package stats;

import com.fasterxml.jackson.databind.json.JsonMapper;
import com.sun.net.httpserver.HttpServer;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

import java.io.IOException;
import java.net.InetSocketAddress;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;

import static org.junit.jupiter.api.Assertions.assertEquals;

class HttpTest {
    private static final HttpClient CLIENT = HttpClient.newHttpClient();
    private static HttpServer server;
    private static URI url;

    @BeforeAll
    static void start() throws IOException {
        server = HttpServer.create(new InetSocketAddress("127.0.0.1", 0), 0);
        server.createContext("/", Main::handle);
        server.start();
        url = URI.create("http://127.0.0.1:" + server.getAddress().getPort() + "/stats");
    }

    @AfterAll
    static void stop() {
        server.stop(0);
    }

    private HttpResponse<String> post(String body) throws IOException, InterruptedException {
        var request = HttpRequest.newBuilder(url)
                .header("Content-Type", "application/json")
                .POST(HttpRequest.BodyPublishers.ofString(body)).build();
        return CLIENT.send(request, HttpResponse.BodyHandlers.ofString());
    }

    @Test
    void returnsStatisticsAsJson() throws Exception {
        var response = post("{\"latencies\":[10,20,30,40,100]}");
        assertEquals(200, response.statusCode());
        assertEquals(new Stats(5, 10, 100, 40, 30, 100, 100),
                new JsonMapper().readValue(response.body(), Stats.class));
    }

    @ParameterizedTest
    @ValueSource(strings = {"{", "{}", "{\"latencies\":[]}", "{\"latencies\":[-1]}",
            "{\"latencies\":[1.5]}", "{\"latencies\":[null]}", "{\"latencies\":[\"5\"]}"})
    void rejectsInvalidInput(String body) throws Exception {
        assertEquals(400, post(body).statusCode());
    }

    @Test
    void limitsRequestSize() throws Exception {
        assertEquals(413, post(" ".repeat(65537)).statusCode());
    }
}
