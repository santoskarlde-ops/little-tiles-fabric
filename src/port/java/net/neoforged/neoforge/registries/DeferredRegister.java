package net.neoforged.neoforge.registries;

import java.util.function.Function;
import java.util.function.Supplier;

import net.minecraft.core.Registry;
import net.minecraft.resources.Identifier;

/** Fabric-side stand-in for the part of NeoForge's {@code DeferredRegister} LittleTiles uses. Registers immediately. */
public final class DeferredRegister<T> {
    
    private final Registry<T> registry;
    private final String namespace;
    
    private DeferredRegister(Registry<T> registry, String namespace) {
        this.registry = registry;
        this.namespace = namespace;
    }
    
    public static <T> DeferredRegister<T> create(Registry<T> registry, String namespace) {
        return new DeferredRegister<>(registry, namespace);
    }
    
    public <V extends T> DeferredHolder<T, V> register(String name, Supplier<? extends V> supplier) {
        return register(name, x -> supplier.get());
    }
    
    public <V extends T> DeferredHolder<T, V> register(String name, Function<String, ? extends V> factory) {
        V value = factory.apply(name);
        Registry.register(registry, Identifier.fromNamespaceAndPath(namespace, name), value);
        return new DeferredHolder<>(registry, value);
    }
}
