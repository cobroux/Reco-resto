package hr.emocio.recoresto.search.enrichment;

import static org.assertj.core.api.Assertions.assertThat;

import hr.emocio.recoresto.search.config.CardEnrichmentProperties;
import hr.emocio.recoresto.search.config.TestCardEnrichmentProperties;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

/** A hacked website (online gambling spam) gives no photo and no hours, and the model is not asked about it. */
class CardEnrichmentSpamPageTest {

    private static final String SPAM_HEAD = "<title>Slot88 Situs Slot Gacor Link Resmi Slot777 Jackpot</title>"
            + "<meta property=\"og:image\" content=\"/banniere.png\">"
            + "<script type=\"application/ld+json\">{\"@type\":\"Restaurant\",\"openingHours\":\"Mo 12:00-14:00\"}"
            + "</script>";

    private FakeWebsite site;
    private ExecutorService executor;
    private CardEnrichmentProperties properties;
    private CardEnrichmentService service;
    private final List<String> asked = new ArrayList<>();

    @BeforeEach
    void setUp() throws Exception {
        site = new FakeWebsite();
        executor = Executors.newFixedThreadPool(4);
        properties = TestCardEnrichmentProperties.allowingPort(site.port());
        SafeWebFetcher fetcher = new SafeWebFetcher(properties, SafeWebFetcher::resolve,
                address -> address.isLoopbackAddress() || SafeWebFetcher.isPublic(address));
        HoursFromText hours = (siteKey, text, deadline) -> {
            asked.add(siteKey);
            return Map.of();
        };
        service = new CardEnrichmentService(fetcher, new WebsitePageReader(properties), new LargestImageRule(),
                properties, executor, Optional.of(hours));
    }

    @AfterEach
    void tearDown() {
        site.close();
        executor.shutdownNow();
    }

    @Test
    void aHackedPageGivesNoPhotoNoHoursAndNoModelRequest() {
        site.html("/", "<html><head>" + SPAM_HEAD + "</head><body><p>Horaires lundi 12h-14h</p></body></html>")
                .image("/banniere.png");

        CardEnrichment answer = service.enrich(WebsiteAddress.of(site.url("/"), properties.allowedPorts()).orElseThrow());

        assertThat(answer.photoUrl()).isNull();
        assertThat(answer.openingHours()).isNull();
        assertThat(asked).isEmpty();
    }
}
