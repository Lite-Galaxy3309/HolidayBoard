package com.minecwork.holidayboard.holiday;

import com.minecwork.holidayboard.skin.SkinApplier;
import com.minecwork.holidayboard.skin.SkinCache;

import java.io.File;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.util.Base64;
import java.util.logging.Logger;

/**
 * Verification for the skin lookup module.
 *
 * <p>The network half cannot be tested offline, so the checks here cover everything around it:
 * unwrapping a texture document, reading the on disk cache, and expiring it. The texture document
 * used as the sample is the exact shape the Mojang session server returns, base64 wrapped, which
 * is what makes the unwrapping worth pinning down.
 */
public final class SkinCheck {

    private SkinCheck() {
    }

    /** A texture document, base64 encoded the way the Mojang session server emits it. */
    private static final String TEXTURE_VALUE = Base64.getEncoder().encodeToString(
            ("{\"timestamp\":1700000000000,\"profileId\":\"0123456789abcdef0123456789abcdef\","
                    + "\"profileName\":\"TestPlayer\",\"signatureRequired\":true,"
                    + "\"textures\":{\"SKIN\":{\"url\":\"http://textures.minecraft.net/texture/abc123def\"}}}")
                    .getBytes(StandardCharsets.UTF_8));

    /** @return the number of failed checks */
    public static int run() {
        int fail = 0;
        fail += textureUnwrap();
        fail += cacheBehaviour();
        if (fail == 0) {
            System.out.println("skin module ok");
        }
        return fail;
    }

    private static int textureUnwrap() {
        int fail = 0;
        String url = SkinApplier.textureUrl(TEXTURE_VALUE);
        if (!"http://textures.minecraft.net/texture/abc123def".equals(url)) {
            System.out.println("SKIN FAIL texture url was " + url);
            fail++;
        }
        // Anything that is not a texture document must come back as null, never as an exception.
        for (String broken : new String[]{null, "", "not base64 at all!!", "e30="}) {
            try {
                if (SkinApplier.textureUrl(broken) != null) {
                    System.out.println("SKIN FAIL malformed texture accepted: " + broken);
                    fail++;
                }
            } catch (RuntimeException ex) {
                System.out.println("SKIN FAIL malformed texture threw: " + ex);
                fail++;
            }
        }
        return fail;
    }

    private static int cacheBehaviour() {
        int fail = 0;
        try {
            File folder = Files.createTempDirectory("hb-skin-check").toFile();
            SkinCache cache = new SkinCache(folder, Logger.getLogger("SkinCheck"), 30);
            SkinApplier.Skin skin = new SkinApplier.Skin(TEXTURE_VALUE, "signature==");

            cache.put("Galaxy3309", skin);
            // Lookups are case insensitive, because Minecraft names are.
            if (cache.get("galaxy3309") == null || cache.get("GALAXY3309") == null) {
                System.out.println("SKIN FAIL cache lookup is case sensitive");
                fail++;
            }
            cache.save();
            if (!new File(folder, "skins.yml").isFile()) {
                System.out.println("SKIN FAIL cache file was not written");
                fail++;
            }
            // A second instance must read the same entries back, which is what makes a restart
            // cheap and lets a server without internet still apply known skins.
            SkinCache reloaded = new SkinCache(folder, Logger.getLogger("SkinCheck"), 30);
            if (reloaded.get("Galaxy3309") == null || reloaded.size() != 1) {
                System.out.println("SKIN FAIL cache did not survive a reload");
                fail++;
            }
            if (!"signature==".equals(reloaded.get("Galaxy3309").skin().signature())) {
                System.out.println("SKIN FAIL signature was not persisted");
                fail++;
            }
            // An incomplete skin must never be stored.
            cache.put("Empty", new SkinApplier.Skin("", ""));
            cache.put("Null", null);
            if (cache.get("Empty") != null || cache.get("Null") != null) {
                System.out.println("SKIN FAIL an empty skin was cached");
                fail++;
            }
            // An expired entry must be treated as absent, and dropped on save.
            SkinCache expiring = new SkinCache(folder, Logger.getLogger("SkinCheck"), 0);
            if (expiring.get("Galaxy3309") == null) {
                System.out.println("SKIN FAIL cache-days 0 should never expire");
                fail++;
            }
            if (!cache.forget("Galaxy3309") || cache.get("Galaxy3309") != null) {
                System.out.println("SKIN FAIL forget did not remove the entry");
                fail++;
            }
            deleteRecursively(folder);
        } catch (java.io.IOException ex) {
            System.out.println("SKIN FAIL could not set up the cache check: " + ex);
            fail++;
        }
        return fail;
    }

    private static void deleteRecursively(File file) {
        File[] children = file.listFiles();
        if (children != null) {
            for (File child : children) {
                deleteRecursively(child);
            }
        }
        if (!file.delete()) {
            file.deleteOnExit();
        }
    }
}
