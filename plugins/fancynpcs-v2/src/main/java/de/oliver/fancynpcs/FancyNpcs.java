package de.oliver.fancynpcs;

import com.fancyinnovations.config.featureflags.FeatureFlag;
import com.fancyinnovations.config.featureflags.FeatureFlagConfig;
import com.google.common.util.concurrent.ThreadFactoryBuilder;
import de.oliver.fancyanalytics.api.FancyAnalyticsAPI;
import de.oliver.fancyanalytics.api.metrics.MetricSupplier;
import de.oliver.fancyanalytics.logger.ExtendedFancyLogger;
import de.oliver.fancyanalytics.logger.LogLevel;
import de.oliver.fancyanalytics.logger.appender.Appender;
import de.oliver.fancyanalytics.logger.appender.ConsoleAppender;
import de.oliver.fancyanalytics.logger.appender.JsonAppender;
import de.oliver.fancyanalytics.logger.properties.ThrowableProperty;
import de.oliver.fancyanalytics.sdk.events.Event;
import de.oliver.fancylib.FancyLib;
import de.oliver.fancylib.Metrics;
import de.oliver.fancylib.VersionConfig;
import de.oliver.fancylib.logging.PluginMiddleware;
import de.oliver.fancylib.serverSoftware.ServerSoftware;
import de.oliver.fancylib.serverSoftware.schedulers.BukkitScheduler;
import de.oliver.fancylib.serverSoftware.schedulers.FancyScheduler;
import de.oliver.fancylib.serverSoftware.schedulers.FoliaScheduler;
import de.oliver.fancylib.translations.Language;
import de.oliver.fancylib.translations.TextConfig;
import de.oliver.fancylib.translations.Translator;
import de.oliver.fancylib.versionFetcher.MasterVersionFetcher;
import de.oliver.fancylib.versionFetcher.VersionFetcher;
import de.oliver.fancynpcs.actions.*;
import de.oliver.fancynpcs.api.FancyNpcsPlugin;
import de.oliver.fancynpcs.api.Npc;
import de.oliver.fancynpcs.api.NpcData;
import de.oliver.fancynpcs.api.NpcManager;
import de.oliver.fancynpcs.api.actions.executor.ActionExecutor;
import de.oliver.fancynpcs.api.skins.SkinData;
import de.oliver.fancynpcs.api.skins.SkinManager;
import de.oliver.fancynpcs.commands.lampCommands.LampCommandManager;
import de.oliver.fancynpcs.commands.oldCommands.CloudCommandManager;
import de.oliver.fancynpcs.listeners.*;
import de.oliver.fancynpcs.skins.SkinManagerImpl;
import de.oliver.fancynpcs.skins.SkinUtils;
import de.oliver.fancynpcs.skins.cache.SkinCacheFile;
import de.oliver.fancynpcs.skins.cache.SkinCacheMemory;
import de.oliver.fancynpcs.skins.mineskin.MineSkinQueue;
import de.oliver.fancynpcs.skins.mojang.MojangQueue;
import de.oliver.fancynpcs.skins.uuidcache.UUIDFileCache;
import de.oliver.fancynpcs.tests.PlaceholderApiEnv;
import de.oliver.fancynpcs.tracker.TurnToPlayerTracker;
import de.oliver.fancynpcs.tracker.VisibilityTracker;
import de.oliver.fancynpcs.utils.OldSkinCacheMigrator;
import de.oliver.fancynpcs.v1_21_11.Npc_1_21_11;
import de.oliver.fancynpcs.v1_21_6.Npc_1_21_6;
import de.oliver.fancynpcs.v1_21_9.Npc_1_21_9;
import de.oliver.fancynpcs.v26_1_1.Npc_26_1_1;
import de.oliver.fancynpcs.v26_2.Npc_26_2;
import de.oliver.fancynpcs.v26_3.Npc_26_3;
import de.oliver.fancynpcs.v26_4.Npc_26_4;
import org.apache.maven.artifact.versioning.ComparableVersion;
import org.bukkit.Bukkit;
import org.bukkit.entity.EntityType;
import org.bukkit.plugin.PluginManager;
import org.bukkit.plugin.java.JavaPlugin;

import java.io.File;
import java.io.IOException;
import java.nio.file.Files;
import java.text.SimpleDateFormat;
import java.util.*;
import java.util.concurrent.Executors;
import java.util.concurrent.ScheduledExecutorService;
import java.util.concurrent.TimeUnit;
import java.util.function.Function;

import static java.util.concurrent.CompletableFuture.supplyAsync;

public class FancyNpcs extends JavaPlugin implements FancyNpcsPlugin {

    public static final FeatureFlag PLAYER_NPCS_FEATURE_FLAG = new FeatureFlag("player-npcs", "Every player can only manage the npcs they have created", false);
    public static final FeatureFlag USE_NATIVE_THREADS_FEATURE_FLAG = new FeatureFlag("use-native-threads", "Use native threads instead of virtual threads.", false);
    public static final FeatureFlag ENABLE_DEBUG_MODE_FEATURE_FLAG = new FeatureFlag("enable-debug-mode", "Enable debug mode", false);
    public static final FeatureFlag ENABLE_FOLIA_VISIBILITY_FIX_FEATURE_FLAG = new FeatureFlag("enable-folia-visibility-fix", "When enabled, all npcs will respawn after 100ms when they should spawn", false);
    public static final FeatureFlag USE_MINECRAFT_USERCACHE_FEATURE_FLAG = new FeatureFlag("use-minecraft-usercache", "Include the content of usercache.json to the username->uuid cache", false);
    public static final FeatureFlag USE_LAMP_COMMANDS_FEATURE_FLAG = new FeatureFlag("use-lamp-commands", "Use commands made with Lamp instead of Cloud (command frameworks)", false);

    private static FancyNpcs instance;
    private final ExtendedFancyLogger fancyLogger;
    private final ScheduledExecutorService npcThread;
    private final FancyScheduler scheduler;
    private final FancyNpcsConfigImpl config;
    private final VersionConfig versionConfig;
    private final FeatureFlagConfig featureFlagConfig;
    private final VersionFetcher versionFetcher;
    private final FancyAnalyticsAPI fancyAnalytics;
    private LampCommandManager lampCommandManager;
    private CloudCommandManager cloudCommandManager;
    private TextConfig textConfig;
    private Translator translator;
    private Function<NpcData, Npc> npcAdapter;
    private NpcManagerImpl npcManager;
    private AttributeManagerImpl attributeManager;
    private SkinManagerImpl skinManager;
    private ActionManagerImpl actionManager;
    private VisibilityTracker visibilityTracker;
    private boolean usingPlotSquared;

    public FancyNpcs() {
        instance = this;

        Appender consoleAppender = new ConsoleAppender("[{loggerName}] ({threadName}) {logLevel}: {message}");
        String date = new SimpleDateFormat("yyyy-MM-dd").format(new Date(System.currentTimeMillis()));
        File logsFile = new File("plugins/FancyNpcs/logs/FN-logs-" + date + ".txt");
        if (!logsFile.exists()) {
            try {
                logsFile.getParentFile().mkdirs();
                logsFile.createNewFile();
            } catch (Exception e) {
                e.printStackTrace();
            }
        }
        JsonAppender jsonAppender = new JsonAppender(false, false, true, logsFile.getPath());
        this.fancyLogger = new ExtendedFancyLogger(
                "FancyNpcs",
                LogLevel.INFO,
                List.of(consoleAppender, jsonAppender),
                List.of(new PluginMiddleware(this))
        );

        this.npcThread = Executors.newSingleThreadScheduledExecutor(
                new ThreadFactoryBuilder()
                        .setNameFormat("FancyNpcs-Npcs")
                        .build()
        );
        this.scheduler = ServerSoftware.isFolia()
                ? new FoliaScheduler(instance)
                : new BukkitScheduler(instance);
        this.config = new FancyNpcsConfigImpl();
        this.versionFetcher = new MasterVersionFetcher(getName());
        this.versionConfig = new VersionConfig(this, versionFetcher);

        fancyAnalytics = new FancyAnalyticsAPI("ca2baf32-1fd2-4baa-a38a-f12ed8ab24a4", "Y7EP2jJjYWExZjdmMDkwNTQ5ZmRbIGUI");
        fancyAnalytics.getConfig().setDisableLogging(true);

        this.featureFlagConfig = new FeatureFlagConfig(this);
    }

    public static FancyNpcs getInstance() {
        return instance;
    }

    @Override
    public void onLoad() {
        // Load feature flags
        featureFlagConfig.addFeatureFlag(PLAYER_NPCS_FEATURE_FLAG);
        featureFlagConfig.addFeatureFlag(USE_NATIVE_THREADS_FEATURE_FLAG);
        featureFlagConfig.addFeatureFlag(ENABLE_DEBUG_MODE_FEATURE_FLAG);
        featureFlagConfig.addFeatureFlag(ENABLE_FOLIA_VISIBILITY_FIX_FEATURE_FLAG);
        featureFlagConfig.addFeatureFlag(USE_MINECRAFT_USERCACHE_FEATURE_FLAG);
        featureFlagConfig.addFeatureFlag(USE_LAMP_COMMANDS_FEATURE_FLAG);
        featureFlagConfig.load();

        if (ENABLE_DEBUG_MODE_FEATURE_FLAG.isEnabled()) {
            fancyLogger.setCurrentLevel(LogLevel.DEBUG);
        }

        String mcVersion = Bukkit.getServer().getMinecraftVersion();

        npcAdapter = switch (mcVersion) {
            case "26.4.1" -> Npc_26_4::new;
            case "26.3" -> Npc_26_3::new;
            case "26.2" -> Npc_26_2::new;
            case "26.1.2" -> Npc_26_1_1::new;
            case "1.21.11" -> Npc_1_21_11::new;
            case "1.21.9", "1.21.10" -> Npc_1_21_9::new;
            case "1.21.7", "1.21.8" -> Npc_1_21_6::new;
            default -> null;
        };

        if (npcAdapter == null) {
            fancyAnalytics.sendEvent(new Event("pluginLoadingWithUnsupportedVersion", new HashMap<>())
                    .withProperty("version", mcVersion)
                    .withProperty("pluginVersion", getPluginMeta().getVersion())
            );

            fancyLogger.error("Unsupported Minecraft server version.");
            getLogger().warning("--------------------------------------------------");
            getLogger().warning("Unsupported Minecraft server version.");
            getLogger().warning("This version of the FancyNpcs plugin does not support this version of Minecraft.");
            getLogger().warning("Disabling the FancyNpcs plugin.");
            getLogger().warning("--------------------------------------------------");
            Bukkit.getPluginManager().disablePlugin(this);
            return;
        }

        npcManager = new NpcManagerImpl(this, npcAdapter);
    }

    @Override
    public void onEnable() {
        if (npcAdapter == null) {
            return;
        }

        new FancyLib(instance); // Initialize FancyLib

        config.reload();

        attributeManager = new AttributeManagerImpl();
        actionManager = new ActionManagerImpl();

        actionManager.registerAction(new MessageAction());
        actionManager.registerAction(new PlayerCommandAction());
        actionManager.registerAction(new PlayerCommandAsOpAction());
        actionManager.registerAction(new ConsoleCommandAction());
        actionManager.registerAction(new SendToServerAction());
        actionManager.registerAction(new WaitAction());
        actionManager.registerAction(new ExecuteRandomActionAction());
        actionManager.registerAction(new BlockUntilDoneAction());
        actionManager.registerAction(new NeedPermissionAction());
        actionManager.registerAction(new NeedItemAction());
        actionManager.registerAction(new PlaySoundAction());
        actionManager.registerAction(new StopAction());
        actionManager.registerAction(new ActionBarAction());
        actionManager.registerAction(new TitleAction());
        actionManager.registerAction(new GiveItemAction());
        actionManager.registerAction(new TakeItemAction());
        actionManager.registerAction(new ClearInventoryAction());
        actionManager.registerAction(new GiveExperienceAction());
        actionManager.registerAction(new HealAction());
        actionManager.registerAction(new FeedAction());
        actionManager.registerAction(new DamageAction());
        actionManager.registerAction(new SetGamemodeAction());
        actionManager.registerAction(new ApplyEffectAction());
        actionManager.registerAction(new NeedExperienceAction());
        actionManager.registerAction(new NeedDistanceAction());
        actionManager.registerAction(new NeedSneakingAction());
        actionManager.registerAction(new NeedItemInHandAction());
        actionManager.registerAction(new NeedPlaceholderAction());
        actionManager.registerAction(new ChanceAction());
        actionManager.registerAction(new TeleportPlayerAction());
        actionManager.registerAction(new StopSoundAction());
        actionManager.registerAction(new SpawnParticleAction());
        actionManager.registerAction(new PlayFireworkAction());
        actionManager.registerAction(new AnimateAction());
        actionManager.registerAction(new LookAtPlayerAction());
        actionManager.registerAction(new SetNpcEquipmentAction());
        actionManager.registerAction(new MoveNpcAction());
        actionManager.registerAction(new NeedMoneyAction());
        actionManager.registerAction(new GiveMoneyAction());
        actionManager.registerAction(new TakeMoneyAction());

        skinManager = new SkinManagerImpl(new UUIDFileCache(), new SkinCacheFile(), new SkinCacheMemory(), MojangQueue.get(), MineSkinQueue.get());
        OldSkinCacheMigrator.migrate();

        textConfig = new TextConfig(
                "#ffcc24", // color to highlight important information
                "gray", // text color for regular messages
                "#81E366",
                "#E3CA66",
                "#E36666",
                "<color:#ba8813>[</color><gradient:#ffae00:#fffb00:#ffae00>FancyNpcs</gradient><color:#ba8813>]</color> <gray>"
        );
        translator = new Translator(textConfig);
        translator.loadLanguages(getDataFolder().getAbsolutePath());
        final Language selectedLanguage = translator.getLanguages().stream()
                .filter(language -> language.getLanguageName().equals(config.getLanguage()))
                .findFirst().orElse(translator.getFallbackLanguage());
        translator.setSelectedLanguage(selectedLanguage);

        versionConfig.load();

        final ComparableVersion currentVersion = new ComparableVersion(versionConfig.getVersion());
        supplyAsync(getVersionFetcher()::fetchNewestVersion)
                .thenApply(Objects::requireNonNull)
                .whenComplete((newest, error) -> {
                    if (error != null || newest.compareTo(currentVersion) <= 0) {
                        return; // could not get the newest version or already on latest
                    }

                    fancyLogger.warn("You are not using the latest version of the FancyNpcs plugin.");
                    getLogger().warning("""
                            
                            -------------------------------------------------------
                            You are not using the latest version of the FancyNpcs plugin.
                            Please update to the newest version (%s).
                            %s
                            -------------------------------------------------------
                            """.formatted(newest, getVersionFetcher().getDownloadUrl()));
                });

        if (!ServerSoftware.isPaper()) {
            fancyLogger.warn("You are not using Paper as server software.");
            getLogger().warning("--------------------------------------------------");
            getLogger().warning("It is recommended to use Paper as server software.");
            getLogger().warning("Because you are not using paper, the plugin");
            getLogger().warning("might not work correctly.");
            getLogger().warning("--------------------------------------------------");
        }

        registerMetrics();
        checkIfPluginVersionUpdated();

        PluginManager pluginManager = Bukkit.getPluginManager();
        usingPlotSquared = pluginManager.isPluginEnabled("PlotSquared");

        // register listeners
        pluginManager.registerEvents((PlayFireworkAction) actionManager.getActionByName("play_firework"), instance);
        pluginManager.registerEvents(new PlayerJoinListener(), instance);
        pluginManager.registerEvents(new PlayerQuitListener(), instance);
        pluginManager.registerEvents(new PlayerTeleportListener(), instance);
        pluginManager.registerEvents(new PlayerChangedWorldListener(), instance);
        pluginManager.registerEvents(skinManager, instance);
        pluginManager.registerEvents(new PlayerLoadedListener(), this);

        pluginManager.registerEvents(new PlayerUseUnknownEntityListener(), instance);

        if (PLAYER_NPCS_FEATURE_FLAG.isEnabled()) {
            pluginManager.registerEvents(new PlayerNpcsListener(), instance);
        }

        // using bungee plugin channel
        getServer().getMessenger().registerOutgoingPluginChannel(this, "BungeeCord");

        // load config
        scheduler.runTaskLater(null, 20L * 5, () -> npcManager.loadNpcs());

        visibilityTracker = new VisibilityTracker();

        npcThread.scheduleAtFixedRate(new TurnToPlayerTracker(), 0, (config.getTurnToPlayerTrackerInterval() * 50L), TimeUnit.MILLISECONDS);
        npcThread.scheduleAtFixedRate(visibilityTracker, 0, (config.getNpcUpdateVisibilityInterval() * 50L), TimeUnit.MILLISECONDS);

        int autosaveInterval = config.getAutoSaveInterval();
        if (config.isEnableAutoSave() && config.getAutoSaveInterval() > 0) {
            scheduler.runTaskTimerAsynchronously(60L * 20L, autosaveInterval * 60L * 20L, () -> npcManager.saveNpcs(false));
        }

        int npcUpdateInterval = config.getNpcUpdateInterval();
        npcThread.scheduleAtFixedRate(() -> {
            final List<Npc> npcs = new ArrayList<>(npcManager.getAllNpcs());
            for (final Npc npc : npcs) {
                try {
                    boolean shouldUpdate = npc.getData().getDisplayName() != null && !npc.getData().getDisplayName().isBlank() && SkinUtils.isPlaceholder(npc.getData().getDisplayName());

                    if (npc.getData().getSkinData() != null) {
                        final String skinID = npc.getData().getSkinData().getIdentifier();
                        if (!skinID.isEmpty() && SkinUtils.isPlaceholder(skinID)) {
                            final SkinData skinData = skinManager.getByIdentifier(skinID, npc.getData().getSkinData().getVariant());
                            skinData.setIdentifier(skinID);
                            npc.getData().setSkinData(skinData);
                            shouldUpdate = true;
                        }
                    }

                    if (shouldUpdate) {
                        npc.removeForAll();
                        npc.create();
                        npc.spawnForAll();
                    }
                } catch (final Throwable thr) {
                    fancyLogger.error("An error occurred while updating '" + npc.getData().getName() + "' NPC.", ThrowableProperty.of(thr));
                }
            }
        }, 30, npcUpdateInterval, TimeUnit.SECONDS);

        if (config.isRegisterCommands()) {
            if (USE_LAMP_COMMANDS_FEATURE_FLAG.isEnabled()) {
                lampCommandManager = new LampCommandManager(this);
                fancyLogger.info("Lamp commands have been registered.");
            } else {
                cloudCommandManager = new CloudCommandManager(this, false)
                        .registerArguments()
                        .registerExceptionHandlers()
                        .registerCommands();
                fancyLogger.info("Cloud commands have been registered.");
            }
        } else {
            getLogger().warning("Commands and related components have not been registered. This can be changed by setting 'register_commands' to true, and restarting the server.");
        }

        if (ENABLE_DEBUG_MODE_FEATURE_FLAG.isEnabled() && Bukkit.getPluginManager().isPluginEnabled("PlaceholderAPI")) {
            PlaceholderApiEnv.registerPlaceholders();
        }

        fancyLogger.info("FancyNpcs (" + versionConfig.getVersion() + ") has been enabled.");
    }

    @Override
    public void onDisable() {
        ActionExecutor.cancelAll();

        getServer().getMessenger().unregisterOutgoingPluginChannel(this);
        if (npcManager != null) {
            npcManager.saveNpcs(true);
        }

        fancyLogger.info("FancyNpcs has been disabled.");
    }

    private void registerMetrics() {
        Metrics metrics = new Metrics(this, 17543);
        metrics.addCustomChart(new Metrics.SingleLineChart("total_npcs", () -> npcManager.getAllNpcs().size()));
        metrics.addCustomChart(new Metrics.SimplePie("update_notifications", () -> config.isMuteVersionNotification() ? "No" : "Yes"));
        metrics.addCustomChart(new Metrics.SimplePie("using_development_build", () -> versionConfig.isDevelopmentBuild() ? "Yes" : "No"));

        fancyAnalytics.registerMinecraftPluginMetrics(instance);
        fancyAnalytics.getExceptionHandler().registerLogger(getLogger());
        fancyAnalytics.getExceptionHandler().registerLogger(Bukkit.getLogger());
        fancyAnalytics.getExceptionHandler().registerLogger(fancyLogger);

        fancyAnalytics.registerStringMetric(new MetricSupplier<>("commit_hash", () -> versionConfig.getCommitHash().substring(0, 7)));


        fancyAnalytics.registerStringMetric(new MetricSupplier<>("server_size", () -> {
            long onlinePlayers = Bukkit.getOnlinePlayers().size();

            if (onlinePlayers == 0) {
                return "empty";
            }

            if (onlinePlayers <= 25) {
                return "small";
            }

            if (onlinePlayers <= 100) {
                return "medium";
            }

            if (onlinePlayers <= 500) {
                return "large";
            }

            return "very_large";
        }));

        fancyAnalytics.registerNumberMetric(new MetricSupplier<>("amount_npcs", () -> (double) npcManager.getAllNpcs().size()));
        fancyAnalytics.registerStringMetric(new MetricSupplier<>("enabled_update_notifications", () -> config.isMuteVersionNotification() ? "false" : "true"));
        fancyAnalytics.registerStringMetric(new MetricSupplier<>("enabled_player_npcs_fflag", () -> PLAYER_NPCS_FEATURE_FLAG.isEnabled() ? "true" : "false"));
        fancyAnalytics.registerStringMetric(new MetricSupplier<>("using_development_build", () -> versionConfig.isDevelopmentBuild() ? "true" : "false"));
        fancyAnalytics.registerStringMetric(new MetricSupplier<>("language", () -> translator.getSelectedLanguage().getLanguageCode()));

        fancyAnalytics.registerNumberMetric(new MetricSupplier<>("avg_interaction_cooldown", () -> {
            double sum = 0;
            int count = 0;
            for (Npc npc : npcManager.getAllNpcs()) {
                if (npc.getData().getInteractionCooldown() > 0) {
                    sum += npc.getData().getInteractionCooldown();
                    count++;
                }
            }

            if (count == 0) {
                return 0.0;
            }

            return sum / count;
        }));

        fancyAnalytics.registerNumberMetric(new MetricSupplier<>("amount_npcs_interaction_cooldown_longer_than_5min", () -> {
            long count = npcManager.getAllNpcs().stream()
                    .filter(npc -> npc.getData().getInteractionCooldown() > 300)
                    .count();

            return (double) count;
        }));

        fancyAnalytics.registerNumberMetric(new MetricSupplier<>("amount_non_persistent_npcs", () -> {
            long count = npcManager.getAllNpcs().stream()
                    .filter(npc -> !npc.isSaveToFile())
                    .count();

            return (double) count;
        }));

        fancyAnalytics.registerNumberMetric(new MetricSupplier<>("amount_not_player_npcs", () -> {
            long count = npcManager.getAllNpcs().stream()
                    .filter(npc -> npc.getData().getType() != EntityType.PLAYER)
                    .count();

            return (double) count;
        }));

        fancyAnalytics.registerStringArrayMetric(new MetricSupplier<>("npc_type", () -> {
            return npcManager.getAllNpcs().stream()
                    .map(npc -> npc.getData().getType().name())
                    .toArray(String[]::new);
        }));


        fancyAnalytics.registerNumberMetric(new MetricSupplier<>("amount_npcs_having_attributes", () -> {
            long count = npcManager.getAllNpcs().stream()
                    .filter(npc -> !npc.getData().getAttributes().isEmpty())
                    .count();

            return (double) count;
        }));

        fancyAnalytics.registerNumberMetric(new MetricSupplier<>("amount_npc_actions", () -> {
            long count = 0;

            for (Npc npc : npcManager.getAllNpcs()) {
                count += npc.getData().getActions().size();
            }

            return (double) count;
        }));


        fancyAnalytics.initialize();
    }

    private void checkIfPluginVersionUpdated() {
        String currentVersion = versionConfig.getVersion();
        String lastVersion = "N/A";

        File versionFile = new File(getDataFolder(), "version.yml");
        if (!versionFile.exists()) {
            try {
                Files.write(versionFile.toPath(), currentVersion.getBytes());
            } catch (IOException e) {
                fancyLogger.warn("Could not write version file.");
                return;
            }
        } else {
            try {
                lastVersion = new String(Files.readAllBytes(versionFile.toPath()));
            } catch (IOException e) {
                fancyLogger.warn("Could not read version file.");
                return;
            }
        }

        if (!lastVersion.equals(currentVersion)) {
            fancyLogger.info("Plugin has been updated from version " + lastVersion + " to " + currentVersion + ".");
            fancyAnalytics.sendEvent(
                    new Event("PluginVersionUpdated", new HashMap<>())
                            .withProperty("from", lastVersion)
                            .withProperty("to", currentVersion)
                            .withProperty("commit_hash", versionConfig.getCommitHash())
                            .withProperty("channel", versionConfig.getChannel())
                            .withProperty("platform", versionConfig.getPlatform())
            );

            try {
                Files.write(versionFile.toPath(), currentVersion.getBytes());
            } catch (IOException e) {
                fancyLogger.warn("Could not write version file.");
            }
        }
    }

    @Override
    public Thread newThread(String name, Runnable runnable) {
        if (USE_NATIVE_THREADS_FEATURE_FLAG.isEnabled()) {
            return new Thread(runnable, name);
        }

        return Thread.ofVirtual().name(name).unstarted(runnable);
    }

    @Override
    public ExtendedFancyLogger getFancyLogger() {
        return fancyLogger;
    }

    @Override
    public ScheduledExecutorService getNpcThread() {
        return npcThread;
    }

    @Override
    public Function<NpcData, Npc> getNpcAdapter() {
        return npcAdapter;
    }

    @Override
    public FancyScheduler getScheduler() {
        return scheduler;
    }

    public NpcManagerImpl getNpcManagerImpl() {
        return npcManager;
    }

    @Override
    public NpcManager getNpcManager() {
        return npcManager;
    }

    @Override
    public AttributeManagerImpl getAttributeManager() {
        return attributeManager;
    }

    @Override
    public SkinManager getSkinManager() {
        return skinManager;
    }

    public SkinManagerImpl getSkinManagerImpl() {
        return skinManager;
    }

    @Override
    public ActionManagerImpl getActionManager() {
        return actionManager;
    }

    @Override
    public FancyNpcsConfigImpl getFancyNpcConfig() {
        return config;
    }

    public VersionConfig getVersionConfig() {
        return versionConfig;
    }

    @Override
    public Translator getTranslator() {
        return translator;
    }

    @Override
    public void registerCommand(Object command) {
        if (cloudCommandManager != null) {
            cloudCommandManager.getAnnotationParser().parse(command);
        }

        if (USE_LAMP_COMMANDS_FEATURE_FLAG.isEnabled() && lampCommandManager != null) {
            lampCommandManager.register(command);
        }
    }

    public TextConfig getTextConfig() {
        return textConfig;
    }

    @Override
    public FeatureFlagConfig getFeatureFlagConfig() {
        return featureFlagConfig;
    }

    public VersionFetcher getVersionFetcher() {
        return versionFetcher;
    }

    public FancyAnalyticsAPI getFancyAnalytics() {
        return fancyAnalytics;
    }

    public VisibilityTracker getVisibilityTracker() {
        return visibilityTracker;
    }

    public boolean isUsingPlotSquared() {
        return usingPlotSquared;
    }

    @Override
    public JavaPlugin getPlugin() {
        return instance;
    }
}
