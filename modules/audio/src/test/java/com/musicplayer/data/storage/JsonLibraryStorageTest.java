package com.musicplayer.data.storage;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.musicplayer.data.models.Playlist;
import com.musicplayer.data.repositories.PersistentPlaylistRepository;
import java.nio.file.Files;
import java.nio.file.Path;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class JsonLibraryStorageTest {
  @TempDir Path folder;

  @Test
  void savingAfterUnreadablePlaylistsKeepsACopy() throws Exception {
    String saved = "[ { \"id\" : 1, \"name\" : \"Favorites\" }, { \"id\" :";
    Files.writeString(folder.resolve("playlists.json"), saved);
    PersistentPlaylistRepository playlists = new PersistentPlaylistRepository(new JsonLibraryStorage(folder));
    Playlist added = new Playlist();
    added.setName("New");
    playlists.save(added);

    assertTrue(Files.readString(folder.resolve("playlists.json")).contains("New"));
    assertEquals(saved, Files.readString(folder.resolve("playlists.json.corrupt")));
  }
}
