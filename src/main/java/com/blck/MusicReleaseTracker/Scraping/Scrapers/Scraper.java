package com.blck.MusicReleaseTracker.Scraping.Scrapers;

import com.blck.MusicReleaseTracker.Core.ErrorLogging;
import com.blck.MusicReleaseTracker.Core.TablesEnum;
import com.blck.MusicReleaseTracker.Core.ValueStore;
import com.blck.MusicReleaseTracker.DB.DBqueries;
import com.blck.MusicReleaseTracker.DataObjects.Song;
import com.blck.MusicReleaseTracker.Scraping.ScraperGenericException;
import com.blck.MusicReleaseTracker.Scraping.ScraperTimeoutException;
import org.apache.commons.text.StringEscapeUtils;

import java.text.Normalizer;
import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.time.format.DateTimeParseException;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.stream.IntStream;

/**
 * The common denominator of specific web source scrapers with super methods and other to be overriden. </br>
 * It is not abstract because we need instantiation.
 */
public abstract class Scraper {

    protected final ErrorLogging log;

    protected final ValueStore store;

    private final DBqueries DB;

    public final TablesEnum source;

    public Scraper(ValueStore store, ErrorLogging errorLogging, DBqueries DB, TablesEnum source) {
        this.log = errorLogging;
        this.DB = DB;
        this.store = store;
        this.source = source;
    }

    /**
     * Scrapes data from given source and inserts them into the respective source table.
     *
     * @param url     website URL
     * @param timeout Jsoup timeout
     */
    public abstract void scrape(String url, int timeout) throws ScraperTimeoutException, ScraperGenericException;

    /**
     *
     * @return base artist identifier for a given source
     */
    public abstract String getID();

    /**
     *
     * @return assembled website URL with ID
     */
    public abstract String getUrl();

    /**
     * Reduces to base id when possible. Does not discard otherwise.
     */
    public abstract void reduceToID();

    /**
     * Creates a {@code List<Song>} from song names, dates, types of one artist.
     *
     * @param names  list of song names
     * @param artist songs from this artist
     * @param dates  release dates of songs
     * @param types  may be null
     * @return {@code List<Song>}
     */
    public List<Song> artistToSongList(List<String> names,
                                       String artist,
                                       List<String> dates,
                                       List<String> types,
                                       List<String> thumbnails) {
        return IntStream.range(0, Math.min(names.size(), dates.size()))
                .filter(i -> names.get(i) != null && artist != null && dates.get(i) != null)
                .mapToObj(i -> new Song(
                        names.get(i),
                        artist,
                        dates.get(i),
                        types == null ? null : types.get(i),
                        thumbnails == null ? null : thumbnails.get(i))
                )
                .toList();
    }

    /**
     * Ensures valid date format, normalises song names, removes song name duplicates, sorts by date newest->oldest.
     *
     * @param songList list of songs
     * @return a better formatted list of songs
     */
    public List<Song> processInfo(List<Song> songList) {
        if (songList.isEmpty()) {
            log.error(new Exception(), ErrorLogging.Severity.INFO, "song list produced by scraper is empty");
        }
        DateTimeFormatter formatter = DateTimeFormatter.ofPattern("yyyy-MM-dd");

        return songList.stream()
                .filter(song -> isValidDate(song.getDate(), formatter))
                .map(song -> new Song(normaliseSongName(song.getName()),
                        song.getArtistsSet(),
                        song.getDate(),
                        song.getType(),
                        song.getThumbnailUrl()
                ))
                .sorted((song1, song2) -> song1.compareDates(song2, formatter))
                .distinct() // remove all name duplicates but the oldest by date
                .toList().reversed(); // newest by date
    }

    public String normaliseSongName(String input) {
        return unifyAphostrophes(
                removeHashtagWords(
                        decodeUnicode(
                                removeEmoji(input)
                        )
                )
        );
    }

    public String unifyAphostrophes(String input) {
        return input.replace("’", "'")
                .replace("`", "'")
                .replace("´", "'");
    }

    public String decodeUnicode(String input) {
        String decoded = StringEscapeUtils.unescapeJava(input);
        return Normalizer.normalize(decoded, Normalizer.Form.NFKC);
    }

    public String removeHashtagWords(String input) {
        String output = input
                .replaceAll("#\\S+", "")
                .replaceAll("\\s{2,}", " ")
                .trim();
        if (!output.isBlank()) {
            return output;
        }
        return input;
    }

    public String removeEmoji(String input) {
        String output = input
                .replaceAll("[\\p{So}\\p{Sk}\\p{Cs}\\x{200D}\\x{FE0F}\\uD83C[\\uDFFB-\\uDFFF]]+", "")
                .replaceAll("\\s{2,}", " ")
                .trim();
        if (!output.isBlank()) {
            return output;
        }
        return input;
    }

    /**
     *
     * @param date      a date to check
     * @param formatter formatter object with specified date format
     * @return if the date is valid in the requested format
     */
    public boolean isValidDate(String date, DateTimeFormatter formatter) {
        try {
            LocalDate.parse(date, formatter);
            return true;
        } catch (DateTimeParseException e) {
            return false;
        }
    }

    public void insertSet(List<Song> songList) {
        DB.batchInsertSongs(songList, source, 15);
    }

    protected void removeArtistSourceUrl(String artistName, TablesEnum source) {
        DB.updateArtistSourceID(artistName, source, null);
    }

    public TablesEnum getSource() {
        return source;
    }

    private List<String> separateArtistNames(String text) {
        if (text == null || text.isBlank()) {
            return List.of();
        }
        return Arrays.stream(text.split("\\s*[,·]\\s*|\\s+&\\s+"))
                .map(String::trim)
                .filter(s -> !s.isBlank())
                .toList();
    }
}
