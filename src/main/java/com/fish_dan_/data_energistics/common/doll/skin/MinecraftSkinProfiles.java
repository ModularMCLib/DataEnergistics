package com.fish_dan_.data_energistics.common.doll.skin;

import com.google.common.cache.Cache;
import com.google.common.cache.CacheBuilder;
import com.mojang.authlib.GameProfile;
import com.mojang.authlib.GameProfileRepository;
import com.mojang.authlib.ProfileLookupCallback;
import com.mojang.authlib.minecraft.MinecraftSessionService;
import com.mojang.authlib.yggdrasil.YggdrasilAuthenticationService;
import com.mojang.authlib.yggdrasil.YggdrasilEnvironment;

import java.io.IOException;
import java.io.InputStream;
import java.net.HttpURLConnection;
import java.net.Proxy;
import java.net.URI;
import java.time.Duration;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.TimeUnit;
import java.util.regex.Pattern;

public final class MinecraftSkinProfiles {

    private static final Pattern USERNAME = Pattern.compile("[A-Za-z0-9_]{1,16}");
    private static final Pattern UUID_HEX = Pattern.compile("[0-9a-fA-F]{32}");
    private static final Pattern TEXTURE = Pattern.compile("/texture/[a-fA-F0-9]{32,64}");
    // The CDN path identifies immutable content. Account names and model types still come from each fresh profile.
    private static final Cache<URI, SkinPng> TEXTURES = CacheBuilder.newBuilder()
            .maximumWeight(8 * 1024 * 1024)
            .weigher((URI url, SkinPng png) -> png.bytes().length)
            .expireAfterAccess(Duration.ofMinutes(15))
            .build();

    // Lookups run off-thread and use the public Minecraft service independently of game login.
    private static final YggdrasilAuthenticationService AUTHENTICATION = new YggdrasilAuthenticationService(
            Proxy.NO_PROXY, YggdrasilEnvironment.PROD.getEnvironment());
    private static final GameProfileRepository PROFILES = AUTHENTICATION.createProfileRepository();
    private static final MinecraftSessionService SESSION = AUTHENTICATION.createMinecraftSessionService();

    private MinecraftSkinProfiles() {}

    public static GameProfile find(String input) throws Exception {
        String query = input.strip();
        String compact = query.replace("-", "");
        if (UUID_HEX.matcher(compact).matches()) {
            return profile(UUID.fromString(compact.substring(0, 8) + "-" + compact.substring(8, 12) + "-" + compact.substring(12, 16) + "-" + compact.substring(16, 20) + "-" + compact.substring(20)));
        }
        if (!USERNAME.matcher(query).matches()) throw new IOException("Invalid Minecraft profile name or UUID");

        var result = new CompletableFuture<GameProfile>();
        PROFILES.findProfilesByNames(new String[] { query }, new ProfileLookupCallback() {

            @Override
            public void onProfileLookupSucceeded(GameProfile profile) {
                result.complete(profile);
            }

            @Override
            public void onProfileLookupFailed(String name, Exception error) {
                result.completeExceptionally(error);
            }
        });
        return result.get(6, TimeUnit.SECONDS);
    }

    public static ProfileSkin texture(UUID id) throws Exception {
        GameProfile profile = profile(id);
        var skin = SESSION.getTextures(profile).skin();
        if (skin == null) throw new IOException("The Minecraft profile has no skin");
        URI source = URI.create(skin.getUrl());
        if (!"textures.minecraft.net".equalsIgnoreCase(source.getHost()) || !TEXTURE.matcher(source.getPath()).matches()) {
            throw new IOException("Invalid profile texture location");
        }

        URI url = URI.create("https://textures.minecraft.net" + source.getPath());
        return new ProfileSkin(profile, TEXTURES.get(url, () -> download(url)), "slim".equals(skin.getMetadata("model")));
    }

    private static SkinPng download(URI url) throws IOException {
        var connection = (HttpURLConnection) url.toURL().openConnection();
        connection.setInstanceFollowRedirects(false);
        connection.setConnectTimeout(6000);
        connection.setReadTimeout(10000);
        try {
            int status = connection.getResponseCode();
            if (status != HttpURLConnection.HTTP_OK) throw new IOException("Minecraft skin download returned " + status);
            try (InputStream input = connection.getInputStream()) {
                return SkinPng.decode(input.readNBytes(SkinPng.MAX_BYTES + 1));
            }
        } finally {
            connection.disconnect();
        }
    }

    private static GameProfile profile(UUID id) throws IOException {
        var result = SESSION.fetchProfile(id, true);
        if (result == null) throw new IOException("Minecraft profile unavailable for " + id);
        return result.profile();
    }

    public record ProfileSkin(GameProfile profile, SkinPng png, boolean slim) {}
}
