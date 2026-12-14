package com.pokedex.ui;

import com.pokedex.model.EvolutionStage;
import com.pokedex.model.PokemonDetail;
import com.pokedex.model.PokemonSummary;
import com.pokedex.model.Stat;
import com.pokedex.service.FavoritesService;
import com.pokedex.service.PokemonRepository;
import com.pokedex.ui.components.StatBar;
import com.pokedex.ui.components.TypeChip;
import com.pokedex.util.FormatUtil;
import com.pokedex.util.ImageCache;
import javafx.animation.PauseTransition;
import javafx.application.Platform;
import javafx.concurrent.Task;
import javafx.geometry.Insets;
import javafx.geometry.Pos;
import javafx.scene.Node;
import javafx.scene.control.*;
import javafx.scene.image.Image;
import javafx.scene.image.ImageView;
import javafx.scene.layout.*;
import javafx.scene.shape.Rectangle;
import javafx.util.Duration;

import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.ExecutorService;
import java.util.function.Consumer;

public class MainView {
    private final PokemonRepository repository;
    private final FavoritesService favoritesService;
    private final ImageCache imageCache;
    private final ExecutorService executor;

    private final BorderPane root = new BorderPane();
    private final StackPane contentStack = new StackPane();
    private final FlowPane grid = new FlowPane();
    private final ScrollPane browseScroll = new ScrollPane();
    private final VBox browseView = new VBox(16);
    private final VBox detailView = new VBox();
    private final Label statusLabel = new Label("Ready");
    private final ProgressIndicator headerSpinner = new ProgressIndicator();
    private final TextField searchField = new TextField();
    private final ComboBox<String> typeFilter = new ComboBox<>();
    private final ComboBox<String> sortBox = new ComboBox<>();
    private final ToggleButton favoritesToggle = new ToggleButton("Favorites");
    private final Button loadMoreButton = new Button("Load more");
    private final Label countLabel = new Label("");

    private final List<PokemonSummary> loaded = new ArrayList<>();
    private int offset = 0;
    private final int pageSize = 60;
    private boolean loading = false;
    private boolean favoritesOnly = false;
    private String currentDetailName = null;

    public MainView(PokemonRepository repository, FavoritesService favoritesService, ImageCache imageCache, ExecutorService executor) {
        this.repository = repository;
        this.favoritesService = favoritesService;
        this.imageCache = imageCache;
        this.executor = executor;
        buildUi();
    }

    public BorderPane getRoot() {
        return root;
    }

    private void buildUi() {
        root.getStyleClass().add("app-root");
        root.setTop(buildHeader());
        root.setCenter(buildContent());
        root.setBottom(buildStatusBar());

        // initial type options
        typeFilter.getItems().addAll("All Types", "normal", "fire", "water", "electric", "grass", "ice",
                "fighting", "poison", "ground", "flying", "psychic", "bug", "rock", "ghost", "dragon", "dark", "steel", "fairy");
        typeFilter.getSelectionModel().selectFirst();
        typeFilter.setOnAction(e -> refreshList(true));

        sortBox.getItems().addAll("Number", "Name");
        sortBox.getSelectionModel().selectFirst();
        sortBox.setOnAction(e -> refreshList(true));

        favoritesToggle.setOnAction(e -> {
            favoritesOnly = favoritesToggle.isSelected();
            favoritesToggle.setText(favoritesOnly ? "Favorites ✓" : "Favorites");
            refreshList(true);
        });

        PauseTransition debounce = new PauseTransition(Duration.millis(350));
        searchField.textProperty().addListener((obs, o, n) -> {
            debounce.setOnFinished(e -> refreshList(true));
            debounce.playFromStart();
        });

        loadMoreButton.getStyleClass().add("secondary-button");
        loadMoreButton.setOnAction(e -> loadMore());
    }

    private Node buildHeader() {
        VBox header = new VBox(12);
        header.getStyleClass().add("app-header");
        header.setPadding(new Insets(20, 28, 16, 28));

        Label title = new Label("Pokédex");
        title.getStyleClass().add("app-title");
        Label subtitle = new Label("Discover and explore Pokémon");
        subtitle.getStyleClass().add("app-subtitle");

        VBox titleBox = new VBox(2, title, subtitle);

        headerSpinner.setMaxSize(22, 22);
        headerSpinner.setVisible(false);

        Region spacer = new Region();
        HBox.setHgrow(spacer, Priority.ALWAYS);

        HBox topRow = new HBox(16, titleBox, spacer, headerSpinner);
        topRow.setAlignment(Pos.CENTER_LEFT);

        searchField.setPromptText("Search by name or number...");
        searchField.getStyleClass().add("search-field");
        searchField.setPrefWidth(320);

        typeFilter.getStyleClass().add("filter-combo");
        sortBox.getStyleClass().add("filter-combo");
        typeFilter.setPrefWidth(160);
        sortBox.setPrefWidth(140);

        favoritesToggle.getStyleClass().add("toggle-pill");

        Button refreshBtn = new Button("Refresh");
        refreshBtn.getStyleClass().add("ghost-button");
        refreshBtn.setOnAction(e -> refreshList(true));

        HBox controls = new HBox(10, searchField, typeFilter, sortBox, favoritesToggle, refreshBtn);
        controls.setAlignment(Pos.CENTER_LEFT);
        controls.getStyleClass().add("controls-row");

        header.getChildren().addAll(topRow, controls);
        return header;
    }

    private Node buildContent() {
        grid.setHgap(16);
        grid.setVgap(16);
        grid.setPadding(new Insets(8, 4, 24, 4));
        grid.setPrefWrapLength(900);

        countLabel.getStyleClass().add("muted");

        VBox loadMoreBox = new VBox(10, loadMoreButton);
        loadMoreBox.setAlignment(Pos.CENTER);
        loadMoreBox.setPadding(new Insets(8, 0, 24, 0));

        browseView.setPadding(new Insets(20, 28, 0, 28));
        browseView.getChildren().addAll(countLabel, grid, loadMoreBox);
        browseView.getStyleClass().add("browse-view");

        browseScroll.setContent(browseView);
        browseScroll.setFitToWidth(true);
        browseScroll.setHbarPolicy(ScrollPane.ScrollBarPolicy.NEVER);
        browseScroll.getStyleClass().add("content-scroll");

        detailView.getStyleClass().add("detail-view");
        detailView.setPadding(new Insets(24, 28, 28, 28));
        detailView.setVisible(false);
        detailView.setManaged(false);

        contentStack.getChildren().addAll(browseScroll, detailView);
        VBox.setVgrow(contentStack, Priority.ALWAYS);
        return contentStack;
    }

    private Node buildStatusBar() {
        HBox bar = new HBox();
        bar.getStyleClass().add("status-bar");
        bar.setPadding(new Insets(8, 20, 8, 20));
        statusLabel.getStyleClass().add("status-label");
        bar.getChildren().add(statusLabel);
        return bar;
    }

    public void showBrowse() {
        detailView.setVisible(false);
        detailView.setManaged(false);
        browseScroll.setVisible(true);
        browseScroll.setManaged(true);
        currentDetailName = null;
        if (loaded.isEmpty()) {
            refreshList(true);
        }
    }

    private void refreshList(boolean reset) {
        if (reset) {
            offset = 0;
            loaded.clear();
            grid.getChildren().clear();
        }
        loadMore();
    }

    private void loadMore() {
        if (loading) return;
        loading = true;
        setBusy(true, "Loading Pokémon...");

        String query = searchField.getText();
        String type = typeFilter.getValue();
        if (type != null && type.equalsIgnoreCase("All Types")) type = "all";
        String sort = sortBox.getValue();

        final String fType = type;
        final String fSort = sort;
        final int currentOffset = offset;

        Task<List<PokemonSummary>> task = new Task<>() {
            @Override
            protected List<PokemonSummary> call() {
                return repository.searchAndFilter(query, fType, fSort, pageSize, currentOffset).join();
            }
        };

        task.setOnSucceeded(e -> {
            List<PokemonSummary> results = task.getValue();
            List<PokemonSummary> toShow = new ArrayList<>();
            for (PokemonSummary s : results) {
                if (favoritesOnly && !favoritesService.isFavorite(s.getId())) continue;
                toShow.add(s);
            }
            if (currentOffset == 0) {
                grid.getChildren().clear();
                loaded.clear();
            }
            for (PokemonSummary s : toShow) {
                loaded.add(s);
                grid.getChildren().add(createCard(s));
            }
            // when favorites only, we may need to keep pulling (simple approach: show what we got)
            offset = currentOffset + results.size();
            boolean hasMore = results.size() >= pageSize && !favoritesOnly;
            loadMoreButton.setVisible(hasMore);
            loadMoreButton.setManaged(hasMore);
            updateCountLabel();
            if (loaded.isEmpty()) {
                grid.getChildren().add(createEmptyState());
            }
            setBusy(false, favoritesOnly ? "Showing favorites" : "Loaded " + loaded.size() + " Pokémon");
            loading = false;
        });

        task.setOnFailed(e -> {
            loading = false;
            setBusy(false, "Could not load Pokémon.");
            if (loaded.isEmpty()) {
                grid.getChildren().setAll(createErrorState(task.getException()));
            } else {
                showInlineError(task.getException());
            }
        });

        executor.submit(task);
    }
    private void updateCountLabel() {
        StringBuilder sb = new StringBuilder();
        sb.append("Showing ").append(loaded.size()).append(" Pokémon");
        String type = typeFilter.getValue();
        if (type != null && !type.equalsIgnoreCase("All Types")) sb.append(" • Type: ").append(FormatUtil.capitalize(type));
        String q = searchField.getText();
        if (q != null && !q.isBlank()) sb.append(" • Search: \"").append(q.trim()).append("\"");
        if (favoritesOnly) sb.append(" • Favorites only");
        countLabel.setText(sb.toString());
    }

    private void setBusy(boolean busy, String message) {
        headerSpinner.setVisible(busy);
        statusLabel.setText(message);
        loadMoreButton.setDisable(busy);
    }

    private Node createCard(PokemonSummary s) {
        VBox card = new VBox(10);
        card.getStyleClass().add("pokemon-card");
        card.setPrefWidth(200);
        card.setMinWidth(200);
        card.setMaxWidth(220);
        card.setAlignment(Pos.TOP_LEFT);
        card.setPadding(new Insets(14));

        StackPane imageWrap = new StackPane();
        imageWrap.getStyleClass().add("card-image-wrap");
        imageWrap.setPrefHeight(150);
        imageWrap.setMinHeight(150);
        Rectangle clip = new Rectangle(172, 150);
        clip.setArcWidth(16);
        clip.setArcHeight(16);
        imageWrap.setClip(clip);

        ImageView iv = new ImageView();
        iv.setFitWidth(120);
        iv.setFitHeight(120);
        iv.setPreserveRatio(true);
        iv.setSmooth(true);
        imageWrap.getChildren().add(iv);
        loadImage(iv, s.getSpriteUrl(), 120);

        Button favBtn = new Button(favoritesService.isFavorite(s.getId()) ? "♥" : "♡");
        favBtn.getStyleClass().add("fav-button");
        favBtn.setFocusTraversable(false);
        updateFavButtonStyle(favBtn, favoritesService.isFavorite(s.getId()));
        favBtn.setOnAction(e -> {
            e.consume();
            favoritesService.toggle(s.getId());
            boolean nowFav = favoritesService.isFavorite(s.getId());
            favBtn.setText(nowFav ? "♥" : "♡");
            updateFavButtonStyle(favBtn, nowFav);
            if (favoritesOnly && !nowFav) {
                refreshList(true);
            }
        });

        HBox top = new HBox();
        Region sp = new Region();
        HBox.setHgrow(sp, Priority.ALWAYS);
        Label idLabel = new Label(s.getFormattedId());
        idLabel.getStyleClass().add("card-id");
        top.getChildren().addAll(idLabel, sp, favBtn);
        top.setAlignment(Pos.CENTER_LEFT);

        Label nameLabel = new Label(s.getDisplayName());
        nameLabel.getStyleClass().add("card-name");
        nameLabel.setWrapText(true);

        HBox typesBox = new HBox(6);
        typesBox.setAlignment(Pos.CENTER_LEFT);
        typesBox.getStyleClass().add("card-types");
        if (s.getTypes() == null || s.getTypes().isEmpty()) {
            Label placeholder = new Label("...");
            placeholder.getStyleClass().add("muted");
            typesBox.getChildren().add(placeholder);
            // hydrate types async
            repository.hydrateSummary(s).thenAccept(full -> Platform.runLater(() -> {
                if (full != null && full.getTypes() != null && !full.getTypes().isEmpty()) {
                    typesBox.getChildren().clear();
                    for (String t : full.getTypes()) {
                        typesBox.getChildren().add(new TypeChip(t));
                    }
                }
            }));
        } else {
            for (String t : s.getTypes()) {
                typesBox.getChildren().add(new TypeChip(t));
            }
        }

        card.getChildren().addAll(top, imageWrap, nameLabel, typesBox);
        card.setOnMouseClicked(e -> showDetail(String.valueOf(s.getId())));
        card.setFocusTraversable(true);
        card.setOnKeyPressed(e -> {
            switch (e.getCode()) {
                case ENTER, SPACE -> showDetail(String.valueOf(s.getId()));
                default -> { }
            }
        });
        return card;
    }

    private void updateFavButtonStyle(Button btn, boolean fav) {
        btn.getStyleClass().removeAll("fav-active", "fav-inactive");
        btn.getStyleClass().add(fav ? "fav-active" : "fav-inactive");
    }

    private void loadImage(ImageView iv, String url, double size) {
        if (url == null || url.isBlank()) return;
        imageCache.load(url).thenAccept(img -> {
            if (img != null) {
                Platform.runLater(() -> {
                    iv.setImage(img);
                    iv.setFitWidth(size);
                    iv.setFitHeight(size);
                });
            }
        });
    }

    private Node createEmptyState() {
        VBox box = new VBox(10);
        box.setAlignment(Pos.CENTER);
        box.setPadding(new Insets(60));
        box.getStyleClass().add("empty-state");
        Label icon = new Label("🔎");
        icon.setStyle("-fx-font-size: 36px;");
        Label title = new Label("No Pokémon found");
        title.getStyleClass().add("empty-title");
        Label msg = new Label("Try a different name, number, or filter.");
        msg.getStyleClass().add("muted");
        box.getChildren().addAll(icon, title, msg);
        return box;
    }

    private Node createErrorState(Throwable ex) {
        VBox box = new VBox(12);
        box.setAlignment(Pos.CENTER);
        box.setPadding(new Insets(60));
        box.getStyleClass().add("empty-state");

        Label title = new Label("Couldn't load Pokémon");
        title.getStyleClass().add("empty-title");
        String detail = ex == null ? "Unknown error" : rootCause(ex).getMessage();
        Label msg = new Label(detail == null ? "Check your internet connection and try again." : detail);
        msg.getStyleClass().add("muted");
        msg.setWrapText(true);
        msg.setMaxWidth(420);

        Button retry = new Button("Retry");
        retry.getStyleClass().add("primary-button");
        retry.setOnAction(e -> refreshList(true));

        box.getChildren().addAll(title, msg, retry);
        return box;
    }

    private void showInlineError(Throwable ex) {
        Alert alert = new Alert(Alert.AlertType.ERROR);
        alert.setTitle("Error");
        alert.setHeaderText("Something went wrong");
        alert.setContentText(rootCause(ex).getMessage());
        alert.show();
    }

    private Throwable rootCause(Throwable t) {
        Throwable cur = t;
        while (cur.getCause() != null && cur.getCause() != cur) cur = cur.getCause();
        return cur == null ? t : cur;
    }
    private void showDetail(String nameOrId) {
        setBusy(true, "Loading details...");
        detailView.getChildren().clear();
        detailView.setVisible(true);
        detailView.setManaged(true);
        browseScroll.setVisible(false);
        browseScroll.setManaged(false);

        ProgressIndicator pi = new ProgressIndicator();
        VBox loadingBox = new VBox(12, pi, new Label("Loading Pokémon details..."));
        loadingBox.setAlignment(Pos.CENTER);
        loadingBox.setPadding(new Insets(80));
        detailView.getChildren().add(loadingBox);

        Task<PokemonDetail> task = new Task<>() {
            @Override
            protected PokemonDetail call() {
                return repository.loadDetail(nameOrId).join();
            }
        };

        task.setOnSucceeded(e -> {
            PokemonDetail detail = task.getValue();
            currentDetailName = detail.getName();
            renderDetail(detail);
            setBusy(false, "Viewing " + detail.getDisplayName());
        });

        task.setOnFailed(e -> {
            setBusy(false, "Could not load details.");
            detailView.getChildren().clear();
            Button back = new Button("← Back");
            back.getStyleClass().add("ghost-button");
            back.setOnAction(ev -> showBrowse());
            detailView.getChildren().addAll(back, createErrorState(task.getException()));
        });

        executor.submit(task);
    }

    private void renderDetail(PokemonDetail d) {
        detailView.getChildren().clear();

        Button back = new Button("← Back to Pokédex");
        back.getStyleClass().add("ghost-button");
        back.setOnAction(e -> showBrowse());

        Button fav = new Button(favoritesService.isFavorite(d.getId()) ? "♥ Favorite" : "♡ Add to favorites");
        fav.getStyleClass().add("secondary-button");
        fav.setOnAction(e -> {
            favoritesService.toggle(d.getId());
            boolean nowFav = favoritesService.isFavorite(d.getId());
            fav.setText(nowFav ? "♥ Favorite" : "♡ Add to favorites");
        });

        Region spacer = new Region();
        HBox.setHgrow(spacer, Priority.ALWAYS);
        HBox topBar = new HBox(12, back, spacer, fav);
        topBar.setAlignment(Pos.CENTER_LEFT);

        // Hero
        String accent = d.getTypes().isEmpty() ? "#7A8A99" : TypeChip.colorFor(d.getTypes().get(0));

        VBox heroLeft = new VBox(10);
        heroLeft.setAlignment(Pos.CENTER);
        heroLeft.setPadding(new Insets(24));
        heroLeft.getStyleClass().add("detail-hero-image");
        heroLeft.setMinWidth(320);
        heroLeft.setPrefWidth(360);

        ImageView art = new ImageView();
        art.setFitWidth(280);
        art.setFitHeight(280);
        art.setPreserveRatio(true);
        loadImage(art, d.getArtworkUrl() != null ? d.getArtworkUrl() : d.getSpriteUrl(), 280);
        heroLeft.getChildren().add(art);

        Label id = new Label(d.getFormattedId());
        id.getStyleClass().add("detail-id");
        Label name = new Label(d.getDisplayName());
        name.getStyleClass().add("detail-name");
        name.setWrapText(true);

        HBox types = new HBox(8);
        for (String t : d.getTypes()) types.getChildren().add(new TypeChip(t));

        Label desc = new Label(d.getDescription() == null || d.getDescription().isBlank()
                ? "No description available." : d.getDescription());
        desc.getStyleClass().add("detail-description");
        desc.setWrapText(true);
        desc.setMaxWidth(520);

        HBox meta = new HBox(16);
        meta.getChildren().addAll(metaBlock("Height", d.getHeightMeters()), metaBlock("Weight", d.getWeightKg()));
        meta.setAlignment(Pos.CENTER_LEFT);

        FlowPane abilities = new FlowPane(8, 8);
        for (String a : d.getAbilities()) {
            Label chip = new Label(FormatUtil.capitalize(a));
            chip.getStyleClass().add("ability-chip");
            abilities.getChildren().add(chip);
        }
        VBox abilitiesBox = new VBox(6, new Label("Abilities"), abilities);
        ((Label) abilitiesBox.getChildren().get(0)).getStyleClass().add("section-label");

        VBox heroRight = new VBox(10, id, name, types, desc, meta, abilitiesBox);
        heroRight.setPadding(new Insets(24));
        heroRight.setAlignment(Pos.TOP_LEFT);
        HBox.setHgrow(heroRight, Priority.ALWAYS);

        HBox hero = new HBox(20, heroLeft, heroRight);
        hero.getStyleClass().add("detail-hero");
        hero.setPadding(new Insets(10));
        hero.setAlignment(Pos.CENTER_LEFT);

        // Stats
        VBox statsBox = new VBox(10);
        statsBox.getStyleClass().add("panel");
        statsBox.setPadding(new Insets(20));
        Label statsTitle = new Label("Base Stats");
        statsTitle.getStyleClass().add("section-title");
        statsBox.getChildren().add(statsTitle);
        for (Stat s : d.getStats()) {
            statsBox.getChildren().add(new StatBar(s.getDisplayName(), s.getValue(), accent));
        }

        // Evolution
        VBox evoBox = new VBox(12);
        evoBox.getStyleClass().add("panel");
        evoBox.setPadding(new Insets(20));
        Label evoTitle = new Label("Evolution");
        evoTitle.getStyleClass().add("section-title");
        evoBox.getChildren().add(evoTitle);

        if (d.getEvolutionChain() == null || d.getEvolutionChain().isEmpty()) {
            Label none = new Label("No evolution data available.");
            none.getStyleClass().add("muted");
            evoBox.getChildren().add(none);
        } else {
            HBox chain = new HBox(10);
            chain.setAlignment(Pos.CENTER_LEFT);
            chain.setPadding(new Insets(6, 0, 0, 0));
            for (int i = 0; i < d.getEvolutionChain().size(); i++) {
                EvolutionStage stage = d.getEvolutionChain().get(i);
                chain.getChildren().add(createEvolutionCard(stage, stage.getId() == d.getId()));
                if (i < d.getEvolutionChain().size() - 1) {
                    Label arrow = new Label("→");
                    arrow.getStyleClass().add("evo-arrow");
                    chain.getChildren().add(arrow);
                }
            }
            ScrollPane evoScroll = new ScrollPane(chain);
            evoScroll.setFitToHeight(true);
            evoScroll.setVbarPolicy(ScrollPane.ScrollBarPolicy.NEVER);
            evoScroll.setHbarPolicy(ScrollPane.ScrollBarPolicy.AS_NEEDED);
            evoScroll.getStyleClass().add("evo-scroll");
            evoScroll.setMinHeight(170);
            evoBox.getChildren().add(evoScroll);
        }

        VBox content = new VBox(18, topBar, hero, statsBox, evoBox);
        content.setPadding(new Insets(4, 4, 24, 4));

        ScrollPane scroll = new ScrollPane(content);
        scroll.setFitToWidth(true);
        scroll.setHbarPolicy(ScrollPane.ScrollBarPolicy.NEVER);
        scroll.getStyleClass().add("content-scroll");
        VBox.setVgrow(scroll, Priority.ALWAYS);

        detailView.getChildren().add(scroll);
    }

    private VBox metaBlock(String label, String value) {
        Label l = new Label(label);
        l.getStyleClass().add("meta-label");
        Label v = new Label(value);
        v.getStyleClass().add("meta-value");
        VBox box = new VBox(4, l, v);
        box.getStyleClass().add("meta-block");
        box.setPadding(new Insets(10, 14, 10, 14));
        return box;
    }

    private VBox createEvolutionCard(EvolutionStage stage, boolean current) {
        VBox card = new VBox(6);
        card.setAlignment(Pos.CENTER);
        card.setPadding(new Insets(10));
        card.getStyleClass().add("evo-card");
        if (current) card.getStyleClass().add("evo-card-current");
        card.setPrefWidth(130);

        ImageView iv = new ImageView();
        iv.setFitWidth(80);
        iv.setFitHeight(80);
        iv.setPreserveRatio(true);
        loadImage(iv, stage.getSpriteUrl(), 80);

        Label name = new Label(stage.getDisplayName());
        name.getStyleClass().add("evo-name");
        Label id = new Label(FormatUtil.formatId(stage.getId()));
        id.getStyleClass().add("muted");

        card.getChildren().addAll(iv, name, id);
        card.setOnMouseClicked(e -> {
            if (!current) showDetail(String.valueOf(stage.getId()));
        });
        return card;
    }
}
