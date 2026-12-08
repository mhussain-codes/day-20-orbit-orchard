package com.hussaincodes.orchard;

import javax.swing.BorderFactory;
import javax.swing.Box;
import javax.swing.BoxLayout;
import javax.swing.JButton;
import javax.swing.JComboBox;
import javax.swing.JFrame;
import javax.swing.JLabel;
import javax.swing.JOptionPane;
import javax.swing.JPanel;
import javax.swing.SwingConstants;
import javax.swing.SwingUtilities;
import javax.swing.UIManager;
import javax.swing.border.EmptyBorder;
import java.awt.BasicStroke;
import java.awt.BorderLayout;
import java.awt.Color;
import java.awt.Component;
import java.awt.Dimension;
import java.awt.Font;
import java.awt.Graphics;
import java.awt.Graphics2D;
import java.awt.RenderingHints;
import java.awt.event.MouseAdapter;
import java.awt.event.MouseEvent;
import java.awt.event.KeyEvent;
import java.sql.SQLException;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

/** Orbit Orchard: rotate gravity to carry seeds and water into a lunar planter. */
public final class OrbitOrchardApp {
    private static final int SIZE = 8;
    private static final Color SPACE = new Color(14, 21, 34);
    private static final Color CARD = new Color(26, 36, 53);
    private static final Color CARD2 = new Color(35, 49, 69);
    private static final Color INK = new Color(239, 241, 226);
    private static final Color SOFT = new Color(160, 174, 183);
    private static final Color MINT = new Color(157, 232, 181);
    private static final Color AQUA = new Color(121, 212, 233);
    private static final Color GOLD = new Color(255, 207, 117);
    private static final List<OrchardLevel> LEVELS = OrchardLevel.all();

    private final OrchardStore store;
    private final Map<Integer, Integer> bestMoves;
    private final JFrame frame = new JFrame("Orbit Orchard — A tiny moon garden");
    private final Board board = new Board();
    private final JLabel levelNo = label("GARDEN 01 / 06", 11, AQUA, Font.BOLD);
    private final JLabel levelName = label("First Sprout", 25, INK, Font.BOLD);
    private final JLabel levelNote = label("The moon is calm. Give the seed a gentle nudge.", 13, SOFT, Font.PLAIN);
    private final JLabel gravityValue = label("↓  SOUTH", 20, GOLD, Font.BOLD);
    private final JLabel turnsValue = label("0", 25, INK, Font.BOLD);
    private final JLabel bestValue = label("—", 18, MINT, Font.BOLD);
    private final JLabel statusValue = label("Move the gardener. The moon pulls loose things after every turn.", 13, INK, Font.PLAIN);
    private final JLabel campaignValue = label("0 gardens grown", 12, SOFT, Font.PLAIN);
    private final JLabel soilValue = label("Grow the seed on the moon-soil. Keep water beside it.", 13, INK, Font.PLAIN);
    private final JComboBox<String> levelPicker = new JComboBox<>();
    private final JButton rotateLeft = button("↶  Turn gravity left", false);
    private final JButton rotateRight = button("Turn gravity right  ↷", false);
    private final JButton undoButton = button("Undo last turn", false);
    private final JButton nextButton = button("Next garden  →", true);
    private final ArrayDeque<GameSnapshot> undo = new ArrayDeque<>();
    private final Set<Cell> walls = new HashSet<>();

    private int levelIndex;
    private int unlocked = 1;
    private int turns;
    private int totalRuns;
    private boolean cleared;
    private Cell gardener;
    private Cell seed;
    private Cell water;
    private Gravity gravity;

    private OrbitOrchardApp(OrchardStore store, Map<Integer, Integer> bestMoves, int totalRuns) {
        this.store = store;
        this.bestMoves = bestMoves;
        this.totalRuns = totalRuns;
        unlocked = Math.max(1, Math.min(LEVELS.size(), bestMoves.keySet().stream().mapToInt(Integer::intValue).max().orElse(1) + 1));
        frame.setDefaultCloseOperation(JFrame.EXIT_ON_CLOSE);
        frame.setMinimumSize(new Dimension(1000, 720));
        frame.setSize(1120, 790);
        frame.setLocationRelativeTo(null);
        frame.setContentPane(buildScreen());
        loadLevel(0);
        installKeys();
    }

    public static void main(String[] args) {
        try { UIManager.setLookAndFeel(UIManager.getSystemLookAndFeelClassName()); }
        catch (Exception ignored) { }
        SwingUtilities.invokeLater(() -> {
            try {
                OrchardStore store = new OrchardStore();
                OrbitOrchardApp game = new OrbitOrchardApp(store, store.loadBestMoves(), store.totalRuns());
                game.frame.setVisible(true);
            } catch (Exception error) {
                error.printStackTrace();
                JOptionPane.showMessageDialog(null,
                    "Orbit Orchard could not open its local SQLite save file.\n\n" + error.getMessage(),
                    "Garden save unavailable", JOptionPane.ERROR_MESSAGE);
            }
        });
    }

    private JPanel buildScreen() {
        JPanel root = new JPanel(new BorderLayout(20, 17));
        root.setBackground(SPACE);
        root.setBorder(new EmptyBorder(24, 28, 20, 28));
        root.add(buildHeader(), BorderLayout.NORTH);
        root.add(buildBody(), BorderLayout.CENTER);
        root.add(buildFooter(), BorderLayout.SOUTH);
        return root;
    }

    private JPanel buildHeader() {
        JPanel header = new JPanel(new BorderLayout());
        header.setOpaque(false);
        JPanel words = new JPanel();
        words.setOpaque(false);
        words.setLayout(new BoxLayout(words, BoxLayout.Y_AXIS));
        JLabel eyebrow = label("O R B I T   O R C H A R D     /     A MOON GARDEN GAME", 10, MINT, Font.BOLD);
        JLabel title = label("Grow something where nothing grows.", 28, INK, Font.BOLD);
        JLabel sub = label("Guide seeds and rain through shifting gravity. Leave a little life behind.", 13, SOFT, Font.PLAIN);
        words.add(eyebrow);
        words.add(Box.createVerticalStrut(6));
        words.add(title);
        words.add(Box.createVerticalStrut(4));
        words.add(sub);
        header.add(words, BorderLayout.WEST);

        JPanel progress = new JPanel();
        progress.setOpaque(false);
        progress.setLayout(new BoxLayout(progress, BoxLayout.Y_AXIS));
        levelNo.setHorizontalAlignment(SwingConstants.RIGHT);
        progress.add(levelNo);
        JLabel save = label("✦  best turn count saved", 12, GOLD, Font.PLAIN);
        save.setHorizontalAlignment(SwingConstants.RIGHT);
        progress.add(Box.createVerticalStrut(7));
        progress.add(save);
        header.add(progress, BorderLayout.EAST);
        return header;
    }

    private JPanel buildBody() {
        JPanel body = new JPanel(new BorderLayout(18, 0));
        body.setOpaque(false);
        JPanel play = new JPanel(new BorderLayout(0, 10));
        play.setOpaque(false);
        play.add(buildLevelBar(), BorderLayout.NORTH);
        board.setPreferredSize(new Dimension(550, 550));
        play.add(board, BorderLayout.CENTER);
        body.add(play, BorderLayout.CENTER);
        body.add(buildSidebar(), BorderLayout.EAST);
        return body;
    }

    private JPanel buildLevelBar() {
        JPanel bar = new JPanel(new BorderLayout(10, 0));
        bar.setOpaque(false);
        JPanel text = new JPanel();
        text.setOpaque(false);
        text.setLayout(new BoxLayout(text, BoxLayout.Y_AXIS));
        levelName.setAlignmentX(Component.LEFT_ALIGNMENT);
        levelNote.setAlignmentX(Component.LEFT_ALIGNMENT);
        text.add(levelName);
        text.add(Box.createVerticalStrut(3));
        text.add(levelNote);
        bar.add(text, BorderLayout.WEST);

        JPanel pickerBox = new JPanel(new BorderLayout(0, 5));
        pickerBox.setOpaque(false);
        JLabel caption = label("GREENHOUSE LOG", 9, SOFT, Font.BOLD);
        caption.setHorizontalAlignment(SwingConstants.RIGHT);
        pickerBox.add(caption, BorderLayout.NORTH);
        for (int i = 0; i < LEVELS.size(); i++) levelPicker.addItem(String.format("%02d  ·  %s", i + 1, LEVELS.get(i).name()));
        levelPicker.setFont(new Font(Font.SANS_SERIF, Font.PLAIN, 12));
        levelPicker.setBackground(CARD);
        levelPicker.setForeground(INK);
        levelPicker.addActionListener(event -> {
            int chosen = levelPicker.getSelectedIndex();
            if (chosen >= 0 && chosen < unlocked && chosen != levelIndex) loadLevel(chosen);
            else if (chosen >= unlocked) levelPicker.setSelectedIndex(levelIndex);
        });
        pickerBox.add(levelPicker, BorderLayout.CENTER);
        bar.add(pickerBox, BorderLayout.EAST);
        return bar;
    }

    private JPanel buildSidebar() {
        JPanel sidebar = new JPanel();
        sidebar.setOpaque(false);
        sidebar.setPreferredSize(new Dimension(278, 0));
        sidebar.setLayout(new BoxLayout(sidebar, BoxLayout.Y_AXIS));

        JPanel goal = card();
        goal.add(label("GROW A BLOOM", 10, MINT, Font.BOLD));
        goal.add(Box.createVerticalStrut(9));
        soilValue.setAlignmentX(Component.LEFT_ALIGNMENT);
        goal.add(soilValue);
        goal.add(Box.createVerticalStrut(12));
        goal.add(label("CURRENT GRAVITY", 9, SOFT, Font.BOLD));
        gravityValue.setAlignmentX(Component.LEFT_ALIGNMENT);
        goal.add(gravityValue);
        sidebar.add(goal);
        sidebar.add(Box.createVerticalStrut(11));

        JPanel stats = card();
        stats.add(label("THIS GARDEN", 10, MINT, Font.BOLD));
        stats.add(Box.createVerticalStrut(10));
        JPanel statrow = new JPanel(new BorderLayout());
        statrow.setOpaque(false);
        statrow.add(metric("TURNS", turnsValue), BorderLayout.WEST);
        statrow.add(metric("PERSONAL BEST", bestValue), BorderLayout.EAST);
        stats.add(statrow);
        stats.add(Box.createVerticalStrut(8));
        JLabel par = label("Fewer turns make a brighter bloom.", 11, SOFT, Font.PLAIN);
        par.setAlignmentX(Component.LEFT_ALIGNMENT);
        stats.add(par);
        sidebar.add(stats);
        sidebar.add(Box.createVerticalStrut(11));

        JPanel actions = card();
        statusValue.setAlignmentX(Component.LEFT_ALIGNMENT);
        statusValue.setVerticalAlignment(SwingConstants.TOP);
        actions.add(statusValue);
        actions.add(Box.createVerticalStrut(10));
        rotateLeft.setAlignmentX(Component.LEFT_ALIGNMENT);
        rotateLeft.addActionListener(event -> rotateGravity(false));
        actions.add(rotateLeft);
        actions.add(Box.createVerticalStrut(7));
        rotateRight.setAlignmentX(Component.LEFT_ALIGNMENT);
        rotateRight.addActionListener(event -> rotateGravity(true));
        actions.add(rotateRight);
        actions.add(Box.createVerticalStrut(7));
        undoButton.setAlignmentX(Component.LEFT_ALIGNMENT);
        undoButton.setEnabled(false);
        undoButton.addActionListener(event -> undoTurn());
        actions.add(undoButton);
        actions.add(Box.createVerticalStrut(7));
        nextButton.setAlignmentX(Component.LEFT_ALIGNMENT);
        nextButton.setEnabled(false);
        nextButton.addActionListener(event -> {
            if (levelIndex + 1 < unlocked) loadLevel(levelIndex + 1);
        });
        actions.add(nextButton);
        sidebar.add(actions);
        sidebar.add(Box.createVerticalStrut(11));

        JPanel record = card();
        record.add(label("GARDEN JOURNAL", 10, MINT, Font.BOLD));
        record.add(Box.createVerticalStrut(8));
        campaignValue.setAlignmentX(Component.LEFT_ALIGNMENT);
        record.add(campaignValue);
        record.add(Box.createVerticalStrut(6));
        JLabel stored = label("Progress lives in a SQLite file on this computer.", 11, SOFT, Font.PLAIN);
        stored.setAlignmentX(Component.LEFT_ALIGNMENT);
        record.add(stored);
        sidebar.add(record);
        return sidebar;
    }

    private JPanel buildFooter() {
        JPanel footer = new JPanel(new BorderLayout());
        footer.setOpaque(false);
        footer.add(label("ARROWS / WASD MOVE     Q / E TURN GRAVITY     U UNDO", 10, SOFT, Font.BOLD), BorderLayout.WEST);
        JButton restart = button("Reset garden", false);
        restart.addActionListener(event -> resetLevel());
        footer.add(restart, BorderLayout.EAST);
        return footer;
    }

    private void installKeys() {
        bind(KeyEvent.VK_UP, "up", () -> move(-1, 0));
        bind(KeyEvent.VK_W, "w", () -> move(-1, 0));
        bind(KeyEvent.VK_DOWN, "down", () -> move(1, 0));
        bind(KeyEvent.VK_S, "s", () -> move(1, 0));
        bind(KeyEvent.VK_LEFT, "left", () -> move(0, -1));
        bind(KeyEvent.VK_A, "a", () -> move(0, -1));
        bind(KeyEvent.VK_RIGHT, "right", () -> move(0, 1));
        bind(KeyEvent.VK_D, "d", () -> move(0, 1));
        bind(KeyEvent.VK_Q, "q", () -> rotateGravity(false));
        bind(KeyEvent.VK_E, "e", () -> rotateGravity(true));
        bind(KeyEvent.VK_U, "undo", this::undoTurn);
    }

    private void bind(int key, String name, Runnable action) {
        board.getInputMap(JPanel.WHEN_IN_FOCUSED_WINDOW).put(javax.swing.KeyStroke.getKeyStroke(key, 0), name);
        board.getActionMap().put(name, new javax.swing.AbstractAction() {
            @Override public void actionPerformed(java.awt.event.ActionEvent event) { action.run(); }
        });
    }

    private void loadLevel(int index) {
        if (index < 0 || index >= unlocked) return;
        levelIndex = index;
        OrchardLevel level = LEVELS.get(index);
        gardener = level.gardener();
        seed = level.seed();
        water = level.water();
        gravity = level.gravity();
        walls.clear();
        for (int i = 0; i < SIZE; i++) {
            walls.add(new Cell(0, i)); walls.add(new Cell(SIZE - 1, i));
            walls.add(new Cell(i, 0)); walls.add(new Cell(i, SIZE - 1));
        }
        walls.addAll(level.rocks());
        turns = 0;
        cleared = false;
        undo.clear();
        levelNo.setText(String.format("GARDEN %02d / %02d", index + 1, LEVELS.size()));
        levelName.setText(level.name());
        levelNote.setText(level.note());
        turnsValue.setText("0");
        bestValue.setText(bestMoves.containsKey(index + 1) ? bestMoves.get(index + 1) + " turns" : "—");
        gravityValue.setText(gravity.arrow + "  " + gravity.name());
        statusValue.setText("Move the gardener. Loose things slide with gravity after each turn.");
        nextButton.setEnabled(false);
        undoButton.setEnabled(false);
        levelPicker.setSelectedIndex(index);
        board.requestFocusInWindow();
        board.repaint();
    }

    private void move(int dr, int dc) {
        if (cleared) return;
        Cell target = gardener.step(dr, dc);
        if (!inside(target) || walls.contains(target)) return;
        boolean pushesSeed = seed.equals(target);
        boolean pushesWater = water.equals(target);
        if (pushesSeed || pushesWater) {
            Cell beyond = target.step(dr, dc);
            if (!inside(beyond) || walls.contains(beyond) || beyond.equals(gardener)
                || beyond.equals(seed) || beyond.equals(water)) return;
        }
        beginTurn();
        if (pushesSeed) seed = target.step(dr, dc);
        if (pushesWater) water = target.step(dr, dc);
        gardener = target;
        finishTurn("The moon tugged the loose seed and rain.");
    }

    private void rotateGravity(boolean clockwise) {
        if (cleared) return;
        beginTurn();
        gravity = clockwise ? gravity.clockwise() : gravity.counterClockwise();
        gravityValue.setText(gravity.arrow + "  " + gravity.name());
        finishTurn("Gravity turned. The seed and raindrop found their balance.");
    }

    private void beginTurn() {
        undo.push(new GameSnapshot(gardener, seed, water, gravity, turns));
    }

    private void finishTurn(String message) {
        turns++;
        settleResources();
        turnsValue.setText(Integer.toString(turns));
        undoButton.setEnabled(!undo.isEmpty());
        statusValue.setText(message);
        board.repaint();
        if (seed.equals(currentLevel().bloom()) && water.distanceTo(currentLevel().bloom()) == 1) clearLevel();
    }

    private void settleResources() {
        boolean moved;
        int guard = SIZE * SIZE;
        do {
            moved = false;
            List<Resource> resources = new ArrayList<>(List.of(
                new Resource(true, seed), new Resource(false, water)));
            Comparator<Resource> frontFirst = Comparator.comparingInt(resource ->
                -(resource.cell().row() * gravity.dr + resource.cell().col() * gravity.dc));
            resources.sort(frontFirst);
            for (Resource resource : resources) {
                Cell current = resource.seed() ? seed : water;
                Cell next = current.step(gravity);
                if (inside(next) && !walls.contains(next) && !next.equals(gardener)
                    && !(resource.seed() ? next.equals(water) : next.equals(seed))) {
                    if (resource.seed()) seed = next; else water = next;
                    moved = true;
                }
            }
        } while (moved && --guard > 0);
    }

    private void undoTurn() {
        if (undo.isEmpty() || cleared) return;
        GameSnapshot previous = undo.pop();
        gardener = previous.gardener();
        seed = previous.seed();
        water = previous.water();
        gravity = previous.gravity();
        turns = previous.turns();
        turnsValue.setText(Integer.toString(turns));
        gravityValue.setText(gravity.arrow + "  " + gravity.name());
        undoButton.setEnabled(!undo.isEmpty());
        statusValue.setText("One turn rewound. Try another way.");
        board.repaint();
    }

    private void resetLevel() {
        if (turns > 0) {
            try { store.recordRun(levelIndex + 1, turns, false); totalRuns++; campaignValue.setText(totalRuns + " garden runs saved"); }
            catch (SQLException error) { statusValue.setText("Could not save reset: " + error.getMessage()); }
        }
        loadLevel(levelIndex);
    }

    private void clearLevel() {
        cleared = true;
        statusValue.setText("A moon flower! The seed found soil and water. Nice work.");
        nextButton.setEnabled(levelIndex + 1 < LEVELS.size());
        try {
            store.recordRun(levelIndex + 1, turns, true);
            totalRuns++;
            campaignValue.setText(totalRuns + " garden runs saved");
            unlocked = Math.min(LEVELS.size(), Math.max(unlocked, levelIndex + 2));
            Map<Integer, Integer> stored = store.loadBestMoves();
            bestMoves.putAll(stored);
            bestValue.setText(bestMoves.get(levelIndex + 1) + " turns");
        } catch (SQLException error) {
            statusValue.setText("Bloom grown, but the SQLite save failed: " + error.getMessage());
        }
        levelPicker.repaint();
        board.repaint();
    }

    private OrchardLevel currentLevel() { return LEVELS.get(levelIndex); }
    private boolean inside(Cell cell) { return cell.row() >= 0 && cell.row() < SIZE && cell.col() >= 0 && cell.col() < SIZE; }

    private static JPanel card() {
        JPanel card = new JPanel();
        card.setLayout(new BoxLayout(card, BoxLayout.Y_AXIS));
        card.setOpaque(true);
        card.setBackground(CARD);
        card.setBorder(BorderFactory.createCompoundBorder(
            BorderFactory.createLineBorder(new Color(49, 65, 83), 1, true),
            new EmptyBorder(14, 15, 14, 15)));
        card.setAlignmentX(Component.LEFT_ALIGNMENT);
        return card;
    }

    private static JPanel metric(String title, JLabel value) {
        JPanel panel = new JPanel();
        panel.setOpaque(false);
        panel.setLayout(new BoxLayout(panel, BoxLayout.Y_AXIS));
        JLabel caption = label(title, 9, SOFT, Font.BOLD);
        caption.setAlignmentX(Component.LEFT_ALIGNMENT);
        value.setAlignmentX(Component.LEFT_ALIGNMENT);
        panel.add(caption);
        panel.add(Box.createVerticalStrut(4));
        panel.add(value);
        return panel;
    }

    private static JLabel label(String text, int size, Color color, int style) {
        JLabel label = new JLabel(text);
        label.setFont(new Font(Font.SANS_SERIF, style, size));
        label.setForeground(color);
        return label;
    }

    private static JButton button(String text, boolean primary) {
        JButton button = new JButton(text);
        button.setFont(new Font(Font.SANS_SERIF, Font.BOLD, primary ? 13 : 11));
        button.setForeground(primary ? SPACE : INK);
        button.setBackground(primary ? MINT : CARD2);
        button.setFocusPainted(false);
        button.setBorder(BorderFactory.createCompoundBorder(
            BorderFactory.createLineBorder(primary ? MINT : new Color(57, 75, 95), 1, true),
            new EmptyBorder(9, 11, 9, 11)));
        button.setMaximumSize(new Dimension(Integer.MAX_VALUE, 42));
        button.setCursor(java.awt.Cursor.getPredefinedCursor(java.awt.Cursor.HAND_CURSOR));
        return button;
    }

    private record Resource(boolean seed, Cell cell) { }
    private record GameSnapshot(Cell gardener, Cell seed, Cell water, Gravity gravity, int turns) { }

    private final class Board extends JPanel {
        private int cellSize;
        private int left;
        private int top;

        Board() {
            setOpaque(true);
            setBackground(new Color(19, 29, 42));
            setBorder(BorderFactory.createLineBorder(new Color(48, 67, 82), 1, true));
            setFocusable(true);
            addMouseListener(new MouseAdapter() {
                @Override public void mousePressed(MouseEvent event) { requestFocusInWindow(); }
            });
        }

        @Override protected void paintComponent(Graphics graphics) {
            super.paintComponent(graphics);
            Graphics2D g = (Graphics2D) graphics.create();
            g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
            cellSize = Math.min((getWidth() - 34) / SIZE, (getHeight() - 34) / SIZE);
            left = (getWidth() - cellSize * SIZE) / 2;
            top = (getHeight() - cellSize * SIZE) / 2;
            OrchardLevel level = currentLevel();
            for (int row = 0; row < SIZE; row++) {
                for (int col = 0; col < SIZE; col++) {
                    Cell at = new Cell(row, col);
                    int x = left + col * cellSize + 3;
                    int y = top + row * cellSize + 3;
                    int d = cellSize - 6;
                    if (walls.contains(at)) {
                        drawRock(g, x, y, d);
                    } else {
                        g.setColor((row + col) % 2 == 0 ? new Color(31, 47, 62) : new Color(28, 42, 57));
                        g.fillRoundRect(x, y, d, d, 13, 13);
                        g.setColor(new Color(53, 71, 84));
                        g.setStroke(new BasicStroke(1f));
                        g.drawRoundRect(x, y, d, d, 13, 13);
                        if (at.equals(level.bloom())) drawPlanter(g, x, y, d);
                    }
                    if (at.equals(seed)) drawSeed(g, x, y, d);
                    if (at.equals(water)) drawWater(g, x, y, d);
                    if (at.equals(gardener)) drawGardener(g, x, y, d);
                }
            }
            g.dispose();
        }

        private void drawRock(Graphics2D g, int x, int y, int d) {
            g.setColor(new Color(60, 68, 79));
            g.fillRoundRect(x, y, d, d, 13, 13);
            g.setColor(new Color(91, 105, 117));
            g.setStroke(new BasicStroke(2));
            g.drawRoundRect(x + 7, y + 7, d - 14, d - 14, 10, 10);
            g.fillOval(x + d / 3, y + d / 3, d / 4, d / 4);
        }

        private void drawPlanter(Graphics2D g, int x, int y, int d) {
            g.setColor(new Color(120, 164, 119, 65));
            g.fillOval(x + d / 8, y + d / 8, d * 3 / 4, d * 3 / 4);
            g.setColor(new Color(132, 101, 74));
            g.fillRoundRect(x + d / 4, y + d / 2, d / 2, d / 4, 8, 8);
            g.setColor(new Color(161, 127, 90));
            g.drawLine(x + d / 4, y + d / 2, x + d * 3 / 4, y + d / 2);
            g.setColor(MINT);
            g.setStroke(new BasicStroke(3, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));
            g.drawLine(x + d / 2, y + d / 2, x + d / 2, y + d / 3);
            g.fillOval(x + d / 2, y + d / 3, d / 5, d / 9);
            g.fillOval(x + d / 2 - d / 5, y + d * 3 / 8, d / 5, d / 9);
        }

        private void drawSeed(Graphics2D g, int x, int y, int d) {
            int size = d / 2;
            int cx = x + d / 2;
            int cy = y + d / 2;
            g.setColor(new Color(247, 213, 139, 52));
            g.fillOval(cx - size / 2 - 5, cy - size / 2 - 5, size + 10, size + 10);
            g.setColor(GOLD);
            g.fillOval(cx - size / 2, cy - size / 2, size, size);
            g.setColor(new Color(123, 93, 51));
            g.drawLine(cx, cy + size / 5, cx + size / 6, cy - size / 5);
        }

        private void drawWater(Graphics2D g, int x, int y, int d) {
            int cx = x + d / 2;
            int cy = y + d / 2;
            int r = d / 4;
            g.setColor(new Color(100, 204, 238, 55));
            g.fillOval(cx - r - 5, cy - r - 5, 2 * r + 10, 2 * r + 10);
            g.setColor(AQUA);
            g.fillOval(cx - r, cy - r, 2 * r, 2 * r);
            g.setColor(new Color(231, 251, 255));
            g.fillOval(cx - r / 2, cy - r / 2, Math.max(3, r / 3), Math.max(3, r / 3));
        }

        private void drawGardener(Graphics2D g, int x, int y, int d) {
            int cx = x + d / 2;
            int cy = y + d / 2;
            int r = d / 3;
            g.setColor(new Color(157, 232, 181, 42));
            g.fillOval(cx - r - 5, cy - r - 5, 2 * r + 10, 2 * r + 10);
            g.setColor(MINT);
            g.fillRoundRect(cx - r, cy - r, 2 * r, 2 * r, r, r);
            g.setColor(new Color(27, 67, 65));
            g.fillOval(cx - r / 2, cy - r / 4, Math.max(4, r / 4), Math.max(4, r / 4));
            g.fillOval(cx + r / 4, cy - r / 4, Math.max(4, r / 4), Math.max(4, r / 4));
        }
    }
}

