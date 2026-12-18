package com.minecwork.holidayboard.skin;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import org.bukkit.Bukkit;
import org.bukkit.entity.Player;

import java.net.URI;
import java.net.URLDecoder;
import java.net.URLEncoder;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.util.List;

/**
 * Resolves the real skin of an offline mode player and puts it on their profile.
 *
 * <p>When a server runs in offline mode, the game profile it hands to the client carries no
 * textures, so every head in the tab list falls back to Steve or Alex. The only way to show a
 * player's actual skin is to look the texture up by name and attach it to the profile, which is
 * what this class does.
 *
 * <p>Lookups happen off the main thread and are cached on disk, so the network is touched once per
 * player. Everything that touches the Bukkit API is marshalled back to the server thread.
 */
public final class SkinApplier {

    /** Where a texture came from, used for the log line and the command output. */
    public enum Source {
        /** The profile already had a Mojang texture; nothing was changed. */
        EXISTING,
        /** Fetched from the Mojang session server. */
        MOJANG,
        /** Fetched from the mc-heads.net mirror. */
        MCHEADS,
        /** Read back from the local skin cache. */
        CACHE,
        /** The name has no premium account. */
        NOT_FOUND,
        /** Could not reach any provider. */
        FAILED
    }

    /** One resolved skin: the texture value and its Mojang signature. */
    public record Skin(String value, String signature) {
        public boolean isComplete() {
            return value != null && !value.isBlank();
        }
    }

    private final SkinCache cache;
    private final java.util.logging.Logger logger;
    private final HttpClient http;
    private final boolean enabled;
    private final boolean onlyOfflineMode;
    private final boolean preferMojang;
    private final boolean useMcHeadsFallback;
    private final long lookupTimeoutMillis;
    private final boolean debug;

    public SkinApplier(SkinCache cache, java.util.logging.Logger logger, boolean enabled,
                       boolean onlyOfflineMode, boolean preferMojang, boolean useMcHeadsFallback,
                       long lookupTimeoutMillis, boolean debug) {
        this.cache = cache;
        this.logger = logger;
        this.enabled = enabled;
        this.onlyOfflineMode = onlyOfflineMode;
        this.preferMojang = preferMojang;
        this.useMcHeadsFallback = useMcHeadsFallback;
        this.lookupTimeoutMillis = Math.max(1000L, lookupTimeoutMillis);
        this.debug = debug;
        this.http = HttpClient.newBuilder()
                .connectTimeout(Duration.ofMillis(this.lookupTimeoutMillis))
                .followRedirects(HttpClient.Redirect.NORMAL)
                .build();
    }

    /** True when this player should be looked up at all. */
    public boolean appliesTo(Player player) {
        if (!enabled) {
            return false;
        }
        if (onlyOfflineMode && Bukkit.getOnlineMode()) {
            return false;
        }
        // A name that is not a plain Java username cannot exist as a premium account.
        return player.getName().matches("[A-Za-z0-9_]{3,16}");
    }

    /**
     * Reads the profile texture that is already present, if any.
     *
     * <p>Used to leave an online mode server, or a player who already has a real skin, untouched.
     */
    public boolean hasExistingTexture(Player player) {
        try {
            for (com.destroystokyo.paper.profile.ProfileProperty property : player.getPlayerProfile().getProperties()) {
                if ("textures".equals(property.getName()) && property.getValue() != null
                        && !property.getValue().isBlank()) {
                    return true;
                }
            }
            return false;
        } catch (RuntimeException ex) {
            // An older or partial implementation: treat it as unknown and continue.
            return false;
        }
    }

    /**
     * Applies the skin for {@code player} once {@code callback} has it.
     *
     * <p>The callback always runs on the server thread. A cache hit is still delivered
     * asynchronously so that callers never have to care which path was taken.
     */
    public void resolve(Player player, java.util.function.Consumer<Result> callback) {
        String name = player.getName();
        SkinCache.Entry cached = cache.get(name);
        if (cached != null) {
            deliver(player, cached.skin(), Source.CACHE, callback);
            return;
        }
        java.util.concurrent.CompletableFuture
                .supplyAsync(() -> fetch(name), SkinExecutor.executor())
                .thenAccept(result -> deliver(player, result.skin(), result.source(), callback));
    }

    private record Fetch(Skin skin, Source source) {
    }

    /** Outcome of a single HTTP call, kept separate so a network failure can be told from a miss. */
    private record Response(boolean reached, String body) {
        static final Response UNREACHABLE = new Response(false, null);
        static final Response MISSING = new Response(true, null);
    }

    private Fetch fetch(String name) {
        boolean reached = false;
        if (preferMojang) {
            Response uuid = get("https://api.mojang.com/users/profiles/minecraft/"
                    + URLEncoder.encode(name, StandardCharsets.UTF_8));
            reached |= uuid.reached();
            if (uuid.body() != null && !uuid.body().isBlank()) {
                JsonObject user = JsonParser.parseString(uuid.body()).getAsJsonObject();
                if (user.has("id")) {
                    Response profile = post("https://sessionserver.mojang.com/session/minecraft/profile/"
                            + user.get("id").getAsString() + "?unsigned=false");
                    reached |= profile.reached();
                    if (profile.body() != null) {
                        Skin skin = readProperties(JsonParser.parseString(profile.body()).getAsJsonObject());
                        if (skin != null) {
                            return new Fetch(skin, Source.MOJANG);
                        }
                    }
                }
            }
        }
        if (useMcHeadsFallback) {
            Response response = get("https://mc-heads.net/minecraft/profile/"
                    + URLEncoder.encode(name, StandardCharsets.UTF_8));
            reached |= response.reached();
            if (response.body() != null && !response.body().isBlank()) {
                Skin skin = readProperties(JsonParser.parseString(response.body()).getAsJsonObject());
                if (skin != null) {
                    return new Fetch(skin, Source.MCHEADS);
                }
            }
        }
        // Nothing configured, or every provider was unreachable: that is a failure, not a miss.
        return new Fetch(null, reached ? Source.NOT_FOUND : Source.FAILED);
    }

    private void deliver(Player player, Skin skin, Source source,
                         java.util.function.Consumer<Result> callback) {
        if (!player.isOnline()) {
            return;
        }
        Bukkit.getScheduler().runTask(com.minecwork.holidayboard.HolidayBoardPlugin.get(),
                () -> {
                    if (!player.isOnline()) {
                        return;
                    }
                    boolean applied = false;
                    if (skin != null && skin.isComplete()) {
                        applied = apply(player, skin);
                    }
                    if (debug) {
                        logger.info("[debug] skin " + player.getName() + " source=" + source
                                + " applied=" + applied);
                    }
                    callback.accept(new Result(source, applied, skin));
                });
    }

    /**
     * Puts the texture on the live profile. Must run on the server thread.
     *
     * <p>Paper's profile type is used rather than the Bukkit interface because that is what
     * {@code Player#setPlayerProfile} accepts; its texture accessor also decodes the base64
     * document for us, so the value is handed over in exactly the form it was received.
     */
    public boolean apply(Player player, Skin skin) {
        try {
            com.destroystokyo.paper.profile.PlayerProfile profile = player.getPlayerProfile();
            profile.setProperty(new com.destroystokyo.paper.profile.ProfileProperty(
                    "textures", skin.value(), skin.signature() == null || skin.signature().isBlank()
                    ? null : skin.signature()));
            player.setPlayerProfile(profile);
            return true;
        } catch (RuntimeException ex) {
            logger.warning("Could not apply the skin of " + player.getName() + ": " + ex.getMessage());
            return false;
        }
    }

    // ------------------------------------------------------------------ providers

    /** Pulls the {@code textures} property and its signature out of a profile document. */
    private Skin readProperties(JsonObject profile) {
        if (!profile.has("properties")) {
            return null;
        }
        JsonArray properties = profile.getAsJsonArray("properties");
        for (JsonElement element : properties) {
            JsonObject property = element.getAsJsonObject();
            if (!property.has("name") || !"textures".equals(property.get("name").getAsString())) {
                continue;
            }
            String value = property.has("value") ? property.get("value").getAsString() : null;
            if (value == null || value.isBlank()) {
                continue;
            }
            String signature = property.has("signature") ? property.get("signature").getAsString() : "";
            // Mojang returns the signature URL encoded, so it has to be decoded before use.
            if (!signature.isBlank()) {
                try {
                    signature = URLDecoder.decode(signature, StandardCharsets.UTF_8);
                } catch (RuntimeException ignored) {
                    // Leave it as it came; some mirrors already return it decoded.
                }
            }
            return new Skin(value, signature);
        }
        return null;
    }

    private Response get(String url) {
        return send(HttpRequest.newBuilder(URI.create(url))
                .timeout(Duration.ofMillis(lookupTimeoutMillis))
                .header("User-Agent", "HolidayBoard/skin-lookup")
                .GET().build());
    }

    private Response post(String url) {
        return send(HttpRequest.newBuilder(URI.create(url))
                .timeout(Duration.ofMillis(lookupTimeoutMillis))
                .header("User-Agent", "HolidayBoard/skin-lookup")
                .POST(HttpRequest.BodyPublishers.noBody()).build());
    }

    private Response send(HttpRequest request) {
        try {
            HttpResponse<String> response = http.send(request, HttpResponse.BodyHandlers.ofString());
            int status = response.statusCode();
            // 204 and 404 are real answers: the name simply has no premium account.
            if (status == 204 || status == 404) {
                return Response.MISSING;
            }
            if (status < 200 || status >= 300) {
                if (debug) {
                    logger.info("[debug] lookup " + request.uri() + " -> HTTP " + status);
                }
                return Response.UNREACHABLE;
            }
            return new Response(true, response.body());
        } catch (InterruptedException ex) {
            Thread.currentThread().interrupt();
            return Response.UNREACHABLE;
        } catch (java.io.IOException | RuntimeException ex) {
            if (debug) {
                logger.info("[debug] lookup " + request.uri() + " failed: " + ex.getMessage());
            }
            return Response.UNREACHABLE;
        }
    }

    /** What a lookup ended up doing, reported back to the command layer. */
    public record Result(Source source, boolean applied, Skin skin) {
        public String describe() {
            return switch (source) {
                case CACHE -> applied ? "已从缓存应用皮肤" : "缓存中有皮肤但应用失败";
                case MOJANG -> applied ? "已从 Mojang 获取并应用皮肤" : "已获取皮肤但应用失败";
                case MCHEADS -> applied ? "已从 mc-heads 获取并应用皮肤" : "已获取皮肤但应用失败";
                case EXISTING -> "该玩家已有真实皮肤,未改动";
                case NOT_FOUND -> "没有找到该名字的正版皮肤";
                case FAILED -> "查询失败(网络问题?)";
            };
        }
    }

    /** Names of the providers that are switched on, for the status output. */
    public List<String> providers() {
        List<String> out = new java.util.ArrayList<>();
        if (preferMojang) {
            out.add("mojang");
        }
        if (useMcHeadsFallback) {
            out.add("mc-heads");
        }
        return out;
    }

    public boolean enabled() {
        return enabled;
    }

    /**
     * Unwraps a texture value to the skin URL inside it.
     *
     * <p>The value is a base64 encoded JSON document of the form
     * {@code {"textures":{"SKIN":{"url":"http://textures.minecraft.net/texture/..."}}}}. Useful for
     * diagnostics, and a cheap way to tell a real texture from a placeholder.
     *
     * @return the skin URL, or null when the value is not a decodable texture
     */
    public static String textureUrl(String textureValue) {
        if (textureValue == null || textureValue.isBlank()) {
            return null;
        }
        try {
            String json = new String(java.util.Base64.getDecoder().decode(textureValue), StandardCharsets.UTF_8);
            JsonObject textures = JsonParser.parseString(json).getAsJsonObject().getAsJsonObject("textures");
            if (textures == null) {
                return null;
            }
            JsonObject skin = textures.getAsJsonObject("SKIN");
            if (skin == null || !skin.has("url")) {
                return null;
            }
            return skin.get("url").getAsString();
        } catch (RuntimeException ex) {
            return null;
        }
    }
}
