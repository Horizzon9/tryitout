package com.ufuk.tryitout.neoforge;

import com.ufuk.tryitout.TryItOut;
import java.lang.reflect.Method;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.level.Level;
import net.neoforged.neoforge.server.ServerLifecycleHooks;

/** Asks objects of optional mods (no compile dependency) which level they belong to. Null when they do not say. */
public final class ModLevels {
    private static final Map<Class<?>, Map<String, Method>> METHODS = new ConcurrentHashMap<>();
    private static final Set<String> WARNED = ConcurrentHashMap.newKeySet();

    private ModLevels() {
    }

    /** The level {@code target.getter()} returns; several getters are called one after the other. */
    public static Level of(Object target, String... getters) {
        Object value = target;
        for (String getter : getters) {
            if (value == null) {
                return null;
            }
            value = call(value, getter);
        }
        return value instanceof Level level ? level : null;
    }

    /** Integrated Dynamics: a network lies in one dimension, the one of any of its positioned elements. */
    public static Level ofIntegratedNetwork(Object network) {
        if (!(call(network, "getElements") instanceof Iterable<?> elements)) {
            return null;
        }
        MinecraftServer server = ServerLifecycleHooks.getCurrentServer();
        for (Object element : elements) {
            if (find(element.getClass(), "getPosition") != null
                    && call(element, "getPosition") instanceof Object position
                    && find(position.getClass(), "getLevelKey") != null
                    && call(position, "getLevelKey") instanceof ResourceKey<?> key && server != null) {
                for (Level level : server.getAllLevels()) {
                    if (level.dimension() == key) {
                        return level;
                    }
                }
            }
        }
        return null;
    }

    private static Object call(Object target, String getter) {
        Method method = find(target.getClass(), getter);
        try {
            if (method != null) {
                return method.invoke(target);
            }
        } catch (ReflectiveOperationException | RuntimeException e) {
            if (WARNED.add(target.getClass().getName() + getter)) {
                TryItOut.LOGGER.warn("TryItOut: {}.{} failed", target.getClass().getName(), getter, e);
            }
            return null;
        }
        if (WARNED.add(target.getClass().getName() + getter)) {
            TryItOut.LOGGER.warn("TryItOut: {} has no {}()", target.getClass().getName(), getter);
        }
        return null;
    }

    private static Method find(Class<?> type, String getter) {
        Map<String, Method> known = METHODS.computeIfAbsent(type, key -> new ConcurrentHashMap<>());
        Method method = known.get(getter);
        if (method == null) {
            for (Method candidate : type.getMethods()) {
                if (candidate.getParameterCount() == 0 && candidate.getName().equals(getter)
                        && !candidate.isBridge()) {
                    candidate.setAccessible(true);
                    known.put(getter, candidate);
                    return candidate;
                }
            }
        }
        return method;
    }
}
