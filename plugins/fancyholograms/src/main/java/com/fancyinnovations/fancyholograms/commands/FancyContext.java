package com.fancyinnovations.fancyholograms.commands;

import com.fancyinnovations.fancyholograms.config.FHConfiguration;
import com.fancyinnovations.fancyholograms.main.FancyHologramsPlugin;
import com.fancyinnovations.fancyholograms.util.PluginUtils;
import de.oliver.fancyanalytics.logger.ExtendedFancyLogger;
import de.oliver.fancylib.translations.Translator;

/**
 * Shared plugin services for Lamp commands.
 */
public abstract class FancyContext {

    protected final FancyHologramsPlugin plugin;
    protected final FHConfiguration config;
    protected final ExtendedFancyLogger logger;
    protected final Translator translator;

    protected FancyContext() {
        this(FancyHologramsPlugin.get().getFHConfiguration(), FancyHologramsPlugin.get().getFancyLogger());
    }

    protected FancyContext(FHConfiguration config, ExtendedFancyLogger logger) {
        this.plugin = FancyHologramsPlugin.get();
        this.config = config;
        this.logger = logger;
        this.translator = plugin.getTranslator();
    }

    protected boolean isFancyNpcsEnabled() {
        return PluginUtils.isFancyNpcsEnabled();
    }
}
