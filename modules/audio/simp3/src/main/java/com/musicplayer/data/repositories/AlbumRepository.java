package com.musicplayer.data.repositories;

import java.util.List;

import com.musicplayer.data.models.Album;

/** Stores albums by id. */
public interface AlbumRepository {
    /** Adds an album, or replaces the one with the same id. */
    void save(Album album);
    /** Returns the album with an id, or {@code null} if there is none. */
    Album findById(long id);
    /** Returns every stored album. */
    List<Album> findAll();
    /** Removes the album with an id. An unknown id is ignored. */
    void delete(long id);
}
