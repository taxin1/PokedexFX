# PokedexFX

A minimal, aesthetic JavaFX Pokédex powered by [PokéAPI](https://pokeapi.co/).

## Features
- Browse Pokémon in a responsive card grid
- Instant search by name or number
- Filter by type and sort by number/name
- Detail view with artwork, types, description, height/weight, abilities, and base stat bars
- Evolution chain (click to navigate)
- Favorites (persisted locally)
- Disk caching for API responses and sprites for fast/offline-friendly browsing

## Requirements
- JDK 17+ (the project is configured for Java 17 bytecode; runs fine on newer JDKs)
- Maven 3.9+

## Run
```bash
mvn clean javafx:run
```

## Notes
- Data is fetched from PokéAPI on first use and cached under `~/.pokedexfx/cache`.
- Favorites are stored in `~/.pokedexfx/favorites.json`.
