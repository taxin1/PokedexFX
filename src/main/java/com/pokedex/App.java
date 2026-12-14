package com.pokedex;

import com.fasterxml.jackson.databind.DeserializationFeature;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.pokedex.service.CacheService;
import com.pokedex.service.FavoritesService;
import com.pokedex.service.PokeApiClient;
import com.pokedex.service.PokemonRepository;
import com.pokedex.ui.MainView;
import com.pokedex.util.ImageCache;
import javafx.application.Application;
import javafx.scene.Scene;
import javafx.scene.image.Image;
import javafx.scene.text.Font;
import javafx.stage.Stage;

import java.net.http.HttpClient;
import java.nio.file.Path;
import java.time.Duration;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

public class App extends Application {
    private ExecutorService executor;

    @Override
    public void start(Stage stage) {
        executor = Executors.newFixedThreadPool(Math.max(4, Runtime.getRuntime().availableProcessors()), r -> {
            Thread t = new Thread(r);
            t.setDaemon(true);
            t.setName("pokedex-worker");
            return t;
        });

        Path appDir = Path.of(System.getProperty("user.home"), ".pokedexfx");
        Path cacheDir = appDir.resolve("cache");
        Path imageCacheDir = cacheDir.resolve("images");

        HttpClient http = HttpClient.newBuilder()
                .connectTimeout(Duration.ofSeconds(10))
                .followRedirects(HttpClient.Redirect.NORMAL)
                .build();
        ObjectMapper mapper = new ObjectMapper().configure(DeserializationFeature.FAIL_ON_UNKNOWN_PROPERTIES, false);
        CacheService cacheService = new CacheService(cacheDir.resolve("api"), Duration.ofHours(24));
        PokeApiClient apiClient = new PokeApiClient(http, mapper, cacheService);
        PokemonRepository repository = new PokemonRepository(apiClient, executor);
        FavoritesService favoritesService = new FavoritesService(appDir.resolve("favorites.json"), mapper);
        ImageCache imageCache = new ImageCache(http, imageCacheDir);

        MainView mainView = new MainView(repository, favoritesService, imageCache, executor);
        Scene scene = new Scene(mainView.getRoot(), 1280, 800);
        var css = App.class.getResource("/css/app.css");
        if (css != null) {
            scene.getStylesheets().add(css.toExternalForm());
        }
        // load a default font if present; otherwise system fonts are used
        Font.getFamilies();

        stage.setTitle("PokedexFX");
        stage.setMinWidth(980);
        stage.setMinHeight(680);
        stage.setScene(scene);
        // Optional icon: only set if resource exists
        var icon = App.class.getResourceAsStream("/icons/pokeball.png");
        if (icon != null) {
            stage.getIcons().add(new Image(icon));
        }
        stage.show();

        mainView.showBrowse();
    }

    @Override
    public void stop() {
        if (executor != null) {
            executor.shutdownNow();
        }
    }

    public static void main(String[] args) {
        launch(args);
    }
}
