package hr.emocio.recoresto.search.enrichment;

import static org.assertj.core.api.Assertions.assertThat;

import hr.emocio.recoresto.search.config.CardEnrichmentProperties;
import hr.emocio.recoresto.search.config.TestCardEnrichmentProperties;
import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.io.OutputStreamWriter;
import java.io.Writer;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Duration;
import java.util.List;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.zip.GZIPInputStream;
import java.util.zip.GZIPOutputStream;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

/** The data enrichment reads each restaurant website once and writes what it found next to the OSM tags. */
class DataEnrichmentJobTest {

    private static final String PAGE = "<html><head><meta property=\"og:image\" content=\"/salle.jpg\">"
            + "<script type=\"application/ld+json\">{\"@type\":\"Restaurant\",\"openingHours\":\"Mo 12:00-14:00\"}"
            + "</script></head></html>";

    @TempDir
    Path dir;

    private FakeWebsite site;
    private ExecutorService executor;
    private DataEnrichmentJob job;
    private CardEnrichmentProperties properties;

    @BeforeEach
    void setUp() throws Exception {
        site = new FakeWebsite();
        executor = Executors.newFixedThreadPool(4);
        properties = TestCardEnrichmentProperties.allowingPort(site.port());
        SafeWebFetcher fetcher = new SafeWebFetcher(properties, SafeWebFetcher::resolve,
                address -> address.isLoopbackAddress() || SafeWebFetcher.isPublic(address));
        CardEnrichmentService service = new CardEnrichmentService(fetcher, new WebsitePageReader(properties),
                new LargestImageRule(), properties, executor);
        job = new DataEnrichmentJob(service, fetcher, properties, Duration.ZERO, 2);
    }

    @AfterEach
    void tearDown() {
        site.close();
        executor.shutdownNow();
    }

    private static String feature(int id, String website) {
        return "\u001e{\"type\":\"Feature\",\"geometry\":{\"type\":\"Point\",\"coordinates\":[2.3,48.8]},"
                + "\"properties\":{\"@type\":\"node\",\"@id\":" + id + ",\"amenity\":\"restaurant\",\"name\":\"R" + id
                + "\"" + (website == null ? "" : ",\"website\":\"" + website + "\"") + "}}";
    }

    private Path input(String... features) throws IOException {
        Path in = dir.resolve("in.gz");
        try (Writer out = new OutputStreamWriter(new GZIPOutputStream(Files.newOutputStream(in)),
                StandardCharsets.UTF_8)) {
            out.write("{\"osm_timestamp\":\"2026-12-03T23:00:51Z\"}\n");
            for (String feature : features) {
                out.write(feature + "\n");
            }
        }
        return in;
    }

    private List<String> read(Path file) throws IOException {
        try (BufferedReader in = new BufferedReader(new InputStreamReader(
                new GZIPInputStream(Files.newInputStream(file)), StandardCharsets.UTF_8))) {
            return in.lines().toList();
        }
    }

    @Test
    void whatTheWebsiteGivesIsWrittenNextToTheTagsAndTheOthersAreKept() throws Exception {
        site.html("/", PAGE).image("/salle.jpg");
        String website = site.url("/").toString();
        Path out = dir.resolve("out.gz");

        DataEnrichmentJob.Counts counts = job.run(input(feature(1, website), feature(2, null), feature(3, website)),
                out, 0);

        List<String> lines = read(out);
        assertThat(lines).hasSize(4);
        assertThat(lines.get(0)).contains("osm_timestamp");
        assertThat(lines.get(1)).startsWith("\u001e").contains("\"reco:photo\":\"" + site.url("/salle.jpg") + "\"")
                .contains("\"reco:opening_hours\":{\"MONDAY\":[{\"opens\":\"12:00\",\"closes\":\"14:00\"}]}");
        assertThat(lines.get(2)).doesNotContain("reco:");
        assertThat(lines.get(3)).contains("reco:photo");
        assertThat(counts).isEqualTo(new DataEnrichmentJob.Counts(1, 1, 1, 0));
        assertThat(site.paths()).containsOnlyOnce("/").contains("/robots.txt");
    }

    @Test
    void aSiteThatForbidsRobotsIsNotRead() throws Exception {
        site.html("/", PAGE).image("/salle.jpg");
        site.on("/robots.txt", exchange -> FakeWebsite.send(exchange, 200, "text/plain",
                "User-agent: *\nDisallow: /\n".getBytes(StandardCharsets.UTF_8)));
        Path out = dir.resolve("out.gz");

        DataEnrichmentJob.Counts counts = job.run(input(feature(1, site.url("/").toString())), out, 0);

        assertThat(read(out).get(1)).doesNotContain("reco:");
        assertThat(counts.skippedByRobots()).isEqualTo(1);
        assertThat(site.paths()).doesNotContain("/");
    }

    @Test
    void aSiteThatFailsUnexpectedlyIsSkippedAndTheOthersAreStillRead() throws Exception {
        site.html("/ok", PAGE).image("/salle.jpg");
        CardEnrichmentService flaky = org.mockito.Mockito.mock(CardEnrichmentService.class);
        org.mockito.Mockito.when(flaky.enrich(org.mockito.ArgumentMatchers.any())).thenAnswer(call -> {
            if (call.<WebsiteAddress>getArgument(0).uri().getPath().equals("/boom")) {
                throw new IllegalStateException("boom");
            }
            return CardEnrichment.photo(site.url("/salle.jpg").toString(), EnrichmentOutcome.SHARING_IMAGE);
        });
        SafeWebFetcher fetcher = new SafeWebFetcher(properties, SafeWebFetcher::resolve,
                address -> address.isLoopbackAddress() || SafeWebFetcher.isPublic(address));
        DataEnrichmentJob tolerant = new DataEnrichmentJob(flaky, fetcher, properties, Duration.ZERO, 2);
        Path out = dir.resolve("out.gz");

        DataEnrichmentJob.Counts counts = tolerant.run(
                input(feature(1, site.url("/boom").toString()), feature(2, site.url("/ok").toString())), out, 0);

        assertThat(counts.photos()).isEqualTo(1);
        assertThat(read(out).get(2)).contains("reco:photo");
    }

    @Test
    void theLimitCapsTheNumberOfWebsitesRead() throws Exception {
        site.html("/a", PAGE).html("/b", PAGE).image("/salle.jpg");
        Path out = dir.resolve("out.gz");

        DataEnrichmentJob.Counts counts = job.run(
                input(feature(1, site.url("/a").toString()), feature(2, site.url("/b").toString())), out, 1);

        assertThat(counts.websites()).isEqualTo(1);
        assertThat(site.paths()).doesNotContain("/b");
    }
}
