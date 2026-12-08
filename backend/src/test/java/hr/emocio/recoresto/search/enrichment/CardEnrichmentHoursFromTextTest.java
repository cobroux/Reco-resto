package hr.emocio.recoresto.search.enrichment;

import static org.assertj.core.api.Assertions.assertThat;

import hr.emocio.recoresto.search.config.CardEnrichmentProperties;
import hr.emocio.recoresto.search.config.TestCardEnrichmentProperties;
import hr.emocio.recoresto.search.restaurant.OpeningPeriod;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

/** When the page declares no hours, the card enrichment asks for them to be read in the page text. */
class CardEnrichmentHoursFromTextTest {

    private static final Map<String, List<OpeningPeriod>> READ = Map.of("MONDAY",
            List.of(new OpeningPeriod("12:00", "14:00")));
    private static final String JSON_LD = "<script type=\"application/ld+json\">"
            + "{\"@type\":\"Restaurant\",\"openingHours\":\"Tu 19:00-22:00\"}</script>";

    private FakeWebsite site;
    private ExecutorService executor;
    private CardEnrichmentProperties properties;
    private SafeWebFetcher fetcher;
    private final List<String> asked = new ArrayList<>();

    @BeforeEach
    void setUp() throws Exception {
        site = new FakeWebsite();
        executor = Executors.newFixedThreadPool(4);
        properties = TestCardEnrichmentProperties.allowingPort(site.port());
        fetcher = new SafeWebFetcher(properties, SafeWebFetcher::resolve,
                address -> address.isLoopbackAddress() || SafeWebFetcher.isPublic(address));
    }

    @AfterEach
    void tearDown() {
        site.close();
        executor.shutdownNow();
    }

    private CardEnrichmentService service(HoursFromText hours) {
        return new CardEnrichmentService(fetcher, new WebsitePageReader(properties), new LargestImageRule(),
                properties, executor, Optional.ofNullable(hours));
    }

    private HoursFromText reader() {
        return (siteKey, text, deadline) -> {
            asked.add(siteKey + " | " + text);
            return READ;
        };
    }

    private WebsiteAddress website() {
        return WebsiteAddress.of(site.url("/"), properties.allowedPorts()).orElseThrow();
    }

    private static String page(String head, String body) {
        return "<html><head>" + head + "</head><body>" + body + "</body></html>";
    }

    @Test
    void theHoursReadInThePageTextAreReturned() {
        site.html("/", page("", "<h2>Nos horaires</h2><p>Lundi 12h-14h</p>"));

        CardEnrichment answer = service(reader()).enrich(website());

        assertThat(answer.openingHours()).isEqualTo(READ);
        assertThat(asked).hasSize(1);
        assertThat(asked.get(0)).startsWith(site.url("/").toString()).contains("Lundi 12h-14h");
    }

    @Test
    void thePageIsReadEvenWhenItHasNoHoursText() {
        site.html("/", page("", "<p>Bienvenue</p>"));

        service(reader()).enrich(website());

        assertThat(asked).hasSize(1);
        assertThat(asked.get(0)).endsWith("| null");
    }

    @Test
    void hoursDeclaredByThePageAreNotReadAgain() {
        site.html("/", page(JSON_LD, "<p>Lundi 12h-14h horaires</p>"));

        CardEnrichment answer = service(reader()).enrich(website());

        assertThat(answer.openingHours()).containsOnlyKeys("TUESDAY");
        assertThat(asked).isEmpty();
    }

    @Test
    void withoutAReaderTheEnrichmentIsAsBefore() {
        site.html("/", page("", "<h2>Nos horaires</h2><p>Lundi 12h-14h</p>"));

        assertThat(service(null).enrich(website()).openingHours()).isNull();
    }
}
