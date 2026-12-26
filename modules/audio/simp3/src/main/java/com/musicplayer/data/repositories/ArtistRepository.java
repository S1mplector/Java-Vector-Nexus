package com.musicplayer.data.repositories;

import java.util.List;

import com.musicplayer.data.models.Artist;

/** Stores artists by id. */
public interface ArtistRepository {
    /** Adds an artist, or replaces the one with the same id. */
    void save(Artist artist);
    /** Returns the artist with an id, or {@code null} if there is none. */
    Artist findById(long id);
    /** Returns every stored artist. */
    List<Artist> findAll();
    /** Removes the artist with an id. An unknown id is ignored. */
    void delete(long id);
}
