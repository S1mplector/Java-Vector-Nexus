package com.musicplayer.data.repositories;

import java.util.List;

import com.musicplayer.data.models.Playlist;

/** Stores playlists by id. */
public interface PlaylistRepository {
    /** Adds a playlist, or replaces the one with the same id. */
    void save(Playlist playlist);
    /** Returns the playlist with an id, or {@code null} if there is none. */
    Playlist findById(long id);
    /** Returns every stored playlist. */
    List<Playlist> findAll();
    /** Removes the playlist with an id. An unknown id is ignored. */
    void delete(long id);
}
