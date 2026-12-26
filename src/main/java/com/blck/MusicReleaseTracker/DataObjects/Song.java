package com.blck.MusicReleaseTracker.DataObjects;

import com.fasterxml.jackson.annotation.JsonIgnore;

import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.util.List;
import java.util.Set;
import java.util.SortedSet;
import java.util.TreeSet;

public class Song implements Comparable<Song>, MediaItem {

    private final String name;

    private final SortedSet<String> artists;

    private final String date;

    private final String type;

    private String thumbnailUrl;

    private String album;

    /**
     *
     * @param name        name of the song
     * @param songArtists prefer just one artist, use Set constructor for more
     * @param date        yyyy-MM-dd
     * @param type        type of song for filtering purposes like remix, instrumental
     */
    public Song(String name, String songArtists, String date, String type, String thumbnailUrl) {
        this.name = name;
        this.artists = new TreeSet<>(String.CASE_INSENSITIVE_ORDER);
        this.artists.add(songArtists);
        this.date = date;
        this.type = type;
        this.thumbnailUrl = thumbnailUrl;
    }

    /**
     *
     * @param name        name of the song
     * @param songArtists a set of artists
     * @param date        yyyy-MM-dd
     * @param type        type of song for filtering purposes like remix, instrumental
     */
    public Song(String name, Set<String> songArtists, String date, String type, String thumbnailUrl) {
        this.name = name;
        this.artists = new TreeSet<>(String.CASE_INSENSITIVE_ORDER);
        this.date = date;
        this.type = type;
        this.thumbnailUrl = thumbnailUrl;
        songArtists.forEach(this::appendArtist);
    }

    @JsonIgnore
    @Override
    public List<Song> getSongs() {
        return List.of(this);
    }

    public String getAlbum() {
        return album;
    }

    public void setAlbumID(String album) {
        this.album = album;
    }

    public String getName() {
        return name;
    }

    /** yet to decide how to handle multiple artists */
    @Deprecated
    public String getArtists() {
        return String.join(", ", artists);
    }

    public Set<String> getArtistsSet() {
        return artists;
    }

    public String getDate() {
        return date;
    }

    public String getType() {
        return type;
    }

    public String getThumbnailUrl() {
        return thumbnailUrl;
    }

    public void setThumbnailUrl(String thumbnailUrl) {
        this.thumbnailUrl = thumbnailUrl;
    }

    /**
     * Appends new artist to the song's artist list and sorts alphabetically.
     *
     * @param artist artist to add
     */
    public void appendArtist(String artist) {
        if (artist != null && !artist.isBlank()) {
            this.artists.add(artist.trim());
        }
    }

    /**
     *
     * @param formatter date formatter (yyyy-MM-dd)
     * @return compare release dates
     */
    public int compareDates(Song s, DateTimeFormatter formatter) {
        return LocalDate.parse(getDate(), formatter)
                .compareTo(LocalDate.parse(s.getDate(), formatter));
    }

    /**
     *
     * @return compare song names
     */
    @Override
    public int compareTo(Song s) {
        return getName().toLowerCase().compareTo(s.getName().toLowerCase());
    }

    /**
     *
     * @return true if the song names match
     */
    @Override
    public boolean equals(Object o) {
        if (o == null)
            return false;
        if (this == o)
            return true;
        if (!(o instanceof Song s))
            return false;
        return getName().equalsIgnoreCase(s.getName());
    }

    @Override
    public int hashCode() {
        return getName().toLowerCase().hashCode();
    }

    @Override
    public String toString() {
        String stringType = type == null ? "" : " " + type;
        String stringThumbnailUrl = thumbnailUrl == null ? "" : " " + thumbnailUrl;
        return name + " " + getArtists() + " " + date + stringType + stringThumbnailUrl;
    }
}
