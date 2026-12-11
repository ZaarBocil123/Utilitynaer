package com.crystalhub.event;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.function.Consumer;

/** Tiny type-based event bus. Listener exceptions never propagate to the game. */
public class EventManager {
    private static final Logger LOGGER = LoggerFactory.getLogger("CrystalHub/Events");

    private final Map<Class<?>, List<Consumer<Object>>> listeners = new ConcurrentHashMap<>();
    private final Map<Class<?>, Integer> errorCounts = new ConcurrentHashMap<>();

    public <T> void subscribe(Class<T> type, Consumer<T> listener) {
        listeners.computeIfAbsent(type, k -> new CopyOnWriteArrayList<>())
                .add(event -> listener.accept(type.cast(event)));
    }

    public void post(Object event) {
        List<Consumer<Object>> list = listeners.get(event.getClass());
        if (list == null) return;
        for (Consumer<Object> listener : list) {
            try {
                listener.accept(event);
            } catch (Throwable t) {
                int n = errorCounts.merge(event.getClass(), 1, Integer::sum);
                if (n <= 5) LOGGER.error("Listener for {} failed", event.getClass().getSimpleName(), t);
            }
        }
    }
}
