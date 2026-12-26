package com.musicplayer.services;

import java.util.List;

import com.musicplayer.data.models.Playlist;
import com.musicplayer.data.models.Song;
import com.musicplayer.data.repositories.PlaylistRepository;

/** Creates playlists and changes their songs, saving each change to a {@link PlaylistRepository}. */
public class PlaylistService {
    private final PlaylistRepository playlistRepository;

    /** Creates a service that stores its playlists in a repository. */
    public PlaylistService(PlaylistRepository playlistRepository) {
        this.playlistRepository = playlistRepository;
    }

    /** Saves a new playlist. */
    public void createPlaylist(Playlist playlist) {
        playlistRepository.save(playlist);
    }

    /** Returns every saved playlist. */
    public List<Playlist> getAllPlaylists() {
        return playlistRepository.findAll();
    }

    /** Adds a song to the end of a playlist and saves it. An unknown playlist id is ignored. */
    public void addSongToPlaylist(long playlistId, Song song) {
        Playlist playlist = playlistRepository.findById(playlistId);
        if (playlist != null) {
            playlist.getSongs().add(song);
            playlistRepository.save(playlist);
        }
    }

    /** Removes a song from a playlist and saves it. An unknown playlist id is ignored. */
    public void removeSongFromPlaylist(long playlistId, Song song) {
        Playlist playlist = playlistRepository.findById(playlistId);
        if (playlist != null) {
            playlist.getSongs().remove(song);
            playlistRepository.save(playlist);
        }
    }
}
