package com.musicplayer.data.repositories;

import com.musicplayer.data.models.Artist;
import com.musicplayer.data.storage.LibraryStorage;

/** Stores artists in the music library's files, so that they are kept between sessions. */
public class PersistentArtistRepository extends PersistentRepository<Artist> implements ArtistRepository {

    /** Loads the saved artists. */
    public PersistentArtistRepository(LibraryStorage storage) {
        super("artists", storage::loadArtists, storage::saveArtists, Artist::getId, Artist::setId);
    }

    /** Returns an artist with exactly this name, or {@code null} if there is none. */
    public Artist findByName(String name) {
        return findAll().stream()
                .filter(artist -> artist.getName().equals(name))
                .findFirst()
                .orElse(null);
    }
}
