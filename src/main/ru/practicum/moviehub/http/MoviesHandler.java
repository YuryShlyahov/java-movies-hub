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

    private final MoviesStore moviesStore;
    private final Gson gson;

    public MoviesHandler(MoviesStore moviesStore) {
        this.moviesStore = moviesStore;
        this.gson = new Gson();
    }

    @Override
    public void handle(HttpExchange ex) throws IOException {
        String method = ex.getRequestMethod();
        if (method.equalsIgnoreCase("GET")) {
            handleGet(ex);
        } else if (method.equalsIgnoreCase("POST")) {
            handlePost(ex);
        }
    }

    private void handleGet(HttpExchange ex) throws IOException {
        sendJson(ex, 200, gson.toJson(moviesStore.getAll()));
    }

    private void handlePost(HttpExchange ex) throws IOException {
        String contentType = ex.getRequestHeaders().getFirst("Content-Type");

        if (!isJsonContentType(contentType)) {
            ErrorResponse error = new ErrorResponse("Неподдерживаемый тип содержимого");
            sendJson(ex, 415, gson.toJson(error));
            return;
        }
        String request = new String(ex.getRequestBody().readAllBytes(), StandardCharsets.UTF_8);
        Movie requestMovie;
        try {
            requestMovie = gson.fromJson(request, Movie.class);

        } catch (JsonSyntaxException e) {

            sendJson(ex, 400, gson.toJson(new ErrorResponse("Ошибка валидации")));
            return;
        }
        if (requestMovie == null) {
            sendJson(ex, 400, gson.toJson(new ErrorResponse("Ошибка валидации")));
            return;
        }
        List<String> validationErrors = validateMovie(requestMovie);
        if (validationErrors.isEmpty()) {
            Movie createdMovie = moviesStore.add(requestMovie.getTitle(), requestMovie.getYear());
            sendJson(ex, 201, gson.toJson(createdMovie));
        } else {
            sendJson(ex, 422, gson.toJson(new ErrorResponse("Ошибка валидации", validationErrors)));
        }
    }

    private List<String> validateMovie(Movie movie) {
        List<String> validationErrors = new ArrayList<>();
        if (movie.getTitle() == null || movie.getTitle().isBlank()) {
            validationErrors.add("название не должно быть пустым");
        } else if (movie.getTitle().length() > 100) {
            validationErrors.add("название не должно превышать 100 символов");
        }
        if (movie.getYear() < 1888 || movie.getYear() > LocalDateTime.now().getYear() + 1) {
            validationErrors.add("год должен быть между 1888 и %s".formatted(LocalDateTime.now().getYear() + 1));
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

}