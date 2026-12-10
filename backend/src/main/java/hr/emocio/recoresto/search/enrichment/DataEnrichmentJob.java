package hr.emocio.recoresto.search.enrichment;

import hr.emocio.recoresto.search.config.CardEnrichmentProperties;
import java.io.BufferedReader;
import java.io.BufferedWriter;
import java.io.IOException;
import java.io.InputStreamReader;
import java.io.OutputStreamWriter;
import java.io.UncheckedIOException;
import java.net.URI;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.time.Duration;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.stream.Stream;
import java.util.zip.GZIPInputStream;
import java.util.zip.GZIPOutputStream;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;
import tools.jackson.databind.node.ObjectNode;

/**
 * Offline pass over the imported restaurant file: reads each distinct restaurant website once, with the same code as
 * the live card enrichment ({@link CardEnrichmentService}), and writes the photo address and the opening hours it
 * found as {@code reco:photo} and {@code reco:opening_hours} next to the OpenStreetMap tags. Polite: the
 * {@code robots.txt} of a site is honoured, the pages of one site are read one at a time with a pause between them,
 * and only the address of a photo is kept, never the image. Run by hand after each import, never on the server.
 */
public final class DataEnrichmentJob {

    private static final Logger log = LoggerFactory.getLogger(DataEnrichmentJob.class);
    private static final String RECORD_SEPARATOR = "\u001e";
    private static final JsonMapper JSON = JsonMapper.builder().build();

    /** What a run did: distinct websites read, with a photo, with hours, and left alone because of robots.txt. */
    public record Counts(int websites, int photos, int hours, int skippedByRobots) {
    }

    private final CardEnrichmentService service;
    private final SafeWebFetcher fetcher;
    private final CardEnrichmentProperties properties;
    private final Duration pause;
    private final int parallelism;

    /**
     * @param pause wait between two pages of the same site
     * @param parallelism sites read at the same time; not above {@code card-enrichment.executor-size}, or the wait for a
     *        free slot is counted in the time budget of each site
     */
    public DataEnrichmentJob(CardEnrichmentService service, SafeWebFetcher fetcher,
            CardEnrichmentProperties properties, Duration pause, int parallelism) {
        this.service = service;
        this.fetcher = fetcher;
        this.properties = properties;
        this.pause = pause;
        this.parallelism = parallelism;
    }

    /** @param limit the most websites to read, 0 for all of them */
    public Counts run(Path input, Path output, int limit) throws IOException {
        Map<String, WebsiteAddress> websites = websites(input, limit);
        Map<String, List<WebsiteAddress>> bySite = new LinkedHashMap<>();
        websites.values().forEach(w -> bySite.computeIfAbsent(siteOf(w.uri()), k -> new ArrayList<>()).add(w));

        Map<String, CardEnrichment> found = new ConcurrentHashMap<>();
        AtomicInteger skipped = new AtomicInteger();
        ExecutorService pool = Executors.newFixedThreadPool(parallelism);
        try {
            var tasks = bySite.values().stream()
                    .map(site -> pool.submit(() -> readSite(site, found, skipped))).toList();
            for (Future<?> task : tasks) {
                task.get();
            }
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            throw new IllegalStateException("Interrupted", e);
        } catch (java.util.concurrent.ExecutionException e) {
            throw new IllegalStateException("A site failed unexpectedly", e.getCause());
        } finally {
            pool.shutdownNow();
        }
        write(input, output, found);
        return new Counts(websites.size(),
                (int) found.values().stream().filter(e -> e.photoUrl() != null).count(),
                (int) found.values().stream().filter(e -> e.openingHours() != null).count(), skipped.get());
    }

    private void readSite(List<WebsiteAddress> site, Map<String, CardEnrichment> found, AtomicInteger skipped) {
        URI first = site.get(0).uri();
        RobotsTxt robots;
        try {
            URI robotsUrl = first.resolve("/robots.txt");
            robots = RobotsTxt.parse(fetcher.robotsTxt(robotsUrl, Deadline.after(
                    Duration.ofSeconds(properties.budgetSeconds()))), properties.userAgent());
        } catch (FetchException e) {
            log.info("robots.txt unreadable ({}), site left alone: {}", e.outcome(), first.getHost());
            return;
        } catch (RuntimeException e) {
            log.warn("Site skipped after an unexpected failure ({}): {}", e.getClass().getSimpleName(), first.getHost());
            return;
        }
        for (int i = 0; i < site.size(); i++) {
            WebsiteAddress address = site.get(i);
            String path = address.uri().getRawPath() == null || address.uri().getRawPath().isEmpty() ? "/"
                    : address.uri().getRawPath();
            if (!robots.allows(path)) {
                skipped.incrementAndGet();
                continue;
            }
            try {
                CardEnrichment enrichment = service.enrich(address);
                if (enrichment.photoUrl() != null || enrichment.openingHours() != null) {
                    found.put(address.uri().toString(), enrichment);
                }
            } catch (RuntimeException e) {
                // One odd site must not cost the whole pass (30 000 sites, ~25 min).
                log.warn("Site skipped after an unexpected failure ({}): {}", e.getClass().getSimpleName(),
                        address.uri().getHost());
            }
            if (i < site.size() - 1 && !pause.isZero()) {
                try {
                    Thread.sleep(pause);
                } catch (InterruptedException e) {
                    Thread.currentThread().interrupt();
                    return;
                }
            }
        }
    }

    private static String siteOf(URI uri) {
        return uri.getScheme() + "://" + uri.getHost() + ":" + uri.getPort();
    }

    /** The distinct websites of the restaurants, in file order, as the mapper reads them. */
    private Map<String, WebsiteAddress> websites(Path input, int limit) throws IOException {
        Map<String, WebsiteAddress> websites = new LinkedHashMap<>();
        try (BufferedReader in = reader(input)) {
            in.readLine();
            for (String line = in.readLine(); line != null && (limit == 0 || websites.size() < limit);
                    line = in.readLine()) {
                websiteOf(parse(line)).ifPresent(w -> websites.putIfAbsent(w.uri().toString(), w));
            }
        }
        return websites;
    }

    private java.util.Optional<WebsiteAddress> websiteOf(JsonNode feature) {
        JsonNode tags = feature.path("properties");
        return Stream.of("website", "contact:website").map(key -> tags.path(key).asString(""))
                .map(value -> WebsiteAddress.parse(value, properties.allowedPorts()))
                .flatMap(java.util.Optional::stream).findFirst();
    }

    private void write(Path input, Path output, Map<String, CardEnrichment> found) throws IOException {
        Path tmp = output.resolveSibling(output.getFileName() + ".tmp");
        try (BufferedReader in = reader(input);
                BufferedWriter out = new BufferedWriter(new OutputStreamWriter(
                        new GZIPOutputStream(Files.newOutputStream(tmp)), StandardCharsets.UTF_8))) {
            out.write(in.readLine() + "\n");
            for (String line = in.readLine(); line != null; line = in.readLine()) {
                JsonNode feature = parse(line);
                CardEnrichment enrichment = websiteOf(feature)
                        .map(w -> found.get(w.uri().toString())).orElse(null);
                if (enrichment == null || !(feature.path("properties") instanceof ObjectNode tags)) {
                    out.write(line + "\n");
                    continue;
                }
                if (enrichment.photoUrl() != null) {
                    tags.put("reco:photo", enrichment.photoUrl());
                }
                if (enrichment.openingHours() != null) {
                    tags.set("reco:opening_hours", JSON.valueToTree(enrichment.openingHours()));
                }
                out.write((line.startsWith(RECORD_SEPARATOR) ? RECORD_SEPARATOR : "")
                        + JSON.writeValueAsString(feature) + "\n");
            }
        } catch (UncheckedIOException | IOException e) {
            Files.deleteIfExists(tmp);
            throw e;
        }
        Files.move(tmp, output, StandardCopyOption.REPLACE_EXISTING);
    }

    private static JsonNode parse(String line) {
        return JSON.readTree(line.startsWith(RECORD_SEPARATOR) ? line.substring(1) : line);
    }

    private static BufferedReader reader(Path file) throws IOException {
        return new BufferedReader(new InputStreamReader(new GZIPInputStream(Files.newInputStream(file)),
                StandardCharsets.UTF_8));
    }
}
