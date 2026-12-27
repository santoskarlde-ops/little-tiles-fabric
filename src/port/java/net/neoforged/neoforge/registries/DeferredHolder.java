package net.neoforged.neoforge.registries;

import java.util.function.Supplier;

import net.minecraft.core.Holder;
import net.minecraft.core.Registry;

/** A registered entry. {@link DeferredRegister} registers eagerly, so the value is always present. */
public final class DeferredHolder<R, T extends R> implements Supplier<T> {
    
    private final Registry<R> registry;
    private final T value;
    
    DeferredHolder(Registry<R> registry, T value) {
        this.registry = registry;
        this.value = value;
    }
    
    public T value() {
        return value;
    }
    
    @Override
    public T get() {
        return value;
    }
    
    /** The registry's own holder, which carries the key and the tags. */
    public Holder<R> holder() {
        return registry.wrapAsHolder(value);
    }
}
