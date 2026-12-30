package com.fancyinnovations.fancyholograms.main;

import com.fancyinnovations.fancyholograms.animation.AnimationScheduler;
import com.fancyinnovations.fancyholograms.api.FancyHolograms;
import com.fancyinnovations.fancyholograms.api.HologramConfiguration;
import com.fancyinnovations.fancyholograms.api.HologramController;
import com.fancyinnovations.fancyholograms.api.data.HologramData;
import com.fancyinnovations.fancyholograms.api.hologram.Hologram;
import com.fancyinnovations.fancyholograms.api.trait.HologramTraitRegistry;
import com.fancyinnovations.fancyholograms.backup.BackupService;
import com.fancyinnovations.fancyholograms.commands.conditions.HologramTraitCondition;
import com.fancyinnovations.fancyholograms.commands.conditions.HologramTypeCondition;
import com.fancyinnovations.fancyholograms.commands.fancyholograms.*;
import com.fancyinnovations.fancyholograms.commands.hologram.*;
import com.fancyinnovations.fancyholograms.commands.hologram.edit.*;
import com.fancyinnovations.fancyholograms.commands.traits.AnimationTraitCMD;
import com.fancyinnovations.fancyholograms.commands.traits.FileContentTraitCMD;
import com.fancyinnovations.fancyholograms.commands.traits.InteractionTraitCMD;
import com.fancyinnovations.fancyholograms.commands.traits.MultiplePagesTraitCMD;
import com.fancyinnovations.fancyholograms.commands.types.*;
import com.fancyinnovations.fancyholograms.config.FHConfiguration;
import com.fancyinnovations.fancyholograms.controller.HologramControllerImpl;
import com.fancyinnovations.fancyholograms.hologram.HologramImpl;
import com.fancyinnovations.fancyholograms.listeners.*;
import com.fancyinnovations.fancyholograms.metrics.FHMetrics;
import com.fancyinnovations.fancyholograms.registry.HologramRegistryImpl;
import com.fancyinnovations.fancyholograms.storage.HologramStorage;
import com.fancyinnovations.fancyholograms.storage.StorageMigrator;
import com.fancyinnovations.fancyholograms.storage.json.JsonStorage;
import com.fancyinnovations.fancyholograms.template.HologramTemplate;
import com.fancyinnovations.fancyholograms.template.HologramTemplateService;
import com.fancyinnovations.fancyholograms.trait.HologramTraitRegistryImpl;
import com.fancyinnovations.fancyholograms.trait.builtin.AnimationTrait;
import com.fancyinnovations.fancyholograms.trait.builtin.DebugTrait;
import com.fancyinnovations.fancyholograms.trait.builtin.FileContentTrait;
import com.fancyinnovations.fancyholograms.trait.builtin.InteractionTrait;
import com.fancyinnovations.fancyholograms.trait.builtin.MultiplePagesTrait;
import com.fancyinnovations.fancyholograms.util.PluginUtils;
import com.google.common.util.concurrent.ThreadFactoryBuilder;
import com.google.gson.Gson;
import de.oliver.fancyanalytics.logger.ExtendedFancyLogger;
import de.oliver.fancyanalytics.logger.LogLevel;
import de.oliver.fancyanalytics.logger.appender.Appender;
import de.oliver.fancyanalytics.logger.appender.ConsoleAppender;
import de.oliver.fancyanalytics.logger.appender.JsonAppender;
import de.oliver.fancyanalytics.logger.properties.ThrowableProperty;
import de.oliver.fancylib.FancyLib;
import de.oliver.fancylib.VersionConfig;
import de.oliver.fancylib.duration.FancyDuration;
import de.oliver.fancylib.logging.PluginMiddleware;
import de.oliver.fancylib.serverSoftware.ServerSoftware;
import de.oliver.fancylib.translations.Language;
import de.oliver.fancylib.translations.TextConfig;
import de.oliver.fancylib.translations.Translator;
import de.oliver.fancylib.versionFetcher.MasterVersionFetcher;
import de.oliver.fancylib.versionFetcher.VersionFetcher;
import de.oliver.fancysitula.api.IFancySitula;
import de.oliver.fancysitula.api.utils.ServerVersion;
import org.apache.maven.artifact.versioning.ComparableVersion;
import org.bukkit.Bukkit;
import org.bukkit.Color;
import org.bukkit.plugin.java.JavaPlugin;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;
import revxrsal.commands.Lamp;
import revxrsal.commands.bukkit.BukkitLamp;
import revxrsal.commands.bukkit.actor.BukkitCommandActor;

import java.io.File;
import java.io.IOException;
import java.text.SimpleDateFormat;
import java.util.Collection;
import java.util.Date;
import java.util.List;
import java.util.Objects;
import java.util.concurrent.*;
import java.util.function.Function;

import static java.util.concurrent.CompletableFuture.supplyAsync;

public class FancyHologramsPlugin extends JavaPlugin implements FancyHolograms {

    public static final Gson GSON = new Gson();

    private static @Nullable FancyHologramsPlugin INSTANCE;

    private final ExtendedFancyLogger fancyLogger;

    private final FHMetrics metrics;

    private final VersionFetcher versionFetcher;
    private final VersionConfig versionConfig;

    private final ScheduledThreadPoolExecutor hologramThread;
    private final ExecutorService storageThread;

    private final FHConfiguration configuration;
    private final Translator translator;

    private Function<HologramData, Hologram> hologramFactory;

    private JsonStorage storage;
    private HologramRegistryImpl registry;
    private HologramControllerImpl controller;
    private HologramTraitRegistryImpl traitRegistry;
    private AnimationScheduler animationScheduler;

    private HologramTemplateService templateService;

    private BackupService backupService;
    private Lamp<BukkitCommandActor> lamp;

    public FancyHologramsPlugin() {
        INSTANCE = this;

        Appender consoleAppender = new ConsoleAppender("[{loggerName}] ({threadName}) {logLevel}: {message}");
        String date = new SimpleDateFormat("yyyy-MM-dd").format(new Date(System.currentTimeMillis()));
        File logsFile = new File("plugins/FancyHolograms/logs/FH-logs-" + date + ".txt");
        if (!logsFile.exists()) {
            try {
                logsFile.getParentFile().mkdirs();
                logsFile.createNewFile();
            } catch (Exception e) {
                e.printStackTrace();
            }
        }
        JsonAppender jsonAppender = new JsonAppender(false, false, true, logsFile.getPath());
        fancyLogger = new ExtendedFancyLogger(
                "FancyHolograms",
                LogLevel.INFO,
                List.of(consoleAppender, jsonAppender),
                List.of(new PluginMiddleware(this))
        );

        versionFetcher = new MasterVersionFetcher("FancyHolograms");
        versionConfig = new VersionConfig(this, versionFetcher);

        metrics = new FHMetrics();

        hologramThread = new ScheduledThreadPoolExecutor(
                1,
                new ThreadFactoryBuilder()
                        .setNameFormat("FancyHolograms-Hologram")
                        .setUncaughtExceptionHandler((t, e) -> getFancyLogger()
                                .error("Thread " + t.getName() + " crashed", ThrowableProperty.of(e)))
                        .build()
        );
        hologramThread.setRemoveOnCancelPolicy(true);
        hologramThread.setExecuteExistingDelayedTasksAfterShutdownPolicy(false);

        storageThread = Executors.newSingleThreadExecutor(
                new ThreadFactoryBuilder()
                        .setDaemon(true)
                        .setPriority(Thread.MIN_PRIORITY + 1)
                        .setNameFormat("FancyHolograms-Storage")
                        .setUncaughtExceptionHandler((t, e) -> getFancyLogger()
                                .error("Thread " + t.getName() + " crashed", ThrowableProperty.of(e)))
                        .build()
        );

        configuration = new FHConfiguration();

        translator = new Translator(
                new TextConfig(
                        "#ffcc24", // color to highlight important information
                        "gray", // text color for regular messages
                        "#81E366",
                        "#E3CA66",
                        "#E36666",
                        "<color:#ba8813>[</color><gradient:#ffae00:#fffb00:#ffae00>FancyHolograms</gradient><color:#ba8813>]</color> <gray>"
                )
        );
    }

    public static @NotNull FancyHologramsPlugin get() {
        return Objects.requireNonNull(INSTANCE, "plugin is not initialized");
    }

    public static boolean canGet() {
        return INSTANCE != null;
    }

    @Override
    public void onLoad() {
        configuration.init();

        LogLevel logLevel;
        try {
            logLevel = LogLevel.valueOf(configuration.getLogLevel());
        } catch (IllegalArgumentException e) {
            logLevel = LogLevel.INFO;
        }
        fancyLogger.setCurrentLevel(logLevel);
        IFancySitula.LOGGER.setCurrentLevel(logLevel);

        storage = new JsonStorage();
        registry = new HologramRegistryImpl();
        controller = new HologramControllerImpl();
        traitRegistry = new HologramTraitRegistryImpl();
        animationScheduler = new AnimationScheduler(hologramThread, fancyLogger);

        templateService = new HologramTemplateService();

        backupService = new BackupService();

        if (!ServerSoftware.isPaper()) {
            fancyLogger.warn("""
                    --------------------------------------------------
                    It is recommended to use Paper as server software.
                    Because you are not using paper, the plugin
                    might not work correctly.
                    --------------------------------------------------
                    """);
        }

        if (ServerVersion.isVersionSupported(Bukkit.getMinecraftVersion())) {
            hologramFactory = HologramImpl::new;
        } else {
            fancyLogger.warn("""
                    --------------------------------------------------
                    Unsupported minecraft server version.
                    Please update the server to one of (%s).
                    Disabling the FancyHolograms plugin.
                    --------------------------------------------------
                    """.formatted(String.join(" / ", ServerVersion.getSupportedVersions())));
            Bukkit.getPluginManager().disablePlugin(this);
            return;
        }

        translator.loadLanguages(getDataFolder().getAbsolutePath());
        final Language selectedLanguage = translator.getLanguages().stream()
                .filter(language -> language.getLanguageName().equals(configuration.getLanguage()))
                .findFirst().orElse(translator.getFallbackLanguage());
        translator.setSelectedLanguage(selectedLanguage);

        fancyLogger.info("Successfully loaded FancyHolograms version %s".formatted(getDescription().getVersion()));
    }

    @Override
    public void onEnable() {
        new FancyLib(INSTANCE);

        if (configuration.isRegisterCommands()) {
            registerCommands();
        }

        registerListeners();

        versionConfig.load();
        if (!configuration.areVersionNotificationsMuted()) {
            checkForNewerVersion();
        }
        if (versionConfig.isDevelopmentBuild()) {
            fancyLogger.warn("""
                    
                    --------------------------------------------------
                    You are using a development build of FancyHolograms.
                    Please be aware that there might be bugs in this version.
                    If you find any bugs, please report them on our discord server (https://discord.gg/ZUgYCEJUEx).
                    Read more about the risks of using a development build here: https://fancyinnovations.com/docs/general/development-guidelines/versioning#build
                    --------------------------------------------------
                    """);
        }

        metrics.register();
        metrics.registerLegacy();
        metrics.checkIfPluginVersionUpdated();

        registerTraits();
        templateService.load();
        new StorageMigrator().migrate();
        loadHolograms();

        controller.initRefreshTask();
        controller.initUpdateTask();
        startAutosave(configuration, hologramThread, this::savePersistentHolograms);

        fancyLogger.info("Successfully enabled FancyHolograms version %s".formatted(getDescription().getVersion()));
    }

    public void startAutosave(HologramConfiguration configuration, ScheduledExecutorService scheduler, Runnable save) {
        if (!configuration.isAutosaveEnabled()) {
            return;
        }

        int interval = configuration.getAutosaveInterval();
        if (interval <= 0) {
            fancyLogger.warn("Autosave disabled because the interval must be greater than zero minutes");
            return;
        }

        scheduler.scheduleWithFixedDelay(save, interval, interval, TimeUnit.MINUTES);
    }

    @Override
    public void onDisable() {
        try {
            saveAndUnloadHolograms();
        } finally {
            if (animationScheduler != null) {
                animationScheduler.shutdown();
            }
            hologramThread.shutdown();
            storageThread.shutdown();
            INSTANCE = null;
        }

        fancyLogger.info("Successfully disabled FancyHolograms version %s".formatted(getDescription().getVersion()));
    }

    private void registerTraits() {
        traitRegistry.register(DebugTrait.class);
        traitRegistry.register(MultiplePagesTrait.class);
        traitRegistry.register(FileContentTrait.class);
        traitRegistry.register(AnimationTrait.class);

        if (PluginUtils.isFancyNpcsEnabled()) {
            traitRegistry.register(InteractionTrait.class);
        }
    }

    private void registerCommands() {
        Lamp.Builder<BukkitCommandActor> lampBuilder = BukkitLamp
                .builder(this);

        // conditions
        lampBuilder
                .commandCondition(HologramTypeCondition.INSTANCE)
                .commandCondition(HologramTraitCondition.INSTANCE);

        // parameter types
        lampBuilder.parameterTypes(builder -> {
            builder.addParameterType(Hologram.class, HologramCommandType.INSTANCE);
            builder.addParameterType(HologramTemplate.class, TemplateCommandType.INSTANCE);
            builder.addParameterType(HologramTraitRegistry.TraitInfo.class, TraitCommandType.INSTANCE);
            builder.addParameterType(de.oliver.fancylib.colors.GlowingColor.class, GlowingColorCommandType.INSTANCE);
            builder.addParameterType(FancyDuration.class, DurationCommandType.INSTANCE);
            builder.addParameterType(Color.class, ColorCommandType.INSTANCE);
        });

        // exception handler
        lampBuilder.exceptionHandler(new FancyHologramsExceptionHandler(getTranslator()));

        lamp = lampBuilder.build();

        // fancyholograms commands
        lamp.register(VersionCMD.INSTANCE);
        lamp.register(ConfigCMD.INSTANCE);
        lamp.register(StorageCMD.INSTANCE);
        lamp.register(BackupCMD.INSTANCE);
        lamp.register(ConvertCMD.INSTANCE);
        if (configuration.isDebugModeEnabled()) {
            lamp.register(RunTestsCMD.INSTANCE);
        }

        // hologram commands
        lamp.register(CreateCMD.INSTANCE);
        lamp.register(TemplateCMD.INSTANCE);
        lamp.register(SelectCMD.INSTANCE);
        lamp.register(TraitCMD.INSTANCE);
        lamp.register(MoveUpCMD.INSTANCE);
        lamp.register(MoveDownCMD.INSTANCE);
        lamp.register(SwapLinesCMD.INSTANCE);
        lamp.register(GlowingCMD.INSTANCE);
        lamp.register(RotationCMD.INSTANCE);
        lamp.register(UpdateTextIntervalCMD.INSTANCE);
        lamp.register(BackgroundCMD.INSTANCE);
        lamp.register(BillboardCMD.INSTANCE);
        lamp.register(BlockCMD.INSTANCE);
        lamp.register(BlockStateCMD.INSTANCE);
        lamp.register(BrightnessCMD.INSTANCE);
        lamp.register(CenterCMD.INSTANCE);
        lamp.register(CopyCMD.INSTANCE);
        lamp.register(InfoCMD.INSTANCE);
        lamp.register(ListCMD.INSTANCE);
        lamp.register(NearbyCMD.INSTANCE);
        lamp.register(RemoveCMD.INSTANCE);
        lamp.register(TeleportCMD.INSTANCE);
        lamp.register(MoveHereCMD.INSTANCE);
        lamp.register(MoveToCMD.INSTANCE);
        lamp.register(ItemCMD.INSTANCE);
        lamp.register(LinkWithNpcCMD.INSTANCE);
        lamp.register(UnlinkWithNpcCMD.INSTANCE);
        lamp.register(ScaleCMD.INSTANCE);
        lamp.register(SeeThroughCMD.INSTANCE);
        lamp.register(ShadowRadiusCMD.INSTANCE);
        lamp.register(ShadowStrengthCMD.INSTANCE);
        lamp.register(LineWidthCMD.INSTANCE);
        lamp.register(TextAlignmentCMD.INSTANCE);
        lamp.register(TextShadowCMD.INSTANCE);
        lamp.register(TextOpacityCMD.INSTANCE);
        lamp.register(TranslateCMD.INSTANCE);
        lamp.register(VisibilityCMD.INSTANCE);
        lamp.register(VisibilityDistanceCMD.INSTANCE);
        lamp.register(AddLineCMD.INSTANCE);
        lamp.register(SetLineCMD.INSTANCE);
        lamp.register(RemoveLineCMD.INSTANCE);
        lamp.register(AddLineBeforeCMD.INSTANCE);
        lamp.register(AddLineAfterCMD.INSTANCE);

        // hologram trait commands
        lamp.register(MultiplePagesTraitCMD.INSTANCE);
        lamp.register(FileContentTraitCMD.INSTANCE);
        lamp.register(AnimationTraitCMD.INSTANCE);

        if (PluginUtils.isFancyNpcsEnabled()) {
            lamp.register(InteractionTraitCMD.INSTANCE);
        }
    }

    private void registerListeners() {
        getServer().getPluginManager().registerEvents(new PlayerListener(this), this);
        getServer().getPluginManager().registerEvents(new WorldLoadedListener(), this);
        getServer().getPluginManager().registerEvents(new PlayerLoadedListener(), this);

        if (PluginUtils.isFancyNpcsEnabled()) {
            getServer().getPluginManager().registerEvents(new NpcListener(this), this);
        }

        if (PluginUtils.isFloodgateEnabled()) {
            getServer().getPluginManager().registerEvents(new BedrockPlayerListener(), this);
        }
    }

    private void checkForNewerVersion() {
        final ComparableVersion current = new ComparableVersion(versionConfig.getVersion());

        supplyAsync(getVersionFetcher()::fetchNewestVersion).thenApply(Objects::requireNonNull).whenComplete((newest, error) -> {
            if (error != null || newest.compareTo(current) <= 0) {
                return; // could not get the newest version or already on latest
            }

            fancyLogger.warn("""
                    
                    -------------------------------------------------------
                    You are not using the latest version of the FancyHolograms plugin.
                    Please update to the newest version (%s).
                    %s
                    -------------------------------------------------------
                    """.formatted(newest, getVersionFetcher().getDownloadUrl()));
        });
    }

    private void loadHolograms() {
        for (HologramData data : storage.loadAll()) {
            try {
                Hologram hologram = hologramFactory.apply(data);
                registry.register(hologram);
            } catch (RuntimeException | LinkageError e) {
                fancyLogger.error(
                        "Could not register " + data.getName() + " from " + data.getFilePath() + ".json",
                        ThrowableProperty.of(e)
                );
            }
        }

        registry.notifyLoaded();
    }

    private void saveAndUnloadHolograms() {
        if (registry == null) {
            return;
        }

        synchronized (storage) {
            savePersistentHolograms();
            List<Hologram> holograms = List.copyOf(registry.getAll());
            registry.unloadAll();
            registry.notifyUnloaded(holograms);
        }
    }

    public boolean savePersistentHolograms() {
        synchronized (storage) {
            List<HologramData> holograms = registry.getAllPersistent().stream()
                    .map(Hologram::getData)
                    .toList();

            try {
                storage.saveBatchStrict(holograms);
                return true;
            } catch (IOException e) {
                fancyLogger.error(e.getMessage(), ThrowableProperty.of(e));
                return false;
            }
        }
    }

    public boolean reloadHolograms() {
        synchronized (storage) {
            if (!JsonStorage.DATA_DIR.isDirectory() && !registry.getAllPersistent().isEmpty()) {
                fancyLogger.error("Storage reload cancelled. Missing hologram directory: " + JsonStorage.DATA_DIR);
                return false;
            }

            // Validate every file before removing any live holograms.
            Collection<HologramData> data;
            try {
                data = storage.loadAllStrict();
            } catch (IOException e) {
                fancyLogger.error("Storage reload cancelled. " + e.getMessage(), ThrowableProperty.of(e));
                return false;
            }

            List<Hologram> previousHolograms = List.copyOf(registry.getAll());
            try {
                registry.unloadAll();
                registry.registerAll(data);
            } catch (RuntimeException | LinkageError e) {
                fancyLogger.error("Could not reload holograms, restoring previous state", ThrowableProperty.of(e));
                registry.unloadAll();
                registry.restorePrevious(previousHolograms);
                return false;
            }

            registry.notifyUnloaded(previousHolograms);
            registry.notifyLoaded();
            return true;
        }
    }

    @Override
    public JavaPlugin getPlugin() {
        return INSTANCE;
    }

    @Override
    public ExtendedFancyLogger getFancyLogger() {
        return fancyLogger;
    }

    public FHMetrics getMetrics() {
        return metrics;
    }

    public @NotNull VersionFetcher getVersionFetcher() {
        return versionFetcher;
    }

    public @NotNull VersionConfig getVersionConfig() {
        return versionConfig;
    }

    @Override
    public HologramController getController() {
        return controller;
    }

    public HologramControllerImpl getControllerImpl() {
        return controller;
    }

    @Override
    public HologramRegistryImpl getRegistry() {
        return registry;
    }

    @Override
    public HologramTraitRegistryImpl getTraitRegistry() {
        return traitRegistry;
    }

    public AnimationScheduler getAnimationScheduler() {
        return animationScheduler;
    }

    @Override
    public HologramConfiguration getHologramConfiguration() {
        return configuration;
    }

    @Override
    public Function<HologramData, Hologram> getHologramFactory() {
        return hologramFactory;
    }

    public HologramStorage getStorage() {
        return storage;
    }

    public HologramTemplateService getTemplateService() {
        return templateService;
    }

    public BackupService getBackupService() {
        return backupService;
    }

    public @Nullable Lamp<BukkitCommandActor> getLamp() {
        return lamp;
    }

    @Override
    public ScheduledExecutorService getHologramThread() {
        return hologramThread;
    }

    public ExecutorService getStorageThread() {
        return this.storageThread;
    }

    public FHConfiguration getFHConfiguration() {
        return configuration;
    }

    public Translator getTranslator() {
        return translator;
    }
}
