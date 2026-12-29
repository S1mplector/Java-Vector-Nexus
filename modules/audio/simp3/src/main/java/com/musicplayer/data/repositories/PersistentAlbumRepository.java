package com.musicplayer.data.repositories;

import com.musicplayer.data.models.Album;
import com.musicplayer.data.storage.LibraryStorage;

/** Stores albums in the music library's files, so that they are kept between sessions. */
public class PersistentAlbumRepository extends PersistentRepository<Album> implements AlbumRepository {

    /** Loads the saved albums. */
    public PersistentAlbumRepository(LibraryStorage storage) {
        super("albums", storage::loadAlbums, storage::saveAlbums, Album::getId, Album::setId);
    }

    /** Returns an album with exactly this title, or {@code null} if there is none. */
    public Album findByTitle(String title) {
        return findAll().stream()
                .filter(album -> album.getTitle().equals(title))
                .findFirst()
                .orElse(null);
    }
}
