package com.minecwork.holidayboard.config;

import org.bukkit.configuration.InvalidConfigurationException;
import org.bukkit.configuration.file.YamlConfiguration;

import java.io.File;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.function.Consumer;
import java.util.logging.Level;
import java.util.logging.Logger;

/**
 * Writes the shipped default config.yml.
 *
 * <p>Keeping the defaults here instead of in the jar resource means a server admin always sees
 * the complete option list, including options added by a later version, and that the file is
 * generated with the same indentation rules the parser reads back.
 */
public final class DefaultConfig {

    /** Marks a config.yml that was never generated, so it can be replaced safely. */
    public static final String STUB_MARKER = "#HOLIDAYBOARD_STUB#";

    private DefaultConfig() {
    }

    /** Renders the complete default config.yml. */
    public static String render() {
        StringBuilder b = new StringBuilder(8192);
        b.append("# ============================================================\n");
        b.append("#  HolidayBoard - 计分板 / 节假日倒计时\n");
        b.append("#  适用: Paper 1.20.1 (Java 17)\n");
        b.append("#\n");
        b.append("#  颜色写法三种都支持:\n");
        b.append("#    &a &l &r              经典颜色代码\n");
        b.append("#    &#FFAA00 / &x&F&F...  十六进制颜色\n");
        b.append("#    <red> <bold> <#FFAA00>  MiniMessage 标签\n");
        b.append("#  改完执行 /holidayboard reload 生效。\n");
        b.append("# ============================================================\n");
        b.append('\n');

        b.append("# 语言与基础设置\n");
        b.append("settings:\n");
        entry(b, 2, "timezone", "Asia/Shanghai", "现实时间使用的时区,如 Asia/Shanghai / UTC / Europe/Berlin");
        entry(b, 2, "time-format", "HH:mm:ss", "时间格式,遵循 java.time 规则");
        entry(b, 2, "date-format", "yyyy-MM-dd", "日期格式");
        entry(b, 2, "show-seconds", true, "是否让 %time% 显示到秒(false 则只到分钟)");
        entry(b, 2, "use-minimessage", true, "是否解析 MiniMessage 标签");
        b.append('\n');

        b.append("# 计分板侧边栏\n");
        b.append("scoreboard:\n");
        entry(b, 2, "title", "    &6&l服务器状态&r    ", "计分板标题");
        entry(b, 2, "max-lines", 15, "最多显示几行(1-15),超出的行会被忽略");
        entry(b, 2, "player-specific-title", false, "标题里是否也解析 %ping% 等玩家相关变量");
        b.append("  # 每一行: text 支持全部占位符; permission 留空表示所有人可见。\n");
        b.append("  # 单行最长 16 个字符(含颜色代码),超出部分会被客户端截断。\n");
        b.append("  lines:\n");
        line(b, "&6&l⚡ &f服务器 &7TPS", "");
        line(b, "&7┃ &f%tps_color%%tps%", "");
        line(b, "&b&l⚡ &f延迟 &7Ping", "");
        line(b, "&7┃ %ping_color%%ping%", "");
        line(b, "&a&l🕒 &f现实时间", "");
        line(b, "&7┃ &f%time%", "");
        line(b, "&7┃ &f%date% &7%weekday%", "");
        line(b, "&d&l📅 &f农历年份", "");
        line(b, "&7┃ &f%lunar_year%", "");
        line(b, "&7┃ &f%lunar_month_day%", "");
        line(b, "&e&l🎉 &f最近节假日", "");
        line(b, "&7┃ &f%holiday_icon% &f%holiday_bare_name%", "");
        line(b, "&7┃ &f%holiday_countdown%", "");
        line(b, "&7&m----------------", "");
        line(b, "&7在线 &f%online%&7/&f%max_players%", "");
        b.append('\n');

        b.append("# 新玩家的默认状态(玩家可用 /holidayboard toggle 自己切换)\n");
        b.append("defaults:\n");
        entry(b, 2, "enabled", true, "默认是否开启计分板");
        entry(b, 2, "enabled-for-new-players", true, "新玩家首次进入时的默认值");
        entry(b, 2, "remember-toggle", true, "是否把玩家自己的开关状态写入 state.yml");
        b.append('\n');

        b.append("# 刷新频率\n");
        b.append("update:\n");
        entry(b, 2, "interval-ticks", 20, "计分板整体刷新间隔(20 tick = 1 秒),现实时间就靠它每秒刷新");
        entry(b, 2, "header-footer-interval-ticks", 40, "Tab 页眉页脚刷新间隔");
        entry(b, 2, "ping-cache-millis", 1000, "玩家延迟缓存时间(毫秒)");
        entry(b, 2, "refresh-distance", 48, "预留项:刷新时的距离过滤,当前版本未使用");
        b.append('\n');

        b.append("# 各项数值的格式与颜色阈值\n");
        b.append("# color-thresholds 与 colors 一一对应:数值小于阈值时使用对应颜色,最后一个颜色为兜底。\n");
        b.append("placeholders:\n");
        b.append("  tps:\n");
        entry(b, 4, "enabled", true, null);
        entry(b, 4, "format", "%.1f", "TPS 的数字格式(printf 语法)");
        entry(b, 4, "window-seconds", 30, "%tps% 取多少秒的滚动平均(1-600),默认 30 秒");
        list(b, 4, "color-thresholds", new String[]{"15.0", "19.0"}, "低于 15 红,低于 19 黄,否则绿");
        list(b, 4, "colors", new String[]{"&c", "&e", "&a"}, null);
        b.append("  ping:\n");
        entry(b, 4, "enabled", true, null);
        entry(b, 4, "format", "%dms", "延迟的数字格式");
        list(b, 4, "color-thresholds", new String[]{"80", "150"}, "低于 80 绿,低于 150 黄,否则红");
        list(b, 4, "colors", new String[]{"&a", "&e", "&c"}, null);
        b.append("  real-time:\n");
        entry(b, 4, "enabled", true, null);
        entry(b, 4, "format", "&f%time%", "预留项:现实时间的整行格式");
        b.append("  real-date:\n");
        entry(b, 4, "enabled", true, null);
        b.append("  year:\n");
        entry(b, 4, "enabled", true, "是否显示农历年份(%year% 等)");
        b.append("  holiday:\n");
        entry(b, 4, "show-nearest", true, "是否显示最近的一个节假日");
        entry(b, 4, "countdown-refresh-ticks", 6000, "倒计时重算间隔(6000 tick = 5 分钟)");
        entry(b, 4, "lookback-days", 7, "节假日开始后仍继续显示的天数");
        b.append('\n');

        b.append("# Tab 列表页眉页脚\n");
        b.append("header-footer:\n");
        entry(b, 2, "enabled", true, "是否使用页眉页脚显示完整节假日信息");
        entry(b, 2, "header", "&6&lHolidayBoard &7| &fTPS &a%tps% &7| &f延迟 &a%ping% &7| &f%year%", null);
        entry(b, 2, "footer", "&a%holiday_text% &7| &f%date% %time% &7| &f在线 &a%online%", null);
        b.append('\n');

        b.append("# ------------------------------------------------------------\n");
        b.append("#  节假日列表\n");
        b.append("#\n");
        b.append("#  type: SOLAR     公历固定日期,用 month / day\n");
        b.append("#  type: LUNAR     农历日期,用 lunar-month / lunar-day(1=正月)\n");
        b.append("#  type: QINGMING  清明,按节气自动推算(每年 4 月 4/5 日)\n");
        b.append("#\n");
        b.append("#  duration       持续天数,>1 时\"还有几天\"会显示为假期内第几天\n");
        b.append("#  text-*         可选,覆盖 messages 里对应的默认文案\n");
        b.append("#  enabled: false 可单独关闭某个节日\n");
        b.append("#  新增节日直接照着下面的格式追加即可。\n");
        b.append("# ------------------------------------------------------------\n");
        b.append("holidays:\n");
        b.append("  list:\n");
        holiday(b, "new-year", "元旦", "🎊", "SOLAR", 1, 1, 1, false);
        holiday(b, "spring-festival", "春节", "🧨", "LUNAR", 1, 1, 7, false);
        holiday(b, "qingming", "清明节", "🌿", "QINGMING", 4, 0, 3, false);
        holiday(b, "labour-day", "劳动节", "🛠", "SOLAR", 5, 1, 5, false);
        holiday(b, "dragon-boat", "端午节", "🐉", "LUNAR", 5, 5, 1, false);
        holiday(b, "mid-autumn", "中秋节", "🌕", "LUNAR", 8, 15, 1, false);
        holiday(b, "national-day", "国庆节", "🇨🇳", "SOLAR", 10, 1, 7, false);
        holiday(b, "christmas", "圣诞节", "🎄", "SOLAR", 12, 25, 1, true);
        b.append('\n');

        b.append("# 文案,可用 %s / %d 表示天数\n");
        b.append("messages:\n");
        msg(b, "prefix", "&6[HolidayBoard]&r ");
        msg(b, "countdown-today", "&a&l就是今天!");
        msg(b, "countdown-upcoming", "&f还有 &a%s &f天");
        msg(b, "countdown-ongoing", "&e假期中 第 &f%s &e天");
        msg(b, "countdown-past", "&7已过去 &f%s &7天");
        msg(b, "holiday-none", "&7暂无节假日");
        msg(b, "holiday-unknown", "&7无法计算");
        msg(b, "no-permission", "&c你没有权限使用这个指令。");
        msg(b, "only-player", "&c这个指令只能由玩家执行。");
        msg(b, "toggle-on", "&a计分板已 &l开启&r&a。");
        msg(b, "toggle-off", "&7计分板已 &l关闭&7。");
        msg(b, "global-on", "&a已为所有玩家开启计分板。");
        msg(b, "global-off", "&7已为所有玩家关闭计分板。");
        msg(b, "reloaded", "&a配置已重新加载。");
        msg(b, "player-not-found", "&c找不到玩家 &f%s&c。");
        msg(b, "status-on", "&a已开启");
        msg(b, "status-off", "&7已关闭");
        b.append('\n');

        b.append("# ------------------------------------------------------------\n");
        b.append("#  Tab 栏真实头像\n");
        b.append("#\n");
        b.append("#  离线模式(online-mode=false)下玩家档案里没有皮肤数据,所以 Tab 头像只能\n");
        b.append("#  是默认的 Steve/Alex。开启后会按玩家 ID 去正版接口查出他真正的皮肤并应用\n");
        b.append("#  到档案上,Tab 头像就会显示成他自己的皮肤。\n");
        b.append("#\n");
        b.append("#  ※ 只有正版账号才有皮肤可查,查不到的 ID 保持默认皮肤。\n");
        b.append("#  ※ 查询走网络,结果缓存在 skins.yml,每个玩家只查一次。\n");
        b.append("#  ※ 服务器若是正版模式(online-mode=true),皮肤本来就有,不需要开。\n");
        b.append("# ------------------------------------------------------------\n");
        b.append("skin:\n");
        entry(b, 2, "enabled", true, "是否启用真实头像查询");
        entry(b, 2, "only-offline-mode", true, "仅在离线模式下生效(正版模式本来就带皮肤)");
        entry(b, 2, "prefer-mojang", true, "优先查询 api.mojang.com(签名纹理,最可靠)");
        entry(b, 2, "use-mcheads-fallback", true, "Mojang 查不到时改用 mc-heads.net");
        entry(b, 2, "cache-days", 30, "缓存有效天数,0 表示永不过期");
        entry(b, 2, "lookup-timeout-millis", 8000, "单次查询超时(毫秒),慢机器可调大");
        entry(b, 2, "debug", false, "在控制台打印每个玩家的查询结果,排查时打开");
        b.append('\n');

        b.append("# 控制台调试输出\n");
        entry(b, 0, "debug", false, "开启后会在控制台打印每次刷新的细节");
        return b.toString();
    }

    // ------------------------------------------------------------------ yaml helpers

    private static void entry(StringBuilder b, int indent, String key, Object value, String comment) {
        pad(b, indent);
        b.append(key).append(": ").append(format(value));
        if (comment != null) {
            b.append("  # ").append(comment);
        }
        b.append('\n');
    }

    private static void list(StringBuilder b, int indent, String key, String[] values, String comment) {
        pad(b, indent);
        b.append(key).append(':');
        if (comment != null) {
            b.append("  # ").append(comment);
        }
        b.append('\n');
        for (String value : values) {
            pad(b, indent + 2);
            b.append("- ").append(value).append('\n');
        }
    }

    private static void line(StringBuilder b, String text, String permission) {
        b.append("    - text: \"").append(escape(text)).append("\"\n");
        b.append("      permission: \"").append(escape(permission)).append("\"\n");
    }

    private static void holiday(StringBuilder b, String id, String name, String icon, String type,
                               int a, int c, int duration, boolean disabled) {
        b.append("    ").append(id).append(":\n");
        entry(b, 6, "enabled", !disabled, null);
        entry(b, 6, "name", name, null);
        entry(b, 6, "icon", icon, null);
        entry(b, 6, "type", type, null);
        if ("LUNAR".equals(type)) {
            entry(b, 6, "lunar-month", a, null);
            entry(b, 6, "lunar-day", c, null);
        } else if ("SOLAR".equals(type)) {
            entry(b, 6, "month", a, null);
            entry(b, 6, "day", c, null);
        }
        entry(b, 6, "duration", duration, null);
    }

    private static void msg(StringBuilder b, String key, String value) {
        b.append("  ").append(key).append(": \"").append(escape(value)).append("\"\n");
    }

    private static void pad(StringBuilder b, int indent) {
        b.append(" ".repeat(Math.max(0, indent)));
    }

    /**
     * Renders a scalar, quoting anything that is not provably safe to leave bare.
     *
     * <p>YAML reserves a pile of leading characters ({@code % @ ` & * ! | > ' " # , [ ] { } : ? -})
     * and treats unquoted dates and booleans as other types. Guessing wrong here produces a file
     * the parser refuses to load, which happened for real with {@code format: %.1f}. So only
     * plain identifiers and numbers stay unquoted; everything else is quoted.
     */
    private static String format(Object value) {
        if (value instanceof Boolean || value instanceof Number) {
            return String.valueOf(value);
        }
        String text = String.valueOf(value);
        if (text.isEmpty()) {
            return "\"\"";
        }
        if (isSafeUnquoted(text)) {
            return text;
        }
        return "\"" + escape(text) + "\"";
    }

    /** True only for text YAML will read back as the very same string. */
    private static boolean isSafeUnquoted(String text) {
        char first = text.charAt(0);
        // A leading digit could still be read as a number or a date, so those are quoted too.
        if (!isIdentifierStart(first)) {
            return false;
        }
        for (int i = 1; i < text.length(); i++) {
            char c = text.charAt(i);
            if (!isIdentifierStart(c) && c != '-' && c != '+' && c != '.') {
                return false;
            }
        }
        return true;
    }

    private static boolean isIdentifierStart(char c) {
        return c >= 'a' && c <= 'z' || c >= 'A' && c <= 'Z' || c == '_';
    }

    private static String escape(String text) {
        return text.replace("\\", "\\\\").replace("\"", "\\\"");
    }

    /**
     * Makes sure a usable config.yml exists, writing the generated defaults when the file is
     * missing, still the shipped marker stub, or unreadable.
     *
     * <p>The unreadable case is what keeps a hand edit that broke the YAML from taking the plugin
     * down for good: the bad file is moved aside with a timestamp instead of being deleted, and a
     * fresh default is written in its place.
     *
     * @param folder the plugin data folder, created when needed
     * @param logger where the outcome is reported
     * @return true when a file was written
     */
    public static boolean ensure(File folder, Logger logger) {
        File file = new File(folder, "config.yml");
        String existing = read(file);
        boolean stub = existing != null && existing.contains(STUB_MARKER);
        boolean broken = existing != null && !stub && !parses(existing);
        if (existing != null && !stub && !broken) {
            return false;
        }
        try {
            if (!folder.isDirectory() && !folder.mkdirs()) {
                logger.warning("Could not create the plugin data folder.");
                return false;
            }
            if (broken) {
                File backup = new File(folder, "config.yml.broken-" + System.currentTimeMillis());
                Files.move(file.toPath(), backup.toPath());
                logger.warning("config.yml could not be parsed and was moved to " + backup.getName()
                        + "; a fresh default was written.");
            }
            Files.writeString(file.toPath(), render(), StandardCharsets.UTF_8);
            if (!broken) {
                logger.info("Generated the default config.yml (" + file.length() + " bytes).");
            }
            return true;
        } catch (IOException ex) {
            logger.warning("Could not write config.yml: " + ex.getMessage());
            return false;
        }
    }

    /** Convenience overload that reports into plain consumers, used by the self checks. */
    public static boolean ensure(File folder, Consumer<String> onWarning, Consumer<String> onInfo) {
        Logger logger = new Logger("HolidayBoardConfig", null) {
            @Override
            public void warning(String message) {
                onWarning.accept(message);
            }

            @Override
            public void info(String message) {
                onInfo.accept(message);
            }
        };
        return ensure(folder, logger);
    }

    private static String read(File file) {
        if (!file.isFile()) {
            return null;
        }
        try {
            return Files.readString(file.toPath(), StandardCharsets.UTF_8);
        } catch (IOException ex) {
            return null;
        }
    }

    /** True when Bukkit can read the text back as a non empty configuration. */
    private static boolean parses(String contents) {
        YamlConfiguration yaml = new YamlConfiguration();
        try {
            yaml.loadFromString(contents);
        } catch (InvalidConfigurationException ex) {
            return false;
        }
        return !yaml.getKeys(false).isEmpty();
    }
}
