package hr.emocio.recoresto.search.enrichment;

import hr.emocio.recoresto.search.restaurant.OpeningPeriod;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardOpenOption;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.concurrent.ConcurrentHashMap;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;
import tools.jackson.core.JacksonException;
import tools.jackson.databind.json.JsonMapper;

/**
 * The hours already read on a restaurant website, so that the site is not read again (developer, 2026-12-08): one JSON
 * line per reading in {@code hours-cache.file}, loaded at start, the latest line of a site wins. Hours found stay valid
 * 90 days, a reading that found none 30 days. Without a file the entries stay in memory. A site is never stored when
 * it could not be read.
 * <p>
 * Only what a restaurant publishes on its own website is kept, never data from a map or places provider.
 */
@Component
public class WebsiteHoursCache {

    private static final Logger log = LoggerFactory.getLogger(WebsiteHoursCache.class);
    private static final Duration FOUND_VALIDITY = Duration.ofDays(90);
    private static final Duration NONE_VALIDITY = Duration.ofDays(30);

    private record Entry(String site, String at, Map<String, List<OpeningPeriod>> hours) {
    }

    private final Path file;
    private final Clock clock;
    private final JsonMapper mapper;
    private final Map<String, Entry> entries = new ConcurrentHashMap<>();

    public WebsiteHoursCache(@Value("${hours-cache.file:}") String file, Clock clock, JsonMapper mapper) {
        this.file = file == null || file.isBlank() ? null : Path.of(file);
        this.clock = clock;
        this.mapper = mapper;
        load();
    }

    private void load() {
        if (file == null || !Files.isRegularFile(file)) {
            return;
        }
        int broken = 0;
        try {
            for (String line : Files.readAllLines(file)) {
                try {
                    Entry entry = mapper.readValue(line, Entry.class);
                    if (entry != null && entry.site() != null && entry.at() != null) {
                        entries.put(entry.site(), entry);
                    }
                } catch (RuntimeException e) {
                    broken++;
                }
            }
        } catch (IOException e) {
            log.warn("Hours cache {} not read: {}", file, e.getClass().getSimpleName());
        }
        log.info("Hours cache: {} sites loaded, {} lines ignored", entries.size(), broken);
    }

    /** The hours kept for the site, empty when it has none; empty Optional when the site is unknown or its entry is old. */
    public Optional<Map<String, List<OpeningPeriod>>> fresh(String site) {
        Entry entry = entries.get(site);
        if (entry == null) {
            return Optional.empty();
        }
        Duration validity = entry.hours() == null || entry.hours().isEmpty() ? NONE_VALIDITY : FOUND_VALIDITY;
        boolean old = Instant.parse(entry.at()).plus(validity).isBefore(clock.instant());
        return old ? Optional.empty() : Optional.of(entry.hours() == null ? Map.of() : entry.hours());
    }

    /** Keeps what was read on the site; an empty map means the site gave no hours. */
    public synchronized void put(String site, Map<String, List<OpeningPeriod>> hours) {
        Entry entry = new Entry(site, clock.instant().toString(), Map.copyOf(hours));
        entries.put(site, entry);
        if (file == null) {
            return;
        }
        try {
            if (file.getParent() != null) {
                Files.createDirectories(file.getParent());
            }
            Files.writeString(file, mapper.writeValueAsString(entry) + "\n", StandardOpenOption.CREATE,
                    StandardOpenOption.APPEND);
        } catch (IOException | JacksonException e) {
            log.warn("Hours cache {} not written: {}", file, e.getClass().getSimpleName());
        }
    }
}
