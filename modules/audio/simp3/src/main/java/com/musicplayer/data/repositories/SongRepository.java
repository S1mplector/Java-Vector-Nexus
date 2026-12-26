package com.musicplayer.data.repositories;

import java.util.List;

import com.musicplayer.data.models.Song;

/** Stores songs by id. */
public interface SongRepository {
    /** Adds a song, or replaces the one with the same id. */
    void save(Song song);
    /** Returns the song with an id, or {@code null} if there is none. */
    Song findById(long id);
    /** Returns every stored song. */
    List<Song> findAll();
    /** Removes the song with an id. An unknown id is ignored. */
    void delete(long id);
}
