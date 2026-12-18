package com.minecwork.holidayboard.board;

import com.minecwork.holidayboard.HolidayBoardPlugin;
import com.minecwork.holidayboard.config.Settings;
import com.minecwork.holidayboard.render.Placeholders;
import com.minecwork.holidayboard.render.PlaceholderService;
import com.minecwork.holidayboard.render.Template;
import com.minecwork.holidayboard.util.Text;
import net.kyori.adventure.text.Component;
import org.bukkit.Bukkit;
import org.bukkit.entity.Player;
import org.bukkit.scheduler.BukkitTask;
import org.bukkit.scoreboard.Criteria;
import org.bukkit.scoreboard.DisplaySlot;
import org.bukkit.scoreboard.Objective;
import org.bukkit.scoreboard.Scoreboard;
import org.bukkit.scoreboard.Team;

import java.time.LocalDate;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/**
 * Owns the sidebar and the tab header/footer.
 *
 * <p>Each player gets their own {@link Scoreboard} because both the ping and the permission
 * filtered lines are per player.
 */
public final class BoardManager {

    /** Objective name; short and unlikely to clash. */
    private static final String OBJECTIVE = "hb_board";
    /** Team names owned by this plugin, one per sidebar line. */
    private static final String TEAM_PREFIX = "hb_l";

    private final HolidayBoardPlugin plugin;
    private final BoardStorage storage;
    private final PlaceholderService placeholders;

    private final Map<UUID, LineBoard> boards = new HashMap<>();
    private final Map<UUID, String> lastHeader = new HashMap<>();
    private final Map<UUID, String> lastFooter = new HashMap<>();

    private BukkitTask boardTask;
    private BukkitTask headerTask;
    private LocalDate currentDay;

    public BoardManager(HolidayBoardPlugin plugin, BoardStorage storage, PlaceholderService placeholders) {
        this.plugin = plugin;
        this.storage = storage;
        this.placeholders = placeholders;
        this.currentDay = LocalDate.now(plugin.settings().zoneId());
    }

    // ------------------------------------------------------------------ lifecycle

    /** Starts or restarts both timers. Called on enable and after every reload. */
    public void start() {
        stop();
        Settings settings = plugin.settings();
        boardTask = Bukkit.getScheduler().runTaskTimer(plugin, this::tickBoard,
                settings.updateIntervalTicks(), settings.updateIntervalTicks());
        if (settings.headerFooterEnabled()) {
            headerTask = Bukkit.getScheduler().runTaskTimer(plugin, this::tickHeader,
                    settings.headerUpdateIntervalTicks(), settings.headerUpdateIntervalTicks());
        }
        for (Player player : Bukkit.getOnlinePlayers()) {
            repaint(player);
        }
    }

    public void stop() {
        if (boardTask != null) {
            boardTask.cancel();
            boardTask = null;
        }
        if (headerTask != null) {
            headerTask.cancel();
            headerTask = null;
        }
    }

    /** Detaches the board from every player and forgets all cached render state. */
    public void shutdownAll() {
        for (Player player : Bukkit.getOnlinePlayers()) {
            player.setScoreboard(Bukkit.getScoreboardManager().getMainScoreboard());
            player.sendPlayerListHeaderAndFooter(Component.empty(), Component.empty());
        }
        boards.clear();
        lastHeader.clear();
        lastFooter.clear();
    }

    /** Detaches every board, used on disable so a restart never leaves a stale sidebar. */
    public void shutdown() {
        stop();
        shutdownAll();
    }

    private void tickBoard() {
        rolloverIfNeeded();
        for (Player player : Bukkit.getOnlinePlayers()) {
            repaint(player);
        }
    }

    private void tickHeader() {
        if (!plugin.settings().headerFooterEnabled()) {
            return;
        }
        for (Player player : Bukkit.getOnlinePlayers()) {
            sendHeaderFooter(player);
        }
    }

    /** Recomputes the holiday cache when the date flips over, including across midnight. */
    private void rolloverIfNeeded() {
        LocalDate today = LocalDate.now(plugin.settings().zoneId());
        if (!today.equals(currentDay)) {
            currentDay = today;
            placeholders.invalidateHoliday();
        }
    }

    // ------------------------------------------------------------------ state

    /** True when this player should see the board right now. */
    public boolean isVisible(Player player) {
        if (!storage.isGloballyEnabled()) {
            return false;
        }
        if (!player.hasPermission(HolidayBoardPlugin.PERMISSION_SEE)) {
            return false;
        }
        return storage.isEnabledFor(player.getUniqueId(), plugin.settings().defaultOn());
    }

    /**
     * Flips the board for one player and remembers the choice.
     *
     * @return the state after the toggle
     */
    public boolean toggle(Player player) {
        boolean next = !isVisible(player);
        storage.setEnabledFor(player.getUniqueId(), next);
        if (plugin.settings().rememberToggle()) {
            storage.save();
        }
        if (next) {
            repaint(player);
        } else {
            detach(player);
        }
        return next;
    }

    /** Forces a player back to the default state and forgets their choice. */
    public void reset(Player player) {
        storage.forget(player.getUniqueId());
        storage.save();
        repaint(player);
    }

    /** Applies the current state to every online player, used after a global switch. */
    public void refreshAll() {
        for (Player player : Bukkit.getOnlinePlayers()) {
            repaint(player);
        }
    }

    // ------------------------------------------------------------------ rendering

    /** Rebuilds and pushes the sidebar for one player. */
    public void repaint(Player player) {
        if (!player.isOnline()) {
            return;
        }
        if (!isVisible(player)) {
            detach(player);
            return;
        }
        Settings settings = plugin.settings();
        UUID id = player.getUniqueId();
        LineBoard board = boards.get(id);
        if (board == null) {
            board = new LineBoard(plugin, Bukkit.getScoreboardManager().getNewScoreboard());
            boards.put(id, board);
        }
        if (player.getScoreboard() != board.scoreboard()) {
            player.setScoreboard(board.scoreboard());
        }
        board.apply(player, Text.color(renderTitle(player)), renderLines(player, settings));
    }

    private String renderTitle(Player player) {
        Settings settings = plugin.settings();
        if (!settings.playerSpecificTitle()) {
            return settings.title();
        }
        return Template.of(settings.title()).render(placeholders.forPlayer(player));
    }

    /** Renders the configured lines, dropping blank ones and any the player may not see. */
    private List<String> renderLines(Player player, Settings settings) {
        Placeholders values = placeholders.forPlayer(player);
        List<String> out = new ArrayList<>();
        for (Settings.Line line : settings.lines()) {
            if (out.size() >= settings.maxLines()) {
                break;
            }
            String permission = line.permission();
            if (!permission.isEmpty() && !player.hasPermission(permission)) {
                continue;
            }
            String rendered = Text.color(line.template().render(values));
            if (rendered.isEmpty()) {
                continue;
            }
            out.add(rendered);
        }
        return out;
    }

    private void detach(Player player) {
        UUID id = player.getUniqueId();
        LineBoard board = boards.remove(id);
        if (board != null) {
            player.setScoreboard(Bukkit.getScoreboardManager().getMainScoreboard());
        }
        lastHeader.remove(id);
        lastFooter.remove(id);
    }

    // ------------------------------------------------------------------ header / footer

    private void sendHeaderFooter(Player player) {
        if (!isVisible(player)) {
            return;
        }
        UUID id = player.getUniqueId();
        Placeholders values = placeholders.forPlayer(player);
        Settings settings = plugin.settings();
        String header = Text.color(Template.of(settings.header()).render(values));
        String footer = Text.color(Template.of(settings.footer()).render(values));
        if (header.equals(lastHeader.get(id)) && footer.equals(lastFooter.get(id))) {
            return;
        }
        player.sendPlayerListHeaderAndFooter(Text.component(header), Text.component(footer));
        lastHeader.put(id, header);
        lastFooter.put(id, footer);
    }

    /**
     * One player's sidebar.
     *
     * <p>Lines are carried by team prefixes rather than by the entry name. The client renders only
     * sixteen characters of an entry name and drops the rest of the line with it, which is what
     * turned {@code 2026-10-07} into {@code 2026-10-} and {@code 🇨🇳 国庆节} into {@code CN 国}.
     * A team prefix has room for the whole line, so the text is handed to the client intact.
     */
    private static final class LineBoard {

        private final HolidayBoardPlugin plugin;
        private final Scoreboard scoreboard;
        private Objective objective;
        private String title;
        /** The entry currently assigned to each line, kept so it can be released again. */
        private String[] entries = new String[0];
        private String[] texts = new String[0];

        LineBoard(HolidayBoardPlugin plugin, Scoreboard scoreboard) {
            this.plugin = plugin;
            this.scoreboard = scoreboard;
        }

        Scoreboard scoreboard() {
            return scoreboard;
        }

        void apply(Player player, String wantedTitle, List<String> lines) {
            String heading = clean(wantedTitle);
            if (objective == null) {
                objective = scoreboard.registerNewObjective(OBJECTIVE, Criteria.DUMMY, Text.component(heading));
                objective.setDisplaySlot(DisplaySlot.SIDEBAR);
                title = heading;
            } else if (!heading.equals(title)) {
                objective.displayName(Text.component(heading));
                title = heading;
            }

            int count = Math.min(lines.size(), plugin.settings().maxLines());
            if (count != texts.length) {
                // Line count changed: release the old rows and resize.
                releaseFrom(count);
                String[] grownTexts = new String[count];
                String[] grownEntries = new String[count];
                System.arraycopy(texts, 0, grownTexts, 0, Math.min(texts.length, count));
                System.arraycopy(entries, 0, grownEntries, 0, Math.min(entries.length, count));
                texts = grownTexts;
                entries = grownEntries;
            }
            for (int i = 0; i < count; i++) {
                String text = clean(lines.get(i));
                if (text.equals(texts[i])) {
                    continue;
                }
                applyLine(i, text, count);
                texts[i] = text;
            }
            if (plugin.settings().debug()) {
                plugin.getLogger().info("[debug] " + player.getName() + " sidebar rows=" + count);
            }
        }

        private void applyLine(int index, String text, int count) {
            Team team = team(index);
            String entry = SidebarText.entryMarker(index);
            if (entries[index] != null && !entries[index].equals(entry)) {
                team.removeEntry(entries[index]);
            }
            team.setPrefix(text);
            team.addEntry(entry);
            entries[index] = entry;
            objective.getScore(entry).setScore(count - index);
        }

        /** Releases every row at or beyond {@code from}, and unregisters their teams. */
        private void releaseFrom(int from) {
            for (int i = from; i < entries.length; i++) {
                if (entries[i] == null) {
                    continue;
                }
                scoreboard.resetScores(entries[i]);
                Team team = scoreboard.getTeam(TEAM_PREFIX + i);
                if (team != null) {
                    team.unregister();
                }
            }
        }

        /**
         * Team names are derived from the line index only, so a fresh board never collides with a
         * name this plugin has used before.
         */
        private Team team(int index) {
            String name = TEAM_PREFIX + index;
            Team team = scoreboard.getTeam(name);
            if (team == null) {
                team = scoreboard.registerNewTeam(name);
            }
            return team;
        }

        /** Keeps a line inside the prefix budget and free of a trailing lone section sign. */
        private static String clean(String text) {
            return SidebarText.cleanPrefix(text);
        }
    }
}
