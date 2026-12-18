package dev.anvilcraft.rg.sdp;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import com.mojang.authlib.GameProfile;
import com.mojang.authlib.properties.Property;

import java.net.URI;
import java.net.URLEncoder;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.util.Locale;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.ConcurrentHashMap;

/**
 * 直接向 Mojang 查询正版玩家皮肤。
 * <p>
 * 外置登录（authlib-injector）服务器的 MinecraftSessionService 只会查外置皮肤站，
 * 查 Mojang 正版名字时经常返回空档案，最后就变成默认皮肤。这里绕过服务端会话服务，
 * 直接走 api.mojang.com + sessionserver.mojang.com。
 */
public final class MojangSkinFetcher {
    private static final HttpClient HTTP = HttpClient.newBuilder()
            .connectTimeout(Duration.ofSeconds(8))
            .followRedirects(HttpClient.Redirect.NORMAL)
            .build();
    private static final Map<String, Cached> CACHE = new ConcurrentHashMap<>();
    private static final long TTL_MS = 10L * 60L * 1000L;

    private MojangSkinFetcher() {
    }

    public static CompletableFuture<GameProfile> fetch(String name) {
        String key = name.toLowerCase(Locale.ROOT);
        Cached cached = CACHE.get(key);
        if (cached != null && System.currentTimeMillis() - cached.time < TTL_MS) {
            return CompletableFuture.completedFuture(copy(cached.profile));
        }
        return CompletableFuture.supplyAsync(() -> {
            GameProfile profile = fetchSync(name);
            if (profile != null) {
                CACHE.put(key, new Cached(copy(profile), System.currentTimeMillis()));
            }
            return profile;
        });
    }

    /** 直接下载 Mojang 档案里的皮肤 PNG，供“客户端不重新查 Mojang”的附属使用。 */
    public static CompletableFuture<SkinImage> fetchSkin(String name) {
        return fetch(name).thenCompose(profile -> CompletableFuture.supplyAsync(() -> {
            if (profile == null) return null;
            try {
                String textures = null;
                for (Property property : profile.getProperties().get("textures")) {
                    textures = property.value();
                    break;
                }
                if (textures == null || textures.isEmpty()) return null;
                byte[] decoded = java.util.Base64.getDecoder().decode(textures);
                JsonObject root = JsonParser.parseString(new String(decoded, StandardCharsets.UTF_8)).getAsJsonObject();
                JsonObject skin = root.getAsJsonObject("textures").getAsJsonObject("SKIN");
                if (skin == null || !skin.has("url")) return null;
                String url = skin.get("url").getAsString();
                boolean slim = skin.has("metadata")
                        && skin.getAsJsonObject("metadata").has("model")
                        && "slim".equalsIgnoreCase(skin.getAsJsonObject("metadata").get("model").getAsString());
                HttpRequest request = HttpRequest.newBuilder(URI.create(url))
                        .timeout(Duration.ofSeconds(12))
                        .header("User-Agent", "SiliconeDollsPlus/1.0")
                        .GET()
                        .build();
                HttpResponse<byte[]> response = HTTP.send(request, HttpResponse.BodyHandlers.ofByteArray());
                if (response.statusCode() != 200 || response.body() == null) return null;
                return new SkinImage(response.body(), slim);
            } catch (Exception e) {
                SiliconeDollsPlus.LOGGER.debug("Mojang skin texture download failed for {}", name, e);
                return null;
            }
        }));
    }

    public record SkinImage(byte[] png, boolean slim) {
    }

    private static GameProfile fetchSync(String name) {
        try {
            String encoded = URLEncoder.encode(name, StandardCharsets.UTF_8);
            JsonObject user = getJson("https://api.mojang.com/users/profiles/minecraft/" + encoded);
            if (user == null || !user.has("id")) return null;
            String id = user.get("id").getAsString();
            String actualName = user.has("name") ? user.get("name").getAsString() : name;

            JsonObject session = getJson("https://sessionserver.mojang.com/session/minecraft/profile/"
                    + id + "?unsigned=false");
            if (session == null || !session.has("properties")) return null;

            JsonArray properties = session.getAsJsonArray("properties");
            String value = null;
            String signature = null;
            for (JsonElement element : properties) {
                if (!element.isJsonObject()) continue;
                JsonObject property = element.getAsJsonObject();
                if (!property.has("name") || !"textures".equals(property.get("name").getAsString())) continue;
                if (property.has("value")) value = property.get("value").getAsString();
                if (property.has("signature")) signature = property.get("signature").getAsString();
                break;
            }
            if (value == null || value.isEmpty()) return null;

            GameProfile profile = new GameProfile(parseUuid(id), actualName);
            Property textures = signature == null || signature.isEmpty()
                    ? new Property("textures", value)
                    : new Property("textures", value, signature);
            profile.getProperties().put("textures", textures);
            return profile;
        } catch (Exception e) {
            SiliconeDollsPlus.LOGGER.debug("Mojang skin lookup failed for {}", name, e);
            return null;
        }
    }

    private static JsonObject getJson(String url) throws Exception {
        HttpRequest request = HttpRequest.newBuilder(URI.create(url))
                .timeout(Duration.ofSeconds(8))
                .header("User-Agent", "SiliconeDollsPlus/1.0")
                .GET()
                .build();
        HttpResponse<String> response = HTTP.send(request, HttpResponse.BodyHandlers.ofString());
        if (response.statusCode() != 200) return null;
        return JsonParser.parseString(response.body()).getAsJsonObject();
    }

    private static UUID parseUuid(String id) {
        String hex = id.replace("-", "");
        return new UUID(
                Long.parseUnsignedLong(hex.substring(0, 16), 16),
                Long.parseUnsignedLong(hex.substring(16, 32), 16)
        );
    }

    private static GameProfile copy(GameProfile source) {
        GameProfile result = new GameProfile(source.getId(), source.getName());
        for (String key : source.getProperties().keySet()) {
            for (Property property : source.getProperties().get(key)) {
                result.getProperties().put(key, property);
            }
        }
        return result;
    }

    private record Cached(GameProfile profile, long time) {
    }
}
