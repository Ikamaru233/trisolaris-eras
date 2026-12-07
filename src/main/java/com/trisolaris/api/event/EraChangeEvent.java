package com.trisolaris.api.event;

import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.neoforged.bus.api.Event;
import net.neoforged.bus.api.ICancellableEvent;

/**
 * Fired on {@link net.neoforged.neoforge.common.NeoForge#EVENT_BUS} whenever the world transitions between Eras.
 */
public abstract class EraChangeEvent extends Event {
    private final ServerLevel level;
    private final ResourceLocation previousEraId;
    protected ResourceLocation newEraId;

    protected EraChangeEvent(ServerLevel level, ResourceLocation previousEraId, ResourceLocation newEraId) {
        this.level = level;
        this.previousEraId = previousEraId;
        this.newEraId = newEraId;
    }

    public ServerLevel getLevel() {
        return level;
    }

    public ResourceLocation getPreviousEraId() {
        return previousEraId;
    }

    public ResourceLocation getNewEraId() {
        return newEraId;
    }

    public static final class Pre extends EraChangeEvent implements ICancellableEvent {
        public Pre(ServerLevel level, ResourceLocation previousEraId, ResourceLocation newEraId) {
            super(level, previousEraId, newEraId);
        }

        public void setNewEraId(ResourceLocation newEraId) {
            if (newEraId != null) {
                this.newEraId = newEraId;
            }
        }
    }

    public static final class Post extends EraChangeEvent {
        public Post(ServerLevel level, ResourceLocation previousEraId, ResourceLocation newEraId) {
            super(level, previousEraId, newEraId);
        }
    }
}
