package com.musicplayer.data.repositories;

import com.musicplayer.data.models.Song;
import com.musicplayer.data.storage.LibraryStorage;

/** Stores songs in the music library's files, so that they are kept between sessions. */
public class PersistentSongRepository extends PersistentRepository<Song> implements SongRepository {

    /** Loads the saved songs. */
    public PersistentSongRepository(LibraryStorage storage) {
        super("songs", storage::loadSongs, storage::saveSongs, Song::getId, Song::setId);
    }
}
