
package com.blck.MusicReleaseTracker.Scraping;

import com.blck.MusicReleaseTracker.Core.ErrorLogging;
import com.blck.MusicReleaseTracker.Core.TablesEnum;
import com.blck.MusicReleaseTracker.DB.DBqueries;
import com.blck.MusicReleaseTracker.Scraping.Scrapers.Scraper;

import java.util.HashMap;
import java.util.LinkedList;

public class ScraperManager {

    private final ErrorLogging log;
    private final DBqueries DB;

    private LinkedList<Scraper> scrapers;
    private final HashMap<TablesEnum, Double> sourceTimes = new HashMap<>();

    private int minDelay = 2800; // ms
    private final int JSOUP_TIMEOUT = 25000; // ms
    private final int MAX_FAILS = 2;

    /**
     *
     * @param log error logging
     * @param DB  database
     */
    public ScraperManager(ErrorLogging log, DBqueries DB) {
        this.log = log;
        this.DB = DB;
        for (TablesEnum source : TablesEnum.values()) {
            if (source == TablesEnum.combview) {
                continue;
            }
            sourceTimes.put(source, 0.0);
        }
    }

    /**
     * Custom minimum delay time for testing purposes.
     *
     * @param log             error logging
     * @param DB              database
     * @param customSleepTime ms
     */
    public ScraperManager(ErrorLogging log, DBqueries DB, int customSleepTime) {
        this.log = log;
        this.DB = DB;
        minDelay = customSleepTime;
        for (TablesEnum source : TablesEnum.values()) {
            if (source == TablesEnum.combview) {
                continue;
            }
            sourceTimes.put(source, 0.0);
        }
    }

    /**
     * Loads a new list of scrapers from DB.
     *
     * @return number of scrapers
     */
    public int initialiseScrapers() {
        scrapers = DB.getAllScrapers();
        return scrapers.size();
    }

    /**
     * Initiate one scraping, jump to the next scraper. Applies dynamic blocking delay based on {@code minDelay}.
     *
     * @return how many scrapers remain
     */
    public int scrapeNext() {
        double startTime = System.currentTimeMillis();
        Scraper scraper = scrapers.getFirst();
        for (int failedCount = 0; failedCount <= MAX_FAILS; ++failedCount) {
            try {
                scraper.scrape(scraper.getUrl(), JSOUP_TIMEOUT);
                break;
            } catch (Exception e) {
                scrapeErrorHandler(failedCount, scraper, e);
            }
            if (scrapers.isEmpty()) {
                return 0;
            }
        }
        double elapsedTime = System.currentTimeMillis() - startTime;
        sourceTimes.replaceAll((key, value) -> value + elapsedTime);
        long additionalDelay = calculateDelayFor(scraper.getSource());
        if (additionalDelay > 0L) {
            try {
                Thread.sleep(additionalDelay);
            } catch (InterruptedException e) {
                throw new RuntimeException(e);
            }
        }

        if (scraper.equals(scrapers.getFirst())) {
            scrapers.removeFirst();
        }
        return scrapers.size();
    }

    /**
     * Handling of scraper fail cases.
     *
     * @param failedCount retry attempt, {@code failedCount == MAX_FAILS} removes all scrapers of this source from queue from the queue
     * @param scraper     failing Scraper object
     * @param e           exception thrown by {@code scraper}
     */
    private void scrapeErrorHandler(int failedCount, Scraper scraper, Exception e) {
        if (e instanceof ScraperTimeoutException) {
            log.error(e, ErrorLogging.Severity.INFO, scraper.getSource() + " scraper threw " + e + " " + (failedCount + 1) + " times: " + e.getMessage());
        } else {
            log.error(e, ErrorLogging.Severity.WARNING, scraper.getSource() + " scraper threw " + e + " " + (failedCount + 1) + " times: " + e.getMessage());
        }
        // remove scrapers of a faulty source
        if (failedCount == MAX_FAILS) {
            scrapers.removeIf(s -> s.getClass().equals(scraper.getClass()));
        }
        try {
            int retryTime = minDelay + minDelay;
            Thread.sleep(retryTime);
        } catch (InterruptedException ex) {
            throw new RuntimeException(ex);
        }
    }

    /**
     * Calculates dynamic delay length based on last invocation and {@code minDelay}.
     *
     * @param source {@code scraper.toString()}
     * @return delay length, can be 0 if last invocation > {@code minDelay}
     */
    public long calculateDelayFor(TablesEnum source) {
        long timeSinceLastVisit = (long) (minDelay - sourceTimes.get(source));
        // timeSinceLastVisit is less than minDelay
        if (timeSinceLastVisit > 0) {
            sourceTimes.replaceAll((key, value) -> value + timeSinceLastVisit);
            return timeSinceLastVisit;
        }
        // timeSinceLastVisit is more than minDelay
        sourceTimes.replace(source, 0.0);
        return 0;
    }
}
