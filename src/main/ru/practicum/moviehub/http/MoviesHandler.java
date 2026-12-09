package ru.practicum.moviehub.http;

import com.google.gson.Gson;
import com.sun.net.httpserver.HttpExchange;
import ru.practicum.moviehub.model.Movie;
import ru.practicum.moviehub.store.MoviesStore;

import java.io.IOException;
import java.nio.charset.StandardCharsets;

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
        String request = new String(ex.getRequestBody().readAllBytes(), StandardCharsets.UTF_8);
        Movie requestMovie = gson.fromJson(request, Movie.class);
        Movie createdMovie = moviesStore.add(requestMovie.getTitle(), requestMovie.getYear());
        sendJson(ex, 201, gson.toJson(createdMovie));
    }
}