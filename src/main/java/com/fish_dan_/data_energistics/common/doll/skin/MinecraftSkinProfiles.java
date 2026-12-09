package com.fish_dan_.data_energistics.common.doll.skin;

import net.minecraft.server.MinecraftServer;

import com.mojang.authlib.GameProfile;
import com.mojang.authlib.ProfileLookupCallback;

import java.io.IOException;
import java.io.InputStream;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.time.Duration;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.TimeUnit;
import java.util.regex.Pattern;

final class MinecraftSkinProfiles {

    private static final Pattern USERNAME = Pattern.compile("[A-Za-z0-9_]{1,16}");
    private static final Pattern UUID_HEX = Pattern.compile("[0-9a-fA-F]{32}");
    private static final Pattern TEXTURE = Pattern.compile("/texture/[a-fA-F0-9]{32,64}");
    private static final HttpClient HTTP = HttpClient.newBuilder().connectTimeout(Duration.ofSeconds(6)).followRedirects(HttpClient.Redirect.NEVER).build();

    private MinecraftSkinProfiles() {}

    static GameProfile find(MinecraftServer server, String input) throws Exception {
        String query = input.strip();
        String compact = query.replace("-", "");
        if (UUID_HEX.matcher(compact).matches()) {
            return profile(server, UUID.fromString(compact.substring(0, 8) + "-" + compact.substring(8, 12) + "-" + compact.substring(12, 16) + "-" + compact.substring(16, 20) + "-" + compact.substring(20)));
        }
        if (!USERNAME.matcher(query).matches()) throw new IOException("Invalid Minecraft profile name or UUID");

        var result = new CompletableFuture<GameProfile>();
        server.getProfileRepository().findProfilesByNames(new String[] { query }, new ProfileLookupCallback() {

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

    static ProfileSkin texture(MinecraftServer server, UUID id) throws Exception {
        var session = server.getSessionService();
        GameProfile profile = profile(server, id);
        var skin = session.getTextures(profile).skin();
        if (skin == null) throw new IOException("The Minecraft profile has no skin");
        URI source = URI.create(skin.getUrl());
        if (!"textures.minecraft.net".equalsIgnoreCase(source.getHost()) || !TEXTURE.matcher(source.getPath()).matches()) {
            throw new IOException("Invalid profile texture location");
        }

        URI url = URI.create("https://textures.minecraft.net" + source.getPath());
        var request = HttpRequest.newBuilder(url).timeout(Duration.ofSeconds(10)).GET().build();
        HttpResponse<InputStream> response = HTTP.send(request, HttpResponse.BodyHandlers.ofInputStream());
        try (InputStream input = response.body()) {
            if (response.statusCode() != 200) throw new IOException("Minecraft skin download returned " + response.statusCode());
            return new ProfileSkin(profile, SkinPng.decode(input.readNBytes(SkinPng.MAX_BYTES + 1)), "slim".equals(skin.getMetadata("model")));
        }
    }

    private static GameProfile profile(MinecraftServer server, UUID id) throws IOException {
        var result = server.getSessionService().fetchProfile(id, true);
        if (result == null) throw new IOException("Minecraft profile not found for " + id);
        return result.profile();
    }

    record ProfileSkin(GameProfile profile, SkinPng png, boolean slim) {}
}
