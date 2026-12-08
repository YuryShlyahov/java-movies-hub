package ru.practicum.moviehub.http;

import com.sun.net.httpserver.HttpServer;
import org.junit.jupiter.api.Test;

import java.io.IOException;
import java.net.InetSocketAddress;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.time.Duration;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

class MoviesServer {
    private final HttpServer server;

    public MoviesServer() {
        try {
            // создайте сервер
            server = HttpServer.create(new InetSocketAddress(8080), 0);
        } catch (IOException e) {
            throw new RuntimeException("Не удалось создать HTTP-сервер", e);
        }
    }

    public void start() {
        // запустите сервер
        server.start();
        System.out.println("Сервер запущен");
    }

    public void stop() {
        // остановите сервер
        server.stop(0);
        System.out.println("Сервер остановлен");
    }
}


public class MoviesApiTest {
    @Test
    void getMovies_whenEmpty_returnsEmptyArray() throws Exception {
        // Создайте и запустите MoviesServer
        MoviesServer server = new MoviesServer();

        try {
            server.start();


            HttpClient client = HttpClient.newBuilder()
                    .connectTimeout(Duration.ofSeconds(2))
                    .build();

            HttpRequest req = HttpRequest.newBuilder()
                    .uri(URI.create("http://localhost:8080/movies"))
                    .GET()
                    .build();

            HttpResponse<String> resp =
                    client.send(req, HttpResponse.BodyHandlers.ofString(StandardCharsets.UTF_8));

            assertEquals(200, resp.statusCode(), "GET /movies должен вернуть 200");

            String contentTypeHeaderValue =
                    resp.headers().firstValue("Content-Type").orElse("");
            assertEquals("application/json; charset=UTF-8", contentTypeHeaderValue,
                    "Content-Type должен содержать формат данных и кодировку");

            String body = resp.body().trim();
            assertTrue(body.startsWith("[") && body.endsWith("]"),
                    "Ожидается JSON-массив");

        } finally {
            server.stop();
        }
    }

}