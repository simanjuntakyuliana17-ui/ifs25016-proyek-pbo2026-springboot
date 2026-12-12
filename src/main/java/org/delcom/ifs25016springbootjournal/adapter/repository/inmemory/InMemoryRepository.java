package org.delcom.ifs25016springbootjournal.adapter.repository.inmemory;

import org.delcom.ifs25016springbootjournal.domain.repository.IRepository;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.TreeMap;
import java.util.function.BiConsumer;
import java.util.function.Function;

/**
 * Repository generik berbasis Map untuk unit test dan mode tanpa database.
 * Menyalin entity saat disimpan/dibaca agar perilaku mirip database (objek luar tidak ikut berubah).
 */
public abstract class InMemoryRepository<T> implements IRepository<T, Integer> {

    protected final Map<Integer, T> store = new TreeMap<>();
    private final Function<T, Integer> idGetter;
    private final BiConsumer<T, Integer> idSetter;
    private int sequence = 0;

    protected InMemoryRepository(Function<T, Integer> idGetter, BiConsumer<T, Integer> idSetter) {
        this.idGetter = idGetter;
        this.idSetter = idSetter;
    }

    protected abstract T copy(T source);

    @Override
    public synchronized Optional<T> findById(Integer id) {
        return id == null ? Optional.empty() : Optional.ofNullable(store.get(id)).map(this::copy);
    }

    @Override
    public synchronized List<T> findAll() {
        List<T> out = new ArrayList<>();
        for (T t : store.values()) {
            out.add(copy(t));
        }
        return out;
    }

    @Override
    public synchronized T save(T entity) {
        Integer id = idGetter.apply(entity);
        if (id == null) {
            id = ++sequence;
            idSetter.accept(entity, id);
        } else {
            sequence = Math.max(sequence, id);
        }
        store.put(id, copy(entity));
        return entity;
    }

    @Override
    public synchronized boolean deleteById(Integer id) {
        return store.remove(id) != null;
    }

    @Override
    public synchronized long count() {
        return store.size();
    }

    /** Snapshot salinan semua entity untuk filter di subclass. */
    protected synchronized List<T> snapshot() {
        return findAll();
    }
}
