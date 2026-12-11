package ru.practicum.moviehub.http;

import com.google.gson.Gson;
import com.google.gson.JsonSyntaxException;
import com.sun.net.httpserver.HttpExchange;
import ru.practicum.moviehub.api.ErrorResponse;
import ru.practicum.moviehub.model.Movie;
import ru.practicum.moviehub.store.MoviesStore;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;

public class MoviesHandler extends BaseHttpHandler {

    private static final int MAX_TITLE_LENGTH = 100;
    private static final int MIN_YEAR = 1888;

    private final MoviesStore moviesStore;
    private final Gson gson;

    public MoviesHandler(MoviesStore moviesStore) {
        this.moviesStore = moviesStore;
        this.gson = new Gson();
    }

    @Override
    public void handle(HttpExchange ex) throws IOException {
        String method = ex.getRequestMethod();
        String path = ex.getRequestURI().getPath();
        String[] parts = path.split("/", -1);

        if (path.equals("/movies")) {
            if (method.equalsIgnoreCase("GET")) {
                handleGet(ex);
            } else if (method.equalsIgnoreCase("POST")) {
                handlePost(ex);
            } else {
                sendMethodNotAllowed(ex, "GET, POST");
            }
        } else if (parts.length == 3 && parts[1].equals("movies")) {
            if (method.equalsIgnoreCase("GET")) {
                handleGetById(ex, parts[2]);
            } else if (method.equalsIgnoreCase("DELETE")) {
                handleDeleteById(ex, parts[2]);
            } else {
                sendMethodNotAllowed(ex, "GET, DELETE");
            }
        } else {
            sendError(ex, 404, "Эндпоинт не найден");
        }
    }

    private void handleGet(HttpExchange ex) throws IOException {
        String query = ex.getRequestURI().getQuery();

        if (query == null) {
            sendJson(ex, 200, gson.toJson(moviesStore.getAll()));
        } else {
            handleGetByYear(ex, query);
        }
    }

    private void handleGetById(HttpExchange ex, String id)
            throws IOException {
        int movieId;

        try {
            movieId = Integer.parseInt(id);
        } catch (NumberFormatException e) {
            sendError(ex, 400, "Некорректный ID");
            return;
        }

        Movie movie = moviesStore.getById(movieId);

        if (movie == null) {
            sendError(ex, 404, "Фильм не найден");
            return;
        }

        sendJson(ex, 200, gson.toJson(movie));
    }

    private void handleGetByYear(HttpExchange ex, String query)
            throws IOException {
        String[] parts = query.split("=", -1);

        if (parts.length != 2 || !parts[0].equals("year")) {
            sendError(ex, 400, "Некорректный параметр запроса — 'year'");
            return;
        }

        int year;

        try {
            year = Integer.parseInt(parts[1]);
        } catch (NumberFormatException e) {
            sendError(ex, 400, "Некорректный параметр запроса — 'year'");
            return;
        }

        sendJson(ex, 200, gson.toJson(moviesStore.getByYear(year)));
    }

    private void handleDeleteById(HttpExchange ex, String id)
            throws IOException {
        int movieId;

        try {
            movieId = Integer.parseInt(id);
        } catch (NumberFormatException e) {
            sendError(ex, 400, "Некорректный ID");
            return;
        }

        boolean isDeleted = moviesStore.deleteById(movieId);

        if (isDeleted) {
            sendNoContent(ex);
        } else {
            sendError(ex, 404, "Фильм не найден");
        }
    }

    private void handlePost(HttpExchange ex) throws IOException {
        String contentType = ex.getRequestHeaders().getFirst("Content-Type");

        if (!isJsonContentType(contentType)) {
            sendError(ex, 415, "Неподдерживаемый тип содержимого");
            return;
        }

        String request = new String(
                ex.getRequestBody().readAllBytes(),
                StandardCharsets.UTF_8
        );

        Movie requestMovie;

        try {
            requestMovie = gson.fromJson(request, Movie.class);
        } catch (JsonSyntaxException e) {
            sendError(ex, 400, "Некорректный JSON");
            return;
        }

        if (requestMovie == null) {
            sendError(ex, 400, "Некорректный JSON");
            return;
        }

        List<String> validationErrors = validateMovie(requestMovie);

        if (validationErrors.isEmpty()) {
            Movie createdMovie = moviesStore.add(
                    requestMovie.getTitle(),
                    requestMovie.getYear()
            );

            sendJson(ex, 201, gson.toJson(createdMovie));
        } else {
            sendJson(ex, 422, gson.toJson(
                    new ErrorResponse("Ошибка валидации", validationErrors)
            ));
        }
    }

    private List<String> validateMovie(Movie movie) {
        List<String> validationErrors = new ArrayList<>();
        int maxYear = LocalDateTime.now().getYear() + 1;

        if (movie.getTitle() == null || movie.getTitle().isBlank()) {
            validationErrors.add("название не должно быть пустым");
        } else if (movie.getTitle().length() > MAX_TITLE_LENGTH) {
            validationErrors.add(
                    "название не должно превышать %d символов"
                            .formatted(MAX_TITLE_LENGTH)
            );
        }

        if (movie.getYear() < MIN_YEAR || movie.getYear() > maxYear) {
            validationErrors.add(
                    "год должен быть между %d и %d"
                            .formatted(MIN_YEAR, maxYear)
            );
        }

        return validationErrors;
    }

    private boolean isJsonContentType(String contentType) {
        if (contentType == null) {
            return false;
        }

        String mediaType = contentType.split(";", 2)[0].trim();
        return mediaType.equalsIgnoreCase("application/json");
    }

    private void sendError(HttpExchange ex, int status, String message)
            throws IOException {
        sendJson(ex, status, gson.toJson(new ErrorResponse(message)));
    }

    private void sendMethodNotAllowed(HttpExchange ex, String allowedMethods)
            throws IOException {
        ex.getResponseHeaders().set("Allow", allowedMethods);
        sendError(ex, 405, "Метод не поддерживается");
    }
}