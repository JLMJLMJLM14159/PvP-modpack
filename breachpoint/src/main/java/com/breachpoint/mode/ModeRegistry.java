package com.breachpoint.mode;

import java.util.HashMap;
import java.util.Map;

/** Minecraft-side hooks by mode id (see core.Modes for the rules). */
public final class ModeRegistry {
    private static final Map<String, ModeHooks> HOOKS = new HashMap<>();

    private ModeRegistry() {}

    public static void register(String id, ModeHooks hooks) { HOOKS.put(id, hooks); }

    public static ModeHooks hooks(String id) { return HOOKS.getOrDefault(id, ModeHooks.NONE); }
}
