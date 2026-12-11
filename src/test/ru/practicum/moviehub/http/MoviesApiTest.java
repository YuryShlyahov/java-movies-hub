package ru.practicum.moviehub.http;

import com.google.gson.Gson;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import ru.practicum.moviehub.api.ErrorResponse;
import ru.practicum.moviehub.model.Movie;
import ru.practicum.moviehub.store.MoviesStore;

import java.io.IOException;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.time.LocalDateTime;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

public class MoviesApiTest {
    private static final String BASE = "http://localhost:8080";
    private static MoviesServer server;
    private static HttpClient client;
    private static MoviesStore moviesStore;
    private static Gson gson;

    @BeforeAll
    static void beforeAll() {
        gson = new Gson();
        moviesStore = new MoviesStore();
        server = new MoviesServer(moviesStore, 8080);
        server.start();

        client = HttpClient.newBuilder()
                .connectTimeout(Duration.ofSeconds(2))
                .build();
    }

    @BeforeEach
    void beforeEach() {
        moviesStore.clear();
    }

    @AfterAll
    static void afterAll() {
        server.stop();
    }

    @Test
    void getMovies_whenEmpty_returnsEmptyArray() throws Exception {
        HttpRequest req = HttpRequest.newBuilder()
                .uri(URI.create(BASE + "/movies"))
                .GET()
                .timeout(Duration.ofSeconds(2))
                .build();

        HttpResponse<String> resp =
                client.send(req, HttpResponse.BodyHandlers.ofString(StandardCharsets.UTF_8));

        assertEquals(200, resp.statusCode(), "GET /movies должен вернуть 200");

        String contentTypeHeaderValue =
                resp.headers().firstValue("Content-Type").orElse("");

        assertEquals("application/json; charset=UTF-8", contentTypeHeaderValue,
                "Content-Type должен содержать формат данных и кодировку");

        String body = resp.body().trim();

        List<Movie> movies = gson.fromJson(body, new ListOfMoviesTypeToken().getType());
        assertNotNull(movies);
        assertTrue(movies.isEmpty(), "Список должен быть пуст");

    }

    @Test
    void postMovies_whenValid_returnsCreated() throws Exception {

        String json = "{\"title\":\"Интерстеллар\",\"year\":2014}";

        Movie movie = new Movie(1, "Интерстеллар", 2014);
        HttpRequest req = HttpRequest.newBuilder()
                .uri(URI.create(BASE + "/movies"))
                .POST(HttpRequest.BodyPublishers.ofString(json))
                .header("Content-Type", "application/json; charset=UTF-8")
                .timeout(Duration.ofSeconds(2))
                .build();

        HttpResponse<String> resp =
                client.send(req, HttpResponse.BodyHandlers.ofString(StandardCharsets.UTF_8));

        assertEquals(201, resp.statusCode(), "POST /movies должен вернуть 201");

        String contentTypeHeaderValue =
                resp.headers().firstValue("Content-Type").orElse("");

        assertEquals("application/json; charset=UTF-8", contentTypeHeaderValue,
                "Content-Type должен содержать формат данных и кодировку");

        String body = resp.body().trim();
        Movie createdMovie = gson.fromJson(body, Movie.class);
        assertEquals(movie.getTitle(), createdMovie.getTitle());
        assertEquals(movie.getYear(), createdMovie.getYear());
        assertTrue(createdMovie.getId() > 0);
    }

    @Test
    public void getMovies_whenMoviesExist_returnsMovies() throws IOException, InterruptedException {

        Movie first = moviesStore.add("Мой друг Иван Лапшин", 1985);
        Movie second = moviesStore.add("Зеркало для героя", 1988);

        HttpRequest req = HttpRequest.newBuilder()
                .uri(URI.create(BASE + "/movies"))
                .GET()
                .timeout(Duration.ofSeconds(2))
                .build();

        HttpResponse<String> resp =
                client.send(req, HttpResponse.BodyHandlers.ofString(StandardCharsets.UTF_8));

        assertEquals(200, resp.statusCode(), "GET /movies должен вернуть 200");

        String contentTypeHeaderValue =
                resp.headers().firstValue("Content-Type").orElse("");

        assertEquals("application/json; charset=UTF-8", contentTypeHeaderValue,
                "Content-Type должен содержать формат данных и кодировку");

        String body = resp.body().trim();

        List<Movie> movies = gson.fromJson(body, new ListOfMoviesTypeToken().getType());
        assertNotNull(movies);
        assertEquals(2, movies.size(), "В списке должно быть два фильма");
        assertTrue(movies.stream().anyMatch(movie -> movie.getId() == first.getId() && movie.getTitle().equals(first.getTitle()) && movie.getYear() == first.getYear()));
        assertTrue(movies.stream().anyMatch(movie -> movie.getId() == second.getId() && movie.getTitle().equals(second.getTitle()) && movie.getYear() == second.getYear()));
    }

    @Test
    public void postMovies_whenTitleIsEmpty_returnsUnprocessableEntity() throws IOException, InterruptedException {
        String json = """
                {
                    "title": "",
                    "year": 2014
                }
                """;


        HttpRequest req = HttpRequest.newBuilder()
                .uri(URI.create(BASE + "/movies"))
                .POST(HttpRequest.BodyPublishers.ofString(json))
                .header("Content-Type", "application/json; charset=UTF-8")
                .timeout(Duration.ofSeconds(2))
                .build();

        HttpResponse<String> resp =
                client.send(req, HttpResponse.BodyHandlers.ofString(StandardCharsets.UTF_8));

        assertEquals(422, resp.statusCode(), "POST /movies должен вернуть 422");

        String contentTypeHeaderValue =
                resp.headers().firstValue("Content-Type").orElse("");

        assertEquals("application/json; charset=UTF-8", contentTypeHeaderValue,
                "Content-Type должен содержать формат данных и кодировку");

        String body = resp.body().trim();
        ErrorResponse response = gson.fromJson(body, ErrorResponse.class);
        assertEquals("Ошибка валидации", response.getError());
        assertNotNull(response.getDetails());
        assertEquals(1, response.getDetails().size());
        assertTrue(response.getDetails().contains("название не должно быть пустым"));
        assertTrue(moviesStore.getAll().isEmpty());
    }

    @Test
    public void postMovies_whenTitleIsTooLong_returnsUnprocessableEntity() throws IOException, InterruptedException {
        String longTitle = "O".repeat(101);
        String json = """
                {
                    "title": "%s",
                    "year": 2014
                }
                """.formatted(longTitle);

        HttpRequest req = HttpRequest.newBuilder()
                .uri(URI.create(BASE + "/movies"))
                .POST(HttpRequest.BodyPublishers.ofString(json))
                .header("Content-Type", "application/json; charset=UTF-8")
                .timeout(Duration.ofSeconds(2))
                .build();

        HttpResponse<String> resp =
                client.send(req, HttpResponse.BodyHandlers.ofString(StandardCharsets.UTF_8));

        assertEquals(422, resp.statusCode(), "POST /movies должен вернуть 422");

        String contentTypeHeaderValue =
                resp.headers().firstValue("Content-Type").orElse("");

        assertEquals("application/json; charset=UTF-8", contentTypeHeaderValue,
                "Content-Type должен содержать формат данных и кодировку");

        String body = resp.body().trim();
        ErrorResponse response = gson.fromJson(body, ErrorResponse.class);
        assertEquals("Ошибка валидации", response.getError());
        assertNotNull(response.getDetails());
        assertEquals(1, response.getDetails().size());
        assertTrue(response.getDetails().contains("название не должно превышать 100 символов"));
        assertTrue(moviesStore.getAll().isEmpty());
    }

    @Test
    public void postMovies_whenTitleHasMaxLength_returnsCreated() throws IOException, InterruptedException {
        String longTitle = "O".repeat(100);

        String json = """
                {
                    "title": "%s",
                    "year": 2014
                }
                """.formatted(longTitle);
        Movie movie = gson.fromJson(json, Movie.class);
        HttpRequest req = HttpRequest.newBuilder()
                .uri(URI.create(BASE + "/movies"))
                .POST(HttpRequest.BodyPublishers.ofString(json))
                .header("Content-Type", "application/json; charset=UTF-8")
                .timeout(Duration.ofSeconds(2))
                .build();

        HttpResponse<String> resp =
                client.send(req, HttpResponse.BodyHandlers.ofString(StandardCharsets.UTF_8));

        assertEquals(201, resp.statusCode(), "POST /movies должен вернуть 201");

        String contentTypeHeaderValue =
                resp.headers().firstValue("Content-Type").orElse("");

        assertEquals("application/json; charset=UTF-8", contentTypeHeaderValue,
                "Content-Type должен содержать формат данных и кодировку");

        String body = resp.body().trim();
        Movie createdMovie = gson.fromJson(body, Movie.class);
        assertEquals(movie.getTitle(), createdMovie.getTitle());
        assertEquals(movie.getYear(), createdMovie.getYear());
        assertTrue(createdMovie.getId() > 0);
    }

    @Test
    public void postMovies_whenYearIsTooEarly_returnsUnprocessableEntity() throws IOException, InterruptedException {
        int year = 1887;
        String json = """
                {
                    "title": "Интерстеллар",
                    "year": %d
                }
                """.formatted(year);
        HttpRequest req = HttpRequest.newBuilder()
                .uri(URI.create(BASE + "/movies"))
                .POST(HttpRequest.BodyPublishers.ofString(json))
                .header("Content-Type", "application/json; charset=UTF-8")
                .timeout(Duration.ofSeconds(2))
                .build();

        HttpResponse<String> resp =
                client.send(req, HttpResponse.BodyHandlers.ofString(StandardCharsets.UTF_8));

        assertEquals(422, resp.statusCode(), "POST /movies должен вернуть 422");

        String contentTypeHeaderValue =
                resp.headers().firstValue("Content-Type").orElse("");

        assertEquals("application/json; charset=UTF-8", contentTypeHeaderValue,
                "Content-Type должен содержать формат данных и кодировку");

        String body = resp.body().trim();
        ErrorResponse response = gson.fromJson(body, ErrorResponse.class);
        assertEquals("Ошибка валидации", response.getError());
        assertNotNull(response.getDetails());
        assertEquals(1, response.getDetails().size());

        assertTrue(response.getDetails().contains("год должен быть между 1888 и %d".formatted(LocalDateTime.now().getYear() + 1)));
        assertTrue(moviesStore.getAll().isEmpty());
    }

    @Test
    public void postMovies_whenYearIsTooLate_returnsUnprocessableEntity() throws IOException, InterruptedException {
        int year = LocalDateTime.now().getYear() + 2;
        String json = """
                {
                    "title": "Интерстеллар",
                    "year": %d
                }
                """.formatted(year);
        HttpRequest req = HttpRequest.newBuilder()
                .uri(URI.create(BASE + "/movies"))
                .POST(HttpRequest.BodyPublishers.ofString(json))
                .header("Content-Type", "application/json; charset=UTF-8")
                .timeout(Duration.ofSeconds(2))
                .build();

        HttpResponse<String> resp =
                client.send(req, HttpResponse.BodyHandlers.ofString(StandardCharsets.UTF_8));

        assertEquals(422, resp.statusCode(), "POST /movies должен вернуть 422");

        String contentTypeHeaderValue =
                resp.headers().firstValue("Content-Type").orElse("");

        assertEquals("application/json; charset=UTF-8", contentTypeHeaderValue,
                "Content-Type должен содержать формат данных и кодировку");

        String body = resp.body().trim();
        ErrorResponse response = gson.fromJson(body, ErrorResponse.class);
        assertEquals("Ошибка валидации", response.getError());
        assertNotNull(response.getDetails());
        assertEquals(1, response.getDetails().size());
        assertTrue(response.getDetails().contains("год должен быть между 1888 и %d".formatted(LocalDateTime.now().getYear() + 1)));
        assertTrue(moviesStore.getAll().isEmpty());
    }

    @Test
    public void postMovies_whenYearIsMinAllowed_returnsCreated() throws IOException, InterruptedException {
        int year = 1888;
        String json = """
                {
                    "title": "Интерстеллар",
                    "year": %d
                }
                """.formatted(year);
        Movie movie = gson.fromJson(json, Movie.class);
        HttpRequest req = HttpRequest.newBuilder()
                .uri(URI.create(BASE + "/movies"))
                .POST(HttpRequest.BodyPublishers.ofString(json))
                .header("Content-Type", "application/json; charset=UTF-8")
                .timeout(Duration.ofSeconds(2))
                .build();

        HttpResponse<String> resp =
                client.send(req, HttpResponse.BodyHandlers.ofString(StandardCharsets.UTF_8));

        assertEquals(201, resp.statusCode(), "POST /movies должен вернуть 201");

        String contentTypeHeaderValue =
                resp.headers().firstValue("Content-Type").orElse("");

        assertEquals("application/json; charset=UTF-8", contentTypeHeaderValue,
                "Content-Type должен содержать формат данных и кодировку");

        String body = resp.body().trim();
        Movie createdMovie = gson.fromJson(body, Movie.class);
        assertEquals(movie.getTitle(), createdMovie.getTitle());
        assertEquals(movie.getYear(), createdMovie.getYear());
        assertTrue(createdMovie.getId() > 0);
    }

    @Test
    public void postMovies_whenYearIsMaxAllowed_returnsCreated() throws IOException, InterruptedException {
        int year = LocalDateTime.now().getYear() + 1;
        String json = """
                {
                    "title": "Интерстеллар",
                    "year": %d
                }
                """.formatted(year);
        Movie movie = gson.fromJson(json, Movie.class);
        HttpRequest req = HttpRequest.newBuilder()
                .uri(URI.create(BASE + "/movies"))
                .POST(HttpRequest.BodyPublishers.ofString(json))
                .header("Content-Type", "application/json; charset=UTF-8")
                .timeout(Duration.ofSeconds(2))
                .build();

        HttpResponse<String> resp =
                client.send(req, HttpResponse.BodyHandlers.ofString(StandardCharsets.UTF_8));

        assertEquals(201, resp.statusCode(), "POST /movies должен вернуть 201");

        String contentTypeHeaderValue =
                resp.headers().firstValue("Content-Type").orElse("");

        assertEquals("application/json; charset=UTF-8", contentTypeHeaderValue,
                "Content-Type должен содержать формат данных и кодировку");

        String body = resp.body().trim();
        Movie createdMovie = gson.fromJson(body, Movie.class);
        assertEquals(movie.getTitle(), createdMovie.getTitle());
        assertEquals(movie.getYear(), createdMovie.getYear());
        assertTrue(createdMovie.getId() > 0);
    }

    @Test
    public void postMovies_whenMultipleFieldsInvalid_returnsAllErrors() throws IOException, InterruptedException {
        String longTitle = "O".repeat(101);
        int year = 1887;
        String json = """
                {
                    "title": "%s",
                    "year": %d
                }
                """.formatted(longTitle, year);

        HttpRequest req = HttpRequest.newBuilder()
                .uri(URI.create(BASE + "/movies"))
                .POST(HttpRequest.BodyPublishers.ofString(json))
                .header("Content-Type", "application/json; charset=UTF-8")
                .timeout(Duration.ofSeconds(2))
                .build();

        HttpResponse<String> resp =
                client.send(req, HttpResponse.BodyHandlers.ofString(StandardCharsets.UTF_8));

        assertEquals(422, resp.statusCode(), "POST /movies должен вернуть 422");

        String contentTypeHeaderValue =
                resp.headers().firstValue("Content-Type").orElse("");

        assertEquals("application/json; charset=UTF-8", contentTypeHeaderValue,
                "Content-Type должен содержать формат данных и кодировку");

        String body = resp.body().trim();
        ErrorResponse response = gson.fromJson(body, ErrorResponse.class);
        assertEquals("Ошибка валидации", response.getError());
        assertNotNull(response.getDetails());
        assertEquals(2, response.getDetails().size());
        assertTrue(response.getDetails().contains("год должен быть между 1888 и %d".formatted(LocalDateTime.now().getYear() + 1)));
        assertTrue(response.getDetails().contains("название не должно превышать 100 символов"));
        assertTrue(moviesStore.getAll().isEmpty());
    }

    @Test
    public void postMovies_whenTitleIsMissing_returnsUnprocessableEntity() throws IOException, InterruptedException {
        String json = """
                {
                    "year": 1990
                }
                """;
        HttpRequest req = HttpRequest.newBuilder()
                .uri(URI.create(BASE + "/movies"))
                .POST(HttpRequest.BodyPublishers.ofString(json))
                .header("Content-Type", "application/json; charset=UTF-8")
                .timeout(Duration.ofSeconds(2))
                .build();

        HttpResponse<String> resp =
                client.send(req, HttpResponse.BodyHandlers.ofString(StandardCharsets.UTF_8));

        assertEquals(422, resp.statusCode(), "POST /movies должен вернуть 422");

        String contentTypeHeaderValue =
                resp.headers().firstValue("Content-Type").orElse("");

        assertEquals("application/json; charset=UTF-8", contentTypeHeaderValue,
                "Content-Type должен содержать формат данных и кодировку");

        String body = resp.body().trim();
        ErrorResponse response = gson.fromJson(body, ErrorResponse.class);
        assertEquals("Ошибка валидации", response.getError());
        assertNotNull(response.getDetails());
        assertEquals(1, response.getDetails().size());
        assertTrue(response.getDetails().contains("название не должно быть пустым"));
        assertTrue(moviesStore.getAll().isEmpty());
    }

    @Test
    public void postMovies_whenContentTypeIsInvalid_returnsUnsupportedMediaType()
            throws IOException, InterruptedException {
        String json = """
                {
                    "title": "Интерстеллар",
                    "year": 2014
                }
                """;

        HttpRequest req = HttpRequest.newBuilder()
                .uri(URI.create(BASE + "/movies"))
                .POST(HttpRequest.BodyPublishers.ofString(json))
                .header("Content-Type", "text/plain")
                .timeout(Duration.ofSeconds(2))
                .build();

        HttpResponse<String> resp =
                client.send(req, HttpResponse.BodyHandlers.ofString(StandardCharsets.UTF_8));

        assertEquals(415, resp.statusCode(), "POST /movies должен вернуть 415");

        String contentTypeHeaderValue =
                resp.headers().firstValue("Content-Type").orElse("");

        assertEquals("application/json; charset=UTF-8", contentTypeHeaderValue,
                "Content-Type должен содержать формат данных и кодировку");

        String body = resp.body().trim();
        ErrorResponse response = gson.fromJson(body, ErrorResponse.class);

        assertNotNull(response);
        assertEquals("Неподдерживаемый тип содержимого", response.getError());
        assertNull(response.getDetails());
        assertTrue(moviesStore.getAll().isEmpty());
    }


    @Test
    public void postMovies_whenJsonIsInvalid_returnsBadRequest() throws IOException, InterruptedException {
        String json = "{\"title\":\"Интерстеллар\",\"year\":";

        HttpRequest req = HttpRequest.newBuilder()
                .uri(URI.create(BASE + "/movies"))
                .POST(HttpRequest.BodyPublishers.ofString(json))
                .header("Content-Type", "application/json; charset=UTF-8")
                .timeout(Duration.ofSeconds(2))
                .build();

        HttpResponse<String> resp =
                client.send(req, HttpResponse.BodyHandlers.ofString(StandardCharsets.UTF_8));

        assertEquals(400, resp.statusCode(), "POST /movies должен вернуть 400");

        String contentTypeHeaderValue =
                resp.headers().firstValue("Content-Type").orElse("");

        assertEquals("application/json; charset=UTF-8", contentTypeHeaderValue,
                "Content-Type должен содержать формат данных и кодировку");

        String body = resp.body().trim();
        ErrorResponse response = gson.fromJson(body, ErrorResponse.class);

        assertNotNull(response);
        assertEquals("Некорректный JSON", response.getError());
        assertNull(response.getDetails());
        assertTrue(moviesStore.getAll().isEmpty());

    }

    @Test
    public void postMovies_whenBodyIsEmpty_returnsBadRequest() throws IOException, InterruptedException {
        String json = "";

        HttpRequest req = HttpRequest.newBuilder()
                .uri(URI.create(BASE + "/movies"))
                .POST(HttpRequest.BodyPublishers.ofString(json))
                .header("Content-Type", "application/json; charset=UTF-8")
                .timeout(Duration.ofSeconds(2))
                .build();

        HttpResponse<String> resp =
                client.send(req, HttpResponse.BodyHandlers.ofString(StandardCharsets.UTF_8));

        assertEquals(400, resp.statusCode(), "POST /movies должен вернуть 400");

        String contentTypeHeaderValue =
                resp.headers().firstValue("Content-Type").orElse("");

        assertEquals("application/json; charset=UTF-8", contentTypeHeaderValue,
                "Content-Type должен содержать формат данных и кодировку");

        String body = resp.body().trim();
        ErrorResponse response = gson.fromJson(body, ErrorResponse.class);

        assertNotNull(response);
        assertEquals("Некорректный JSON", response.getError());
        assertNull(response.getDetails());
        assertTrue(moviesStore.getAll().isEmpty());

    }

    @Test
    public void postMovies_whenJsonIsNull_returnsBadRequest() throws IOException, InterruptedException {
        String json = "null";

        HttpRequest req = HttpRequest.newBuilder()
                .uri(URI.create(BASE + "/movies"))
                .POST(HttpRequest.BodyPublishers.ofString(json))
                .header("Content-Type", "application/json; charset=UTF-8")
                .timeout(Duration.ofSeconds(2))
                .build();

        HttpResponse<String> resp =
                client.send(req, HttpResponse.BodyHandlers.ofString(StandardCharsets.UTF_8));

        assertEquals(400, resp.statusCode(), "POST /movies должен вернуть 400");

        String contentTypeHeaderValue =
                resp.headers().firstValue("Content-Type").orElse("");

        assertEquals("application/json; charset=UTF-8", contentTypeHeaderValue,
                "Content-Type должен содержать формат данных и кодировку");

        String body = resp.body().trim();
        ErrorResponse response = gson.fromJson(body, ErrorResponse.class);

        assertNotNull(response);
        assertEquals("Некорректный JSON", response.getError());
        assertNull(response.getDetails());
        assertTrue(moviesStore.getAll().isEmpty());

    }


    @Test
    public void getMovieById_whenMovieExists_returnsMovie() throws IOException, InterruptedException {
        Movie movie = moviesStore.add("Мой друг Иван Лапшин", 1985);
        HttpRequest req = HttpRequest.newBuilder()
                .uri(URI.create(BASE + "/movies/" + movie.getId()))
                .GET()
                .timeout(Duration.ofSeconds(2))
                .build();

        HttpResponse<String> resp =
                client.send(req, HttpResponse.BodyHandlers.ofString(StandardCharsets.UTF_8));

        assertEquals(200, resp.statusCode(), "GET /movies должен вернуть 200");

        String contentTypeHeaderValue =
                resp.headers().firstValue("Content-Type").orElse("");

        assertEquals("application/json; charset=UTF-8", contentTypeHeaderValue,
                "Content-Type должен содержать формат данных и кодировку");

        String body = resp.body().trim();

        Movie createdMovie = gson.fromJson(body, Movie.class);
        assertNotNull(createdMovie);
        assertEquals(movie.getId(), createdMovie.getId());
        assertEquals(movie.getTitle(), createdMovie.getTitle());
        assertEquals(movie.getYear(), createdMovie.getYear());
    }

    @Test
    public void getMovieById_whenMovieNotFound_returnsNotFound() throws IOException, InterruptedException {
        HttpRequest req = HttpRequest.newBuilder()
                .uri(URI.create(BASE + "/movies/999"))
                .GET()
                .timeout(Duration.ofSeconds(2))
                .build();

        HttpResponse<String> resp =
                client.send(req, HttpResponse.BodyHandlers.ofString(StandardCharsets.UTF_8));

        assertEquals(404, resp.statusCode(), "GET /movies должен вернуть 404");

        String contentTypeHeaderValue =
                resp.headers().firstValue("Content-Type").orElse("");

        assertEquals("application/json; charset=UTF-8", contentTypeHeaderValue,
                "Content-Type должен содержать формат данных и кодировку");

        String body = resp.body().trim();
        ErrorResponse response = gson.fromJson(body, ErrorResponse.class);

        assertNotNull(response);
        assertEquals("Фильм не найден", response.getError());
        assertNull(response.getDetails());
        assertTrue(moviesStore.getAll().isEmpty());
    }

    @Test
    public void getMovieById_whenIdIsInvalid_returnsBadRequest() throws IOException, InterruptedException {
        HttpRequest req = HttpRequest.newBuilder()
                .uri(URI.create(BASE + "/movies/aaa"))
                .GET()
                .timeout(Duration.ofSeconds(2))
                .build();

        HttpResponse<String> resp =
                client.send(req, HttpResponse.BodyHandlers.ofString(StandardCharsets.UTF_8));

        assertEquals(400, resp.statusCode(), "GET /movies должен вернуть 400");

        String contentTypeHeaderValue =
                resp.headers().firstValue("Content-Type").orElse("");

        assertEquals("application/json; charset=UTF-8", contentTypeHeaderValue,
                "Content-Type должен содержать формат данных и кодировку");

        String body = resp.body().trim();
        ErrorResponse response = gson.fromJson(body, ErrorResponse.class);

        assertNotNull(response);
        assertEquals("Некорректный ID", response.getError());
        assertNull(response.getDetails());
        assertTrue(moviesStore.getAll().isEmpty());
    }

    @Test
    public void deleteMovieById_whenMovieExists_returnsNoContent() throws IOException, InterruptedException {
        Movie first = moviesStore.add("Мой друг Иван Лапшин", 1985);
        Movie second = moviesStore.add("Зеркало для героя", 1988);
        HttpRequest req = HttpRequest.newBuilder()
                .uri(URI.create(BASE + "/movies/" + first.getId()))
                .DELETE()
                .timeout(Duration.ofSeconds(2))
                .build();

        HttpResponse<String> resp =
                client.send(req, HttpResponse.BodyHandlers.ofString(StandardCharsets.UTF_8));

        assertEquals(204, resp.statusCode(), "DELETE /movies должен вернуть 204");

        String contentTypeHeaderValue =
                resp.headers().firstValue("Content-Type").orElse("");

        assertEquals("application/json; charset=UTF-8", contentTypeHeaderValue,
                "Content-Type должен содержать формат данных и кодировку");

        String body = resp.body().trim();
        assertTrue(body.isEmpty());
        assertNotEquals(first, moviesStore.getById(first.getId()));
        assertNull(moviesStore.getById(first.getId()));
        assertEquals(second, moviesStore.getById(second.getId()));
        assertEquals(1, moviesStore.getAll().size());
    }

    @Test
    public void deleteMovieById_whenMovieNotFound_returnsNotFound() throws IOException, InterruptedException {
        HttpRequest req = HttpRequest.newBuilder()
                .uri(URI.create(BASE + "/movies/999"))
                .DELETE()
                .timeout(Duration.ofSeconds(2))
                .build();

        HttpResponse<String> resp =
                client.send(req, HttpResponse.BodyHandlers.ofString(StandardCharsets.UTF_8));

        assertEquals(404, resp.statusCode(), "DELETE /movies должен вернуть 404");

        String contentTypeHeaderValue =
                resp.headers().firstValue("Content-Type").orElse("");

        assertEquals("application/json; charset=UTF-8", contentTypeHeaderValue,
                "Content-Type должен содержать формат данных и кодировку");

        String body = resp.body().trim();
        ErrorResponse response = gson.fromJson(body, ErrorResponse.class);

        assertNotNull(response);
        assertEquals("Фильм не найден", response.getError());
        assertNull(response.getDetails());
        assertTrue(moviesStore.getAll().isEmpty());
    }

    @Test
    public void deleteMovieById_whenIdIsInvalid_returnsBadRequest() throws IOException, InterruptedException {
        HttpRequest req = HttpRequest.newBuilder()
                .uri(URI.create(BASE + "/movies/aaa"))
                .DELETE()
                .timeout(Duration.ofSeconds(2))
                .build();

        HttpResponse<String> resp =
                client.send(req, HttpResponse.BodyHandlers.ofString(StandardCharsets.UTF_8));

        assertEquals(400, resp.statusCode(), "DELETE /movies должен вернуть 400");

        String contentTypeHeaderValue =
                resp.headers().firstValue("Content-Type").orElse("");

        assertEquals("application/json; charset=UTF-8", contentTypeHeaderValue,
                "Content-Type должен содержать формат данных и кодировку");

        String body = resp.body().trim();
        ErrorResponse response = gson.fromJson(body, ErrorResponse.class);

        assertNotNull(response);
        assertEquals("Некорректный ID", response.getError());
        assertNull(response.getDetails());
        assertTrue(moviesStore.getAll().isEmpty());
    }

    @Test
    public void getMovies_whenYearMatches_returnsFilteredMovies() throws IOException, InterruptedException {
        Movie first = moviesStore.add("Матрица", 1999);
        Movie second = moviesStore.add("Криминальное чтиво", 1994);
        Movie third = moviesStore.add("Форрест Гамп", 1994);

        HttpRequest req = HttpRequest.newBuilder()
                .uri(URI.create(BASE + "/movies?year=1994"))
                .GET()
                .timeout(Duration.ofSeconds(2))
                .build();

        HttpResponse<String> resp =
                client.send(req, HttpResponse.BodyHandlers.ofString(StandardCharsets.UTF_8));

        assertEquals(200, resp.statusCode(), "GET /movies должен вернуть 200");

        String contentTypeHeaderValue =
                resp.headers().firstValue("Content-Type").orElse("");

        assertEquals("application/json; charset=UTF-8", contentTypeHeaderValue,
                "Content-Type должен содержать формат данных и кодировку");

        String body = resp.body().trim();

        List<Movie> movies = gson.fromJson(body, new ListOfMoviesTypeToken().getType());
        assertNotNull(movies);
        assertEquals(2, movies.size(), "В списке должно быть два фильма");
        assertFalse(movies.stream().anyMatch(movie -> movie.getId() == first.getId() && movie.getTitle().equals(first.getTitle()) && movie.getYear() == first.getYear()));
        assertTrue(movies.stream().anyMatch(movie -> movie.getId() == second.getId() && movie.getTitle().equals(second.getTitle()) && movie.getYear() == second.getYear()));
        assertTrue(movies.stream().anyMatch(movie -> movie.getId() == third.getId() && movie.getTitle().equals(third.getTitle()) && movie.getYear() == third.getYear()));
    }

    @Test
    public void getMovies_whenYearDoesNotMatch_returnsEmptyArray() throws IOException, InterruptedException {
        Movie first = moviesStore.add("Матрица", 1999);
        Movie second = moviesStore.add("Криминальное чтиво", 1994);
        Movie third = moviesStore.add("Форрест Гамп", 1994);

        HttpRequest req = HttpRequest.newBuilder()
                .uri(URI.create(BASE + "/movies?year=1991"))
                .GET()
                .timeout(Duration.ofSeconds(2))
                .build();

        HttpResponse<String> resp =
                client.send(req, HttpResponse.BodyHandlers.ofString(StandardCharsets.UTF_8));

        assertEquals(200, resp.statusCode(), "GET /movies должен вернуть 200");

        String contentTypeHeaderValue =
                resp.headers().firstValue("Content-Type").orElse("");

        assertEquals("application/json; charset=UTF-8", contentTypeHeaderValue,
                "Content-Type должен содержать формат данных и кодировку");

        String body = resp.body().trim();

        List<Movie> movies = gson.fromJson(body, new ListOfMoviesTypeToken().getType());
        assertNotNull(movies);
        assertTrue(movies.isEmpty(), "Список должен быть пуст");
    }


    @Test
    public void getMovies_whenYearIsInvalid_returnsBadRequest() throws IOException, InterruptedException {
        HttpRequest req = HttpRequest.newBuilder()
                .uri(URI.create(BASE + "/movies?year=aaa"))
                .GET()
                .timeout(Duration.ofSeconds(2))
                .build();
        HttpResponse<String> resp =
                client.send(req, HttpResponse.BodyHandlers.ofString(StandardCharsets.UTF_8));
        String contentTypeHeaderValue =
                resp.headers().firstValue("Content-Type").orElse("");
        assertEquals(400, resp.statusCode(), "GET /movies должен вернуть 400");
        assertEquals("application/json; charset=UTF-8", contentTypeHeaderValue,
                "Content-Type должен содержать формат данных и кодировку");

        String body = resp.body().trim();
        ErrorResponse response = gson.fromJson(body, ErrorResponse.class);

        assertNotNull(response);
        assertEquals("Некорректный параметр запроса — 'year'", response.getError());
        assertNull(response.getDetails());

    }


    @Test
    public void unsupportedMethod_returnsMethodNotAllowed() throws IOException, InterruptedException {
        HttpRequest req = HttpRequest.newBuilder()
                .uri(URI.create(BASE + "/movies"))
                .PUT(HttpRequest.BodyPublishers.noBody())
                .timeout(Duration.ofSeconds(2))
                .build();

        HttpResponse<String> resp =
                client.send(req, HttpResponse.BodyHandlers.ofString(StandardCharsets.UTF_8));
        String contentTypeHeaderValue =
                resp.headers().firstValue("Content-Type").orElse("");
        assertEquals(405, resp.statusCode(), "PUT /movies должен вернуть 405");
        assertEquals("application/json; charset=UTF-8", contentTypeHeaderValue,
                "Content-Type должен содержать формат данных и кодировку");

        String body = resp.body().trim();
        ErrorResponse response = gson.fromJson(body, ErrorResponse.class);

        assertNotNull(response);
        assertEquals("Метод не поддерживается", response.getError());
        assertNull(response.getDetails());
        assertTrue(moviesStore.getAll().isEmpty(), "Список должен быть пуст");
    }
}

