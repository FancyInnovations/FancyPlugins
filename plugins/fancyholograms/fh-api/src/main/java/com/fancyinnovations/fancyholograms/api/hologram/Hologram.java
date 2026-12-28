package com.fancyinnovations.fancyholograms.api.hologram;

import com.fancyinnovations.fancyholograms.api.data.HologramData;
import com.fancyinnovations.fancyholograms.api.data.TextHologramData;
import com.fancyinnovations.fancyholograms.api.hologram.animation.AnimatedText;
import com.google.common.cache.Cache;
import com.google.common.cache.CacheBuilder;
import com.google.common.collect.Sets;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.minimessage.MiniMessage;
import org.bukkit.Bukkit;
import org.bukkit.Color;
import org.bukkit.entity.Player;
import org.jetbrains.annotations.ApiStatus;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;
import org.lushplugins.chatcolorhandler.paper.PaperColor;

import java.util.Arrays;
import java.util.List;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.TimeUnit;
import java.util.function.Consumer;


/**
 * This class provides core functionalities for managing viewers, spawning, despawning, and updating holograms.
 */
public abstract class Hologram {

    public static final int LINE_WIDTH = 1000;
    public static final Color TRANSPARENT = Color.fromARGB(0);
    protected static final int MINIMUM_PROTOCOL_VERSION = 762;
    private static final UUID NULL_PLAYER_KEY = new UUID(0L, 0L);
    protected final @NotNull HologramData data;
    protected final @NotNull Set<UUID> viewers;
    private final Cache<UUID, Component> cachedTextPerPlayer = CacheBuilder.newBuilder()
            .expireAfterWrite(1, TimeUnit.SECONDS)
            .maximumSize(512)
            .build();
    private final Cache<UUID, CachedAnimatedText> cachedAnimatedTextPerPlayer = CacheBuilder.newBuilder()
            .expireAfterAccess(1, TimeUnit.MINUTES)
            .maximumSize(512)
            .build();
    private final long animationStart = System.nanoTime();
    private volatile RawText rawText = new RawText(List.of(), "", false);

    protected Hologram(@NotNull final HologramData data) {
        this.data = data;
        this.viewers = ConcurrentHashMap.newKeySet();

        this.data.getTraitTrait().attachHologram(this);

        final Runnable traitOnModify = this.data.getTraitTrait()::onModify;
        final Runnable clearCache = this::clearTextCache;

        final Runnable composedOnModify = () -> {
            clearCache.run();
            traitOnModify.run();
        };

        this.data.setOnModify(composedOnModify);
    }

    /**
     * Forcefully spawns the hologram and makes it visible to the specified player.
     *
     * @param player the player to whom the hologram should be shown; must not be null
     */
    @ApiStatus.Internal
    public abstract void spawnTo(@NotNull final Player player);

    /**
     * Forcefully despawns the hologram and makes it invisible to the specified player.
     *
     * @param player the player from whom the hologram should be hidden; must not be null
     */
    @ApiStatus.Internal
    public abstract void despawnFrom(@NotNull final Player player);

    /**
     * Updates the hologram for the specified player.
     *
     * @param player the player for whom the hologram should be updated; must not be null
     */
    @ApiStatus.Internal
    public abstract void updateFor(@NotNull final Player player);


    /**
     * @return a copy of the set of UUIDs of players currently viewing the hologram
     */
    public final @NotNull Set<UUID> getViewers() {
        return Sets.newHashSet(this.viewers);
    }

    @ApiStatus.Internal
    public void setViewers(@NotNull final Set<UUID> viewers) {
        this.viewers.clear();
        this.viewers.addAll(viewers);
        this.cachedAnimatedTextPerPlayer.invalidateAll();
    }

    @ApiStatus.Internal
    public void removeViewer(@NotNull final UUID viewer) {
        this.viewers.remove(viewer);
        this.cachedAnimatedTextPerPlayer.invalidate(viewer);
    }

    /**
     * @param player the player to check for
     * @return whether the player is currently viewing the hologram
     */
    public final boolean isViewer(@NotNull final Player player) {
        return isViewer(player.getUniqueId());
    }

    /**
     * @param player the uuid of the player to check for
     * @return whether the player is currently viewing the hologram
     */
    public final boolean isViewer(@NotNull final UUID player) {
        return this.viewers.contains(player);
    }

    public final @NotNull HologramData getData() {
        return this.data;
    }

    /**
     * Retrieves the data associated with the hologram and casts it to the specified type.
     *
     * @param <T>   the type of {@code HologramData} to retrieve
     * @param clazz the class of the data type to retrieve; must not be null
     * @return the hologram data cast to the specified type
     */
    @ApiStatus.Experimental
    public final <T extends HologramData> @NotNull T getData(@NotNull Class<T> clazz) {
        return clazz.cast(this.data);
    }

    /**
     * Retrieves the data associated with the hologram, if it can be cast to the specified type.
     *
     * @param <T>   the type of {@code HologramData}
     * @param clazz the class of the data type to retrieve; must not be null
     * @return the hologram data cast to the specified type, or null if the cast fails
     */
    @ApiStatus.Experimental
    public final <T extends HologramData> @Nullable T getDataNullable(@NotNull Class<T> clazz) {
        try {
            return clazz.cast(this.data);
        } catch (ClassCastException ignored) {
            return null;
        }
    }

    /**
     * Consumes the data associated with the hologram if it can be cast to the specified type.
     *
     * @param <T>      the type of {@link HologramData} to consume
     * @param clazz    the class of the data type to consume; must not be null
     * @param consumer the action to perform with the consumed data; must not be null
     */
    @ApiStatus.Experimental
    public final <T extends HologramData> void consumeData(@NotNull Class<T> clazz, @NotNull Consumer<T> consumer) {
        final T data = getDataNullable(clazz);

        if (data != null) {
            consumer.accept(data);
        }
    }

    /**
     * Gets the text shown in the hologram, with lightweight caching to reduce repeated placeholder and color processing.
     * <p>
     * Caching rules:
     * - Cache key: player UUID (or NULL_PLAYER_KEY for non-player specific text)
     * - Cache is invalidated whenever the underlying text changes via the onModify callback.
     * - Static text uses a 1 second TTL. Animated text is translated at the configured text update interval.
     *
     * @param player the player to get the placeholders for, or null if no placeholders should be replaced
     * @return the text shown in the hologram
     */
    public final Component getShownText(@Nullable final Player player) {
        if (!(getData() instanceof TextHologramData textData)) {
            return null;
        }

        RawText raw = getRawText(textData);
        String rawText = raw.text();
        final UUID cacheKey = (player != null) ? player.getUniqueId() : NULL_PLAYER_KEY;

        if (raw.animated()) {
            long elapsed = TimeUnit.NANOSECONDS.toMillis(System.nanoTime() - animationStart);
            int interval = textData.getTextUpdateInterval();
            CachedAnimatedText cached = cachedAnimatedTextPerPlayer.getIfPresent(cacheKey);

            if (cached == null || !cached.rawText().equals(rawText) || (interval > 0 && elapsed - cached.lastUpdate() >= interval)) {
                cached = new CachedAnimatedText(rawText, new AnimatedText(rawText, player), elapsed);
                cachedAnimatedTextPerPlayer.put(cacheKey, cached);
            }

            return cached.text().render(elapsed);
        }

        final Component cached = cachedTextPerPlayer.getIfPresent(cacheKey);
        if (cached != null) {
            return cached;
        }

        if (Bukkit.isStopping()) {
            return MiniMessage.miniMessage().deserialize(rawText);
        }

        final Component translated = PaperColor.handler().translate(rawText, player);
        cachedTextPerPlayer.put(cacheKey, translated);
        return translated;
    }

    /**
     * Clears the cached text for all players. Intended to be invoked via the onModify hook
     * when text-related data changes to prevent stale content from being displayed.
     */
    @ApiStatus.Internal
    public void clearTextCache() {
        cachedTextPerPlayer.invalidateAll();
        cachedAnimatedTextPerPlayer.invalidateAll();
        rawText = new RawText(List.of(), "", false);
    }

    /**
     * Serializes the hologram to a record class for JSON representation.
     * This method is intended for internal use and may be subject to change in future versions.
     *
     * @return an object representing the hologram in a JSON-compatible format
     */
    @ApiStatus.Internal
    public abstract Object toJson();

    protected boolean hasAnimations(TextHologramData textData) {
        return getRawText(textData).animated();
    }

    private RawText getRawText(TextHologramData textData) {
        RawText cached = rawText;
        List<String> lines = textData.getText();
        if (!cached.lines().equals(lines)) {
            synchronized (this) {
                cached = rawText;
                if (!cached.lines().equals(lines)) {
                    List<String> snapshot = Arrays.asList(lines.toArray(String[]::new));
                    String text = String.join("\n", snapshot);
                    cached = new RawText(snapshot, text, AnimatedText.containsAnimation(text));
                    cachedTextPerPlayer.invalidateAll();
                    cachedAnimatedTextPerPlayer.invalidateAll();
                    rawText = cached;
                }
            }
        }

        return cached;
    }

    private record RawText(List<String> lines, String text, boolean animated) {
    }

    private record CachedAnimatedText(String rawText, AnimatedText text, long lastUpdate) {
    }
}
