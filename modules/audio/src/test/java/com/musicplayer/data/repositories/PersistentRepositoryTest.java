package com.musicplayer.data.repositories;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;

import com.musicplayer.data.models.Playlist;
import com.musicplayer.data.storage.LibraryStorage;
import java.io.IOException;
import java.lang.reflect.Proxy;
import java.util.ArrayList;
import java.util.List;
import org.junit.jupiter.api.Test;

/** Storing library entries with a storage that is kept in memory. */
class PersistentRepositoryTest {
    private List<Playlist> saved = new ArrayList<>();
    private boolean unreadable;

    @Test
    void newEntriesGetTheNextIdAndSurviveARestart() {
        Playlist old = new Playlist(7, "Old");
        saved.add(old);
        PersistentPlaylistRepository repository = new PersistentPlaylistRepository(storage());
        Playlist added = new Playlist(0, "New");
        repository.save(added);

        assertEquals(8, added.getId());
        PersistentPlaylistRepository reopened = new PersistentPlaylistRepository(storage());
        assertEquals(added, reopened.findByName("New"));
        assertEquals(old, reopened.findById(7));

        reopened.delete(7);
        assertEquals(List.of(added), saved);
        assertNull(reopened.findByName("Old"));
        reopened.clear();
        assertEquals(List.of(), saved);
    }

    @Test
    void startsEmptyIfTheFileCannotBeRead() {
        unreadable = true;
        assertEquals(0, new PersistentPlaylistRepository(storage()).size());
    }

    @SuppressWarnings("unchecked")
    private LibraryStorage storage() {
        return (LibraryStorage) Proxy.newProxyInstance(getClass().getClassLoader(), new Class<?>[] {LibraryStorage.class},
            (proxy, method, args) -> {
                if (unreadable) throw new IOException("unreadable");
                if (method.getName().equals("loadPlaylists")) return new ArrayList<>(saved);
                if (method.getName().equals("savePlaylists")) saved = (List<Playlist>) args[0];
                return null;
            });
    }
}
