package com.minecwork.holidayboard.command;

import com.minecwork.holidayboard.HolidayBoardPlugin;
import com.minecwork.holidayboard.holiday.HolidaySpec;
import com.minecwork.holidayboard.holiday.HolidayView;
import com.minecwork.holidayboard.render.PlaceholderService;
import com.minecwork.holidayboard.util.Text;
import com.minecwork.holidayboard.util.TimeUtil;
import org.bukkit.Bukkit;
import org.bukkit.command.Command;
import org.bukkit.command.CommandExecutor;
import org.bukkit.command.CommandSender;
import org.bukkit.command.TabCompleter;
import org.bukkit.entity.Player;
import org.jetbrains.annotations.NotNull;

import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/**
 * {@code /holidayboard} - player toggles plus the admin controls.
 *
 * <p>Permission layout: {@code holidayboard.use} may toggle their own board,
 * {@code holidayboard.admin} may control others, switch the board globally and reload.
 */
public final class BoardCommand implements CommandExecutor, TabCompleter {

    private static final List<String> SUBCOMMANDS = List.of(
            "toggle", "on", "off", "status", "reload", "holiday", "placeholders", "skin", "info", "help");

    private final HolidayBoardPlugin plugin;

    public BoardCommand(HolidayBoardPlugin plugin) {
        this.plugin = plugin;
    }

    @Override
    public boolean onCommand(@NotNull CommandSender sender, @NotNull Command command,
                             @NotNull String label, @NotNull String[] args) {
        String sub = args.length == 0 ? "help" : args[0].toLowerCase(Locale.ROOT);
        switch (sub) {
            case "toggle", "t" -> toggle(sender, args);
            case "on", "enable" -> set(sender, args, true);
            case "off", "disable" -> set(sender, args, false);
            case "status", "st" -> status(sender, args);
            case "reload", "rl" -> reload(sender);
            case "holiday", "holidays", "festival" -> holiday(sender);
            case "placeholders", "ph", "vars" -> placeholders(sender);
            case "skin", "skins", "avatar" -> skin(sender, args);
            case "info" -> info(sender);
            default -> help(sender);
        }
        return true;
    }

    // ------------------------------------------------------------------ skins

    /**
     * Re-resolves real skins for the tab list.
     *
     * <p>Useful for diagnosis: the reply names the provider that answered, so a failure can be told
     * apart from "this name has no premium account".
     */
    private void skin(CommandSender sender, String[] args) {
        if (!sender.hasPermission(HolidayBoardPlugin.PERMISSION_ADMIN)) {
            noPermission(sender);
            return;
        }
        com.minecwork.holidayboard.skin.SkinApplier applier = plugin.skinApplier();
        com.minecwork.holidayboard.skin.SkinCache cache = plugin.skinCache();
        if (applier == null || cache == null) {
            sender.sendMessage(Text.component(PLAIN + "&c皮肤模块尚未初始化。"));
            return;
        }
        sender.sendMessage(Text.component(PLAIN + "&6===== 真实头像 ====="));
        sender.sendMessage(Text.component(PLAIN + "&7开关: " + (applier.enabled() ? "&a开启" : "&c关闭")
                + " &7| 服务端正版模式: " + (Bukkit.getOnlineMode() ? "&a是" : "&7否")
                + " &7| 缓存: &f" + cache.size() + " &7条"));
        sender.sendMessage(Text.component(PLAIN + "&7查询源: &f" + String.join(", ", applier.providers())));

        // No player argument: act on everyone online.
        if (args.length <= 1) {
            if (Bukkit.getOnlinePlayers().isEmpty()) {
                sender.sendMessage(Text.component(PLAIN + "&7当前没有在线玩家。"));
                return;
            }
            sender.sendMessage(Text.component(PLAIN + "&7正在为 " + Bukkit.getOnlinePlayers().size()
                    + " 名在线玩家查询皮肤……"));
            for (Player online : Bukkit.getOnlinePlayers()) {
                plugin.skinListener().start(online);
            }
            return;
        }

        Player target = Bukkit.getPlayerExact(args[1]);
        if (target == null) {
            msg(sender, "player-not-found", "&c找不到玩家 %s。");
            return;
        }
        boolean refresh = args.length > 2 && args[2].equalsIgnoreCase("refresh");
        if (refresh) {
            boolean removed = cache.forget(target.getName());
            cache.save();
            sender.sendMessage(Text.component(PLAIN + "&7已清除 &f" + target.getName()
                    + " &7的缓存(" + (removed ? "有记录" : "无记录") + "),重新查询中……"));
        }
        applier.resolve(target, result -> sender.sendMessage(Text.component(PLAIN + "&7结果: &f"
                + target.getName() + " &7-> " + result.describe())));
    }

    /** Plain prefix used by the diagnostic output so colour codes stay predictable. */
    private static final String PLAIN = "\u00a76[HolidayBoard]\u00a7r ";

    // ------------------------------------------------------------------ player commands

    private void toggle(CommandSender sender, String[] args) {
        if (!sender.hasPermission(HolidayBoardPlugin.PERMISSION_USE)) {
            noPermission(sender);
            return;
        }
        Player target = resolveTarget(sender, args, 1);
        if (target == null) {
            return;
        }
        boolean state = plugin.boardManager().toggle(target);
        if (!plugin.storage().isGloballyEnabled()) {
            msg(sender, "global-off", "&7计分板当前已被管理员全局关闭。");
            return;
        }
        if (!target.hasPermission(HolidayBoardPlugin.PERMISSION_SEE)) {
            msg(sender, "no-see", "&c该玩家没有 " + HolidayBoardPlugin.PERMISSION_SEE + " 权限。");
            return;
        }
        String key = state ? "toggle-on" : "toggle-off";
        String fallback = state ? "&a计分板已开启。" : "&7计分板已关闭。";
        String text = plugin.settings().message(key, fallback);
        if (!target.equals(sender)) {
            sender.sendMessage(Text.component(plugin.settings().message("prefix", "")
                    + String.format("&f%s &7-> ", target.getName()) + text));
        }
        target.sendMessage(Text.component(plugin.settings().message("prefix", "") + text));
    }

    private void set(CommandSender sender, String[] args, boolean state) {
        if (!sender.hasPermission(HolidayBoardPlugin.PERMISSION_USE)) {
            noPermission(sender);
            return;
        }
        if (args.length > 1 && !sender.hasPermission(HolidayBoardPlugin.PERMISSION_ADMIN)) {
            noPermission(sender);
            return;
        }
        Player target = resolveTarget(sender, args, 1);
        if (target == null) {
            return;
        }
        boolean currently = plugin.boardManager().isVisible(target);
        if (currently != state) {
            plugin.boardManager().toggle(target);
        }
        String text = plugin.settings().message(state ? "toggle-on" : "toggle-off",
                state ? "&a计分板已开启。" : "&7计分板已关闭。");
        target.sendMessage(Text.component(plugin.settings().message("prefix", "") + text));
        if (!target.equals(sender)) {
            sender.sendMessage(Text.component(plugin.settings().message("prefix", "")
                    + String.format("&f%s &7-> ", target.getName()) + text));
        }
    }

    // ------------------------------------------------------------------ status

    private void status(CommandSender sender, String[] args) {
        if (!sender.hasPermission(HolidayBoardPlugin.PERMISSION_ADMIN)) {
            // A plain player may still ask about themselves.
            if (sender instanceof Player player && args.length <= 1) {
                boolean visible = plugin.boardManager().isVisible(player);
                sender.sendMessage(Text.component(plugin.settings().message("prefix", "")
                        + "&7你的计分板: " + (visible
                        ? plugin.settings().message("status-on", "&a已开启")
                        : plugin.settings().message("status-off", "&7已关闭"))));
                return;
            }
            noPermission(sender);
            return;
        }
        sender.sendMessage(Text.component("&6===== HolidayBoard 状态 ====="));
        sender.sendMessage(Text.component("&7全局开关: " + (plugin.storage().isGloballyEnabled()
                ? "&a开启" : "&c关闭")));
        sender.sendMessage(Text.component("&7存储: &f" + plugin.storage().describe()));
        sender.sendMessage(Text.component("&7刷新间隔: &f" + plugin.settings().updateIntervalTicks() + " tick"
                + " &7| 时区: &f" + plugin.settings().zoneId().getId()));
        sender.sendMessage(Text.component("&7已启用节日: &f" + enabledHolidayCount() + " &7个"));
        if (args.length > 1 && args[1].equalsIgnoreCase("all")) {
            plugin.storage().snapshot().forEach((id, state) -> {
                String name = Bukkit.getOfflinePlayer(id).getName();
                sender.sendMessage(Text.component("&8 - &f" + (name == null ? id : name)
                        + " &7: " + (state ? "&a开" : "&c关")));
            });
        } else {
            sender.sendMessage(Text.component("&8使用 &f/holidayboard status all &8查看每个人的记录"));
        }
    }

    private int enabledHolidayCount() {
        int count = 0;
        for (HolidaySpec spec : plugin.settings().holidays()) {
            if (spec.isEnabled()) {
                count++;
            }
        }
        return count;
    }

    // ------------------------------------------------------------------ admin commands

    private void reload(CommandSender sender) {
        if (!sender.hasPermission(HolidayBoardPlugin.PERMISSION_ADMIN)) {
            noPermission(sender);
            return;
        }
        plugin.reloadEverything();
        msg(sender, "reloaded", "&a配置已重新加载。");
    }

    private void holiday(CommandSender sender) {
        if (!sender.hasPermission(HolidayBoardPlugin.PERMISSION_ADMIN)) {
            noPermission(sender);
            return;
        }
        PlaceholderService service = plugin.placeholders();
        LocalDate today = LocalDate.now(plugin.settings().zoneId());
        HolidayView nearest = service.nearestHoliday(today);
        sender.sendMessage(Text.component("&6===== 节假日 (" + today + " " + TimeUtil.weekday(today) + ") ====="));
        if (nearest == null) {
            sender.sendMessage(Text.component("&7" + plugin.settings().message("holiday-none", "暂无节假日")));
        } else {
            sender.sendMessage(Text.component("&7最近: " + Text.strip(service.holidayText(nearest))));
        }
        for (String row : service.holidaySummary(today)) {
            sender.sendMessage(Text.component("&8 - &f" + row));
        }
    }

    private void placeholders(CommandSender sender) {
        if (!sender.hasPermission(HolidayBoardPlugin.PERMISSION_ADMIN)) {
            noPermission(sender);
            return;
        }
        sender.sendMessage(Text.component("&6===== 可用占位符 ====="));
        List<String> keys = new ArrayList<>(plugin.placeholders().keys());
        keys.sort(String::compareTo);
        StringBuilder line = new StringBuilder("&7");
        for (String key : keys) {
            String token = "%" + key + "% ";
            if (line.length() + token.length() > 60) {
                sender.sendMessage(Text.component(line.toString()));
                line.setLength(0);
                line.append("&7");
            }
            line.append("&f").append(token);
        }
        if (line.length() > 2) {
            sender.sendMessage(Text.component(line.toString()));
        }
    }

    private void info(CommandSender sender) {
        if (!sender.hasPermission(HolidayBoardPlugin.PERMISSION_ADMIN)) {
            noPermission(sender);
            return;
        }
        sender.sendMessage(Text.component("&6===== HolidayBoard ====="));
        sender.sendMessage(Text.component("&7版本: &f" + plugin.getDescription().getVersion()));
        sender.sendMessage(Text.component("&7运行时长: &f" + TimeUtil.uptime(plugin.uptimeMillis())));
        sender.sendMessage(Text.component("&7服务端: &f" + Bukkit.getVersion()));
        sender.sendMessage(Text.component("&7计分板行数上限: &f" + plugin.settings().maxLines()));
    }

    // ------------------------------------------------------------------ helpers

    /** Resolves the player a command should act on, defaulting to the sender. */
    private Player resolveTarget(CommandSender sender, String[] args, int index) {
        boolean hasArgument = args.length > index;
        if (!hasArgument) {
            if (sender instanceof Player player) {
                return player;
            }
            msg(sender, "only-player", "&c这个指令只能由玩家执行,请用 /holidayboard toggle <玩家>。");
            return null;
        }
        Player target = Bukkit.getPlayerExact(args[index]);
        if (target == null) {
            msg(sender, "player-not-found", "&c找不到玩家 %s。");
            return null;
        }
        return target;
    }

    private void noPermission(CommandSender sender) {
        msg(sender, "no-permission", "&c你没有权限使用这个指令。");
    }

    /** Sends a configurable message, replacing the first {@code %s} with the sender name. */
    private void msg(CommandSender sender, String key, String fallback) {
        String text = plugin.settings().message(key, fallback);
        sender.sendMessage(Text.component(plugin.settings().message("prefix", "") + text));
    }

    private void help(CommandSender sender) {
        sender.sendMessage(Text.component("&6===== HolidayBoard 指令 ====="));
        sender.sendMessage(Text.component("&f/holidayboard toggle [玩家] &7切换计分板开关"));
        sender.sendMessage(Text.component("&f/holidayboard on|off [玩家] &7直接开/关计分板"));
        sender.sendMessage(Text.component("&f/holidayboard status [all] &7查看开关状态"));
        sender.sendMessage(Text.component("&f/holidayboard holiday &7列出各节日与天数"));
        sender.sendMessage(Text.component("&f/holidayboard placeholders &7列出全部占位符"));
        sender.sendMessage(Text.component("&f/holidayboard skin [玩家] [refresh] &7查/刷新 Tab 真实头像"));
        sender.sendMessage(Text.component("&f/holidayboard reload &7重新加载配置"));
        sender.sendMessage(Text.component("&f/holidayboard info &7插件信息"));
    }

    // ------------------------------------------------------------------ tab completion

    @Override
    public List<String> onTabComplete(@NotNull CommandSender sender, @NotNull Command command,
                                      @NotNull String alias, @NotNull String[] args) {
        if (args.length == 1) {
            List<String> options = new ArrayList<>();
            for (String option : SUBCOMMANDS) {
                if (option.startsWith(args[0].toLowerCase(Locale.ROOT))) {
                    options.add(option);
                }
            }
            return options;
        }
        if (args.length == 2) {
            String sub = args[0].toLowerCase(Locale.ROOT);
            if (sub.equals("toggle") || sub.equals("on") || sub.equals("off")) {
                if (!sender.hasPermission(HolidayBoardPlugin.PERMISSION_ADMIN)) {
                    return List.of();
                }
                return Bukkit.getOnlinePlayers().stream()
                        .map(Player::getName)
                        .filter(name -> name.toLowerCase(Locale.ROOT).startsWith(args[1].toLowerCase(Locale.ROOT)))
                        .toList();
            }
            if (sub.equals("status") && "all".startsWith(args[1].toLowerCase(Locale.ROOT))) {
                return List.of("all");
            }
            if (sub.equals("skin")) {
                return Bukkit.getOnlinePlayers().stream()
                        .map(Player::getName)
                        .filter(name -> name.toLowerCase(Locale.ROOT).startsWith(args[1].toLowerCase(Locale.ROOT)))
                        .toList();
            }
        }
        if (args.length == 3 && args[0].equalsIgnoreCase("skin")
                && "refresh".startsWith(args[2].toLowerCase(Locale.ROOT))) {
            return List.of("refresh");
        }
        return List.of();
    }
}
