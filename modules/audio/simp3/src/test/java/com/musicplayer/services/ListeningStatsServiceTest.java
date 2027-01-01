package com.musicplayer.services;

import com.musicplayer.data.models.Song;
import com.musicplayer.data.repositories.InMemorySongRepository;
import com.musicplayer.data.repositories.SongRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

public class ListeningStatsServiceTest {

    private SongRepository repo;
    private ListeningStatsService svc;

    @BeforeEach
    void setup() {
        repo = new InMemorySongRepository();
        svc = new ListeningStatsService(repo);
    }

    private static Song song(long id, String artist, String title) {
        Song s = new Song();
        s.setId(id);
        s.setArtist(artist);
        s.setTitle(title);
        s.setAlbum("Album");
        return s;
    }

    @Test
    void recordPlay_increments_and_updates_lastPlayed() {
        Song s = song(1, "A", "T1");
        assertEquals(0, s.getPlayCount());
        assertEquals(0, s.getLastPlayed());
        repo.save(s);

        svc.recordPlay(s);
        assertEquals(1, s.getPlayCount());
        assertTrue(s.getLastPlayed() > 0);

        // Persisted in repository
        Song loaded = repo.findById(1);
        assertNotNull(loaded);
        assertEquals(1, loaded.getPlayCount());
    }

    @Test
    void mostPlayed_and_topPlayedSongs_ordering() {
        Song a = song(1, "A", "T1"); a.setPlayCount(5);
        Song b = song(2, "B", "T2"); b.setPlayCount(10);
        Song c = song(3, "C", "T3"); c.setPlayCount(7);
        repo.save(a); repo.save(b); repo.save(c);

        assertEquals(b, svc.getMostPlayedSong());

        List<Song> top2 = svc.getTopPlayedSongs(2);
        assertEquals(2, top2.size());
        assertEquals(b, top2.get(0));
        assertEquals(c, top2.get(1));

        String display = svc.getMostPlayedSongDisplay();
        assertTrue(display.contains("B"));
        assertTrue(display.contains("T2"));
        assertTrue(display.contains("10"));
    }

    @Test
    void recentlyPlayed_ordering() {
        long now = Instant.parse("2027-01-13T12:00:00Z").toEpochMilli();
        Song a = song(1, "A", "T1"); a.setLastPlayed(now - 10_000);
        Song b = song(2, "B", "T2"); b.setLastPlayed(now - 5_000);
        Song c = song(3, "C", "T3"); c.setLastPlayed(now - 20_000);
        repo.save(a); repo.save(b); repo.save(c);

        List<Song> recent = svc.getRecentlyPlayed(2);
        assertEquals(2, recent.size());
        assertEquals(b, recent.get(0));
        assertEquals(a, recent.get(1));
    }

    @ParameterizedTest
    @CsvSource({
        "2027-01-13, 1, 2, 3", // ordinary Wednesday
        "2027-01-01, 2, 3, 2", // month and today overlap; the week starts in December
        "2027-01-04, 2, 2, 3", // Monday
        "2027-02-01, 3, 3, 3", // all boundaries coincide
        "2027-03-28, 1, 2, 3", // daylight-saving time starts in Amsterdam
        "2027-10-31, 1, 2, 3"  // daylight-saving time ends in Amsterdam
    })
    void counts_today_week_month(String date, int todayCount, int weekCount, int monthCount) {
        ZoneId zone = ZoneId.of("Europe/Amsterdam");
        LocalDate today = LocalDate.parse(date);
        Clock clock = Clock.fixed(today.atTime(12, 0).atZone(zone).toInstant(), zone);
        svc = new ListeningStatsService(repo, clock);
        long startOfDay = today.atStartOfDay(zone).toInstant().toEpochMilli();
        long startOfWeek = today.minusDays(today.getDayOfWeek().getValue() - 1)
                .atStartOfDay(zone).toInstant().toEpochMilli();
        long startOfMonth = today.withDayOfMonth(1).atStartOfDay(zone).toInstant().toEpochMilli();

        Song todaySong = song(1, "A", "Today"); todaySong.setLastPlayed(startOfDay);
        Song weekSong = song(2, "B", "Week"); weekSong.setLastPlayed(startOfWeek);
        Song monthSong = song(3, "C", "Month"); monthSong.setLastPlayed(startOfMonth);
        Song oldSong = song(4, "D", "Old");
        oldSong.setLastPlayed(Math.min(startOfWeek, startOfMonth) - 1);
        repo.save(todaySong); repo.save(weekSong); repo.save(monthSong); repo.save(oldSong);

        assertEquals(todayCount, svc.getSongsPlayedToday());
        assertEquals(weekCount, svc.getSongsPlayedThisWeek());
        assertEquals(monthCount, svc.getSongsPlayedThisMonth());
    }

    @Test
    void countsUseTheClocksZoneAtMidnight() {
        Song previousUtcDay = song(1, "A", "Yesterday in UTC");
        previousUtcDay.setLastPlayed(Instant.parse("2026-12-31T16:00:00Z").toEpochMilli());
        repo.save(previousUtcDay);
        Instant now = Instant.parse("2027-01-01T00:30:00Z");
        var utc = new ListeningStatsService(repo, Clock.fixed(now, ZoneId.of("UTC")));
        var pacific = new ListeningStatsService(repo, Clock.fixed(now, ZoneId.of("America/Los_Angeles")));
        assertEquals(0, utc.getSongsPlayedToday());
        assertEquals(1, pacific.getSongsPlayedToday());
        assertEquals(0, utc.getSongsPlayedThisMonth());
        assertEquals(1, pacific.getSongsPlayedThisMonth());
    }
}
