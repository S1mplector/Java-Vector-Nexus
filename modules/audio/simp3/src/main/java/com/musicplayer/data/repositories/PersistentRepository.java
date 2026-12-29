package com.musicplayer.data.repositories;

import java.io.IOException;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.function.ObjLongConsumer;
import java.util.function.ToLongFunction;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/**
 * Keeps the entries of one library file in memory and writes the whole file after each change. Failures to read or write are
 * logged. Safe to use from several threads.
 *
 * @param <T> the kind of entry, such as a song
 */
abstract class PersistentRepository<T> {

    /** Reads every entry from the file. */
    interface Loader<T> {
        /** Returns the saved entries, or an empty list if there is no file. */
        List<T> load() throws IOException;
    }

    /** Writes every entry to the file. */
    interface Saver<T> {
        /** Replaces the contents of the file. */
        void save(List<T> entries) throws IOException;
    }

    private static final Logger log = LoggerFactory.getLogger(PersistentRepository.class);

    private final Map<Long, T> entries = new HashMap<>();
    private final String kind;
    private final Saver<T> saver;
    private final ToLongFunction<T> getId;
    private final ObjLongConsumer<T> setId;
    private long lastId;

    /**
     * Loads the saved entries.
     *
     * @param kind the plural name of the entries in log messages
     * @param getId returns an entry's id, which is 0 if it was never saved
     * @param setId gives a new entry its id
     */
    PersistentRepository(String kind, Loader<T> loader, Saver<T> saver, ToLongFunction<T> getId, ObjLongConsumer<T> setId) {
        this.kind = kind;
        this.saver = saver;
        this.getId = getId;
        this.setId = setId;
        try {
            for (T entry : loader.load()) {
                long id = getId.applyAsLong(entry);
                entries.put(id, entry);
                lastId = Math.max(lastId, id);
            }
            log.debug("Loaded {} {} from storage", entries.size(), kind);
        } catch (IOException e) {
            log.error("Failed to load {} from storage", kind, e);
        }
    }

    /** Adds an entry, or replaces the one with the same id. An entry with id 0 gets the next free id. */
    public synchronized void save(T entry) {
        if (getId.applyAsLong(entry) == 0) {
            setId.accept(entry, ++lastId);
        }
        entries.put(getId.applyAsLong(entry), entry);
        forceSave();
    }

    /** Returns the entry with an id, or {@code null} if there is none. */
    public synchronized T findById(long id) {
        return entries.get(id);
    }

    /** Returns a new list of all entries. */
    public synchronized List<T> findAll() {
        return new ArrayList<>(entries.values());
    }

    /** Removes the entry with an id. An unknown id is ignored. */
    public synchronized void delete(long id) {
        if (entries.remove(id) != null) {
            forceSave();
        }
    }

    /** Removes all entries, also from the file. */
    public synchronized void clear() {
        entries.clear();
        forceSave();
    }

    /** Returns the number of entries. */
    public synchronized int size() {
        return entries.size();
    }

    /** Writes all entries to the file now. */
    public synchronized void forceSave() {
        try {
            saver.save(new ArrayList<>(entries.values()));
        } catch (IOException e) {
            log.error("Failed to save {} to storage", kind, e);
        }
    }
}
