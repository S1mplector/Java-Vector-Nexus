package com.musicplayer.data.repositories;

import com.musicplayer.data.models.Playlist;
import com.musicplayer.data.storage.LibraryStorage;

/** Stores playlists in the music library's files, so that they are kept between sessions. */
public class PersistentPlaylistRepository extends PersistentRepository<Playlist> implements PlaylistRepository {

    /** Loads the saved playlists. */
    public PersistentPlaylistRepository(LibraryStorage storage) {
        super("playlists", storage::loadPlaylists, storage::savePlaylists, Playlist::getId, Playlist::setId);
    }

    /** Returns a playlist with exactly this name, or {@code null} if there is none. */
    public Playlist findByName(String name) {
        return findAll().stream()
                .filter(playlist -> playlist.getName().equals(name))
                .findFirst()
                .orElse(null);
    }
}
