package ru.practicum.moviehub.store;

import ru.practicum.moviehub.model.Movie;

import java.util.HashMap;
import java.util.List;
import java.util.Map;

public class MoviesStore {

    private final Map<Integer, Movie> movies = new HashMap<>();
    private int nextId = 1;


    public List<Movie> getAll() {
        return List.copyOf(movies.values());
    }

    public Movie add(String title, int year) {
        Movie movie = new Movie(nextId++, title, year);
        movies.put(movie.getId(), movie);
        return movie;
    }

    public void clear() {
        movies.clear();
        nextId = 1;
    }

    public Movie getById(int id) {
        return movies.get(id);
    }

    public boolean deleteById(int id) {
        if (movies.containsKey(id)) {
            movies.remove(id);
            return true;
        } else {
            return false;
        }
    }

    public List<Movie> getByYear(int year) {
        return movies.values().stream()
                .filter(movie -> movie.getYear() == year)
                .toList();
    }
}