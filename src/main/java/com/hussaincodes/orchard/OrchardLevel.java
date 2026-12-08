package com.hussaincodes.orchard;

import java.util.List;
import java.util.Set;

record OrchardLevel(String name, String note, int par, Cell gardener, Cell seed,
                    Cell water, Cell bloom, Gravity gravity, Set<Cell> rocks) {
    static List<OrchardLevel> all() {
        return List.of(
            new OrchardLevel("First Sprout", "The moon is calm. Give the seed a gentle nudge.", 5,
                new Cell(2, 2), new Cell(2, 3), new Cell(4, 6), new Cell(6, 5), Gravity.SOUTH, Set.of()),
            new OrchardLevel("Sideways Rain", "Gravity points east. The planter is at the edge.", 4,
                new Cell(1, 7), new Cell(2, 7), new Cell(5, 7), new Cell(4, 7), Gravity.EAST, Set.of()),
            new OrchardLevel("Glass Ceiling", "Catch the seed just under the glass ridge.", 4,
                new Cell(4, 2), new Cell(5, 4), new Cell(6, 4), new Cell(2, 4), Gravity.NORTH,
                Set.of(new Cell(1, 4))),
            new OrchardLevel("A Pocket of Wind", "The stone shelves make a small pocket for water.", 8,
                new Cell(2, 2), new Cell(2, 5), new Cell(3, 5), new Cell(6, 5), Gravity.SOUTH,
                Set.of(new Cell(5, 3), new Cell(5, 4), new Cell(5, 5))),
            new OrchardLevel("Root Around", "Turn the moon twice and bring the seed around the rock.", 10,
                new Cell(6, 1), new Cell(2, 2), new Cell(2, 6), new Cell(6, 6), Gravity.EAST,
                Set.of(new Cell(4, 4), new Cell(5, 4), new Cell(6, 4))),
            new OrchardLevel("Dawn Side", "One last patch. Leave a drop beside the new bloom.", 12,
                new Cell(1, 6), new Cell(3, 2), new Cell(5, 5), new Cell(2, 6), Gravity.WEST,
                Set.of(new Cell(3, 4), new Cell(4, 4), new Cell(5, 4)))
        );
    }
}

record Cell(int row, int col) {
    Cell step(Gravity gravity) { return new Cell(row + gravity.dr, col + gravity.dc); }
    Cell step(int dr, int dc) { return new Cell(row + dr, col + dc); }
    int distanceTo(Cell other) { return Math.abs(row - other.row) + Math.abs(col - other.col); }
}

enum Gravity {
    NORTH(-1, 0, "↑"), EAST(0, 1, "→"), SOUTH(1, 0, "↓"), WEST(0, -1, "←");

    final int dr;
    final int dc;
    final String arrow;

    Gravity(int dr, int dc, String arrow) { this.dr = dr; this.dc = dc; this.arrow = arrow; }
    Gravity clockwise() { return values()[(ordinal() + 1) % values().length]; }
    Gravity counterClockwise() { return values()[(ordinal() + values().length - 1) % values().length]; }
}

