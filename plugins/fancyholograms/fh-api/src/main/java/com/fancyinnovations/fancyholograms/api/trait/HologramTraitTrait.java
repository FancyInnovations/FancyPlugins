package com.fancyinnovations.fancyholograms.api.trait;

import com.fancyinnovations.fancyholograms.api.events.HologramTraitAttachedEvent;
import de.oliver.fancyanalytics.logger.properties.ThrowableProperty;
import org.bukkit.entity.Player;
import org.jetbrains.annotations.ApiStatus;

import java.util.List;
import java.util.Objects;
import java.util.Set;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.concurrent.CopyOnWriteArraySet;
import java.util.stream.Stream;

@HologramTraitClass(traitName = "trait_trait")
public class HologramTraitTrait extends HologramTrait {

    private final List<HologramTrait> traits = new CopyOnWriteArrayList<>();
    private final Set<String> unavailableTraitNames = new CopyOnWriteArraySet<>();
    private State state = State.ATTACHED;

    public void addTrait(HologramTrait trait) {
        Objects.requireNonNull(trait, "trait");
        String name = trait.getName();
        if (hologram != null && !new HologramTraitAttachedEvent(hologram, trait, false).callEvent()) {
            return;
        }

        // Only expose a new trait to updates and saves after initialization succeeds
        synchronized (this) {
            if (hologram != null) {
                trait.attachHologram(hologram, state);
            }
            traits.add(trait);
            unavailableTraitNames.remove(name);
        }
    }

    public void addTrait(Class<? extends HologramTrait> trait) {
        try {
            HologramTrait newTrait = trait.getConstructor().newInstance();
            addTrait(newTrait);
        } catch (ReflectiveOperationException e) {
            logger.error("Failed to instantiate trait " + trait.getSimpleName(), ThrowableProperty.of(e));
        }
    }

    public synchronized void removeTrait(HologramTrait trait) {
        if (!traits.remove(trait)) {
            logger.warn("Trait " + trait.getClass().getSimpleName() + " not found in hologram " + hologram.getData().getName());
            return;
        }

        if (state == State.REGISTERED) {
            trait.onUnregister();
            logger.debug("Detached trait " + trait.getClass().getSimpleName() + " from hologram " + hologram.getData().getName());
        }
    }

    public void removeTrait(Class<? extends HologramTrait> trait) {
        for (HologramTrait t : this.traits) {
            if (t.getClass().equals(trait)) {
                removeTrait(t);
                return;
            }
        }
        logger.warn("Trait " + trait.getSimpleName() + " not found in hologram " + hologram.getData().getName());
    }

    @Override
    public synchronized void onAttach() {
        // Attach all default traits to the hologram
        for (HologramTraitRegistry.TraitInfo info : api.getTraitRegistry().getTraits()) {
            if (!info.isDefault() || isTraitAttached(info.clazz())) {
                continue;
            }

            try {
                traits.add(info.clazz().getConstructor().newInstance());
                logger.debug("Attached default trait " + info.name() + " to hologram " + hologram.getData().getName());
            } catch (ReflectiveOperationException | LinkageError e) {
                logger.error("Failed to instantiate default trait " + info.name(), ThrowableProperty.of(e));
            }
        }

        // Attach all traits that were added to the hologram
        for (HologramTrait trait : traits) {
            try {
                if (!new HologramTraitAttachedEvent(hologram, trait, false).callEvent()) {
                    traits.remove(trait);
                    continue;
                }

                trait.attachHologram(hologram);
            } catch (RuntimeException | LinkageError e) {
                preserveUnavailableTrait(trait.getName());
                traits.remove(trait);
                logger.error("Failed to attach trait " + trait.getName() + " to hologram " + hologram.getData().getName(), ThrowableProperty.of(e));
            }
        }
    }

    @Override
    public void onSpawn(Player player) {
        for (HologramTrait trait : this.traits) {
            trait.onSpawn(player);
        }
    }

    @Override
    public void onDespawn(Player player) {
        for (HologramTrait trait : this.traits) {
            trait.onDespawn(player);
        }
    }

    @Override
    public void onUpdate(Player player) {
        for (HologramTrait trait : this.traits) {
            trait.onUpdate(player);
        }
    }

    @Override
    public void onModify() {
        for (HologramTrait trait : this.traits) {
            trait.onModify();
        }
    }

    @Override
    public synchronized void onRegister() {
        if (state == State.REGISTERED) {
            return;
        }

        state = State.REGISTERED;
        for (HologramTrait trait : this.traits) {
            try {
                trait.onRegister();
            } catch (RuntimeException | LinkageError e) {
                disableTrait(trait, "register", e);
            }
        }
    }

    @Override
    public synchronized void onUnregister() {
        if (state == State.ATTACHED) {
            return;
        }

        state = State.ATTACHED;
        for (HologramTrait trait : this.traits) {
            try {
                trait.onUnregister();
            } catch (RuntimeException | LinkageError e) {
                logger.error(
                        "Failed to unregister trait " + trait.getName() + " from hologram " + hologram.getData().getName(),
                        ThrowableProperty.of(e)
                );
            }
        }
    }

    @Override
    public synchronized void load() {
        if (state == State.ATTACHED) {
            state = State.LOADED;
        }

        for (HologramTrait trait : this.traits) {
            try {
                trait.load();
            } catch (RuntimeException | LinkageError e) {
                disableTrait(trait, "load", e);
            }
        }
    }

    private void disableTrait(HologramTrait trait, String operation, Throwable error) {
        preserveUnavailableTrait(trait.getName());
        traits.remove(trait);
        trait.rollbackAttachment(error);

        logger.error(
                "Failed to " + operation + " trait " + trait.getName() + " for hologram " + hologram.getData().getName(),
                ThrowableProperty.of(error)
        );
    }

    @Override
    public void save() {
        for (HologramTrait trait : this.traits) {
            trait.save();
        }
    }

    public List<HologramTrait> getTraits() {
        return traits;
    }

    @ApiStatus.Internal
    public void preserveUnavailableTrait(String name) {
        unavailableTraitNames.add(name);
    }

    @ApiStatus.Internal
    public List<String> getStoredTraitNames() {
        return Stream.concat(traits.stream().map(HologramTrait::getName), unavailableTraitNames.stream())
                .distinct()
                .toList();
    }

}
