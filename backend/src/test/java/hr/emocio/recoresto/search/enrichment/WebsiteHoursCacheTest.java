package hr.emocio.recoresto.search.enrichment;

import static org.assertj.core.api.Assertions.assertThat;

import hr.emocio.recoresto.search.restaurant.OpeningPeriod;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Duration;
import java.time.Instant;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import tools.jackson.databind.json.JsonMapper;

/** Hours already read on a website are kept in a file, so the site is not read again: 90 days if found, 30 if none. */
class WebsiteHoursCacheTest {

    private static final String SITE = "https://chez-exemple.test/";
    private static final Map<String, List<OpeningPeriod>> HOURS = Map.of("MONDAY",
            List.of(new OpeningPeriod("12:00", "14:00")));

    @TempDir
    Path dir;

    private final MutableClock clock = new MutableClock(Instant.parse("2026-12-08T10:00:00Z"));

    private WebsiteHoursCache cache() {
        return new WebsiteHoursCache(dir.resolve("hours.jsonl").toString(), clock, JsonMapper.builder().build());
    }

    @Test
    void anUnknownSiteIsNotInTheCache() {
        assertThat(cache().fresh(SITE)).isEmpty();
    }

    @Test
    void foundHoursAreKeptNinetyDays() {
        WebsiteHoursCache cache = cache();
        cache.put(SITE, HOURS);

        clock.advance(Duration.ofDays(89));
        assertThat(cache.fresh(SITE)).contains(HOURS);
        clock.advance(Duration.ofDays(2));
        assertThat(cache.fresh(SITE)).isEmpty();
    }

    @Test
    void aSiteWithoutHoursIsRememberedThirtyDays() {
        WebsiteHoursCache cache = cache();
        cache.put(SITE, Map.of());

        clock.advance(Duration.ofDays(29));
        assertThat(cache.fresh(SITE)).contains(Map.of());
        clock.advance(Duration.ofDays(2));
        assertThat(cache.fresh(SITE)).isEmpty();
    }

    @Test
    void entriesSurviveARestart() {
        cache().put(SITE, HOURS);
        cache().put("https://autre.test/", Map.of());

        WebsiteHoursCache restarted = cache();
        assertThat(restarted.fresh(SITE)).contains(HOURS);
        assertThat(restarted.fresh("https://autre.test/")).contains(Map.of());
    }

    @Test
    void theLatestEntryOfASiteWins() {
        cache().put(SITE, Map.of());
        cache().put(SITE, HOURS);

        assertThat(cache().fresh(SITE)).contains(HOURS);
    }

    @Test
    void aBrokenLineIsIgnored() throws IOException {
        Files.writeString(dir.resolve("hours.jsonl"), "not json\n{\"site\":\n");
        WebsiteHoursCache cache = cache();
        assertThat(cache.fresh(SITE)).isEmpty();

        cache.put(SITE, HOURS);
        assertThat(cache().fresh(SITE)).contains(HOURS);
    }

    @Test
    void withoutAFileTheEntriesStayInMemory() {
        WebsiteHoursCache cache = new WebsiteHoursCache("", clock, JsonMapper.builder().build());
        cache.put(SITE, HOURS);

        assertThat(cache.fresh(SITE)).contains(HOURS);
    }
}
