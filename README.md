# Orbit Orchard

An original little lunar gardening puzzle. Guide a tiny moon gardener around the greenhouse, turn gravity, and coax a drifting seed and a drop of rain into the planter. Each turn shifts both loose objects; rocks and the gardener shape their path. Six hand-built gardens teach the rules, then ask you to plan a little farther ahead.

Built in Java 21 with Swing. A local SQLite database saves cleared gardens, best turn counts, and resets. No account, server, or online leaderboard.

## Play

1. Install a Java 21 JDK.
2. Windows: `gradlew.bat run` · macOS/Linux: `./gradlew run`
3. Move with the arrow keys or WASD. Press Q/E to turn gravity, and U to undo one turn. The controls on the right can also be clicked.
4. Get the seed onto the green planter. Keep the rain drop in a neighboring tile to grow a flower.
5. Reset to replay and improve your turn count. Clear a garden to unlock the next one.

Progress is stored at `~/.orbit-orchard/orchard.db` (`%USERPROFILE%\.orbit-orchard\orchard.db` on Windows). The application creates its database and tables at first launch.

## Rules

- The gardener moves one square at a time and can push one loose object if the next square is free.
- Rotating gravity is a turn. After every move or rotation, the seed and rain slide as far as they can in the current direction.
- Walls and rocks stop objects. The gardener also blocks their movement.
- A flower grows when the seed rests on the planter and the water drop rests beside it.
- Undo rewinds the last move or gravity turn. Reset restarts the current garden.

## Database

SQLite keeps two tables: `level_progress` stores each cleared garden's lowest turn count; `garden_runs` keeps a history of clears and resets. Writes use a transaction. Delete the local database file to reset all progress.

## Build

```shell
./gradlew build
```

Windows: `gradlew.bat build`. The Gradle wrapper fetches Gradle 8.14.3, and the build downloads SQLite JDBC from Maven Central. No separate database server is needed.

## License

MIT. See [LICENSE](LICENSE).

