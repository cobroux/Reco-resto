package hr.emocio.recoresto.search.enrichment;

import hr.emocio.recoresto.search.config.CardEnrichmentProperties;
import java.nio.file.Path;
import java.time.Duration;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.boot.SpringApplication;
import org.springframework.context.ConfigurableApplicationContext;
import org.springframework.context.annotation.Profile;
import org.springframework.stereotype.Component;

/**
 * Runs {@link DataEnrichmentJob} then stops the application. Only with the {@code enrich-data} profile:
 * {@code mvn -f backend spring-boot:run -Dspring-boot.run.profiles=enrich-data
 * -Dspring-boot.run.arguments="--input=in.gz --output=out.gz --limit=500"} (docs/deployment.md).
 */
@Component
@Profile("enrich-data")
class DataEnrichmentRunner implements ApplicationRunner {

    private static final Logger log = LoggerFactory.getLogger(DataEnrichmentRunner.class);
    private static final Duration PAUSE_BETWEEN_PAGES_OF_A_SITE = Duration.ofSeconds(1);

    private final CardEnrichmentService service;
    private final SafeWebFetcher fetcher;
    private final CardEnrichmentProperties properties;
    private final ConfigurableApplicationContext context;

    DataEnrichmentRunner(CardEnrichmentService service, SafeWebFetcher fetcher, CardEnrichmentProperties properties,
            ConfigurableApplicationContext context) {
        this.service = service;
        this.fetcher = fetcher;
        this.properties = properties;
        this.context = context;
    }

    @Override
    public void run(ApplicationArguments args) throws Exception {
        int[] status = {0};
        try {
            Path input = Path.of(option(args, "input"));
            Path output = Path.of(option(args, "output"));
            int limit = args.containsOption("limit") ? Integer.parseInt(option(args, "limit")) : 0;
            DataEnrichmentJob job = new DataEnrichmentJob(service, fetcher, properties,
                    PAUSE_BETWEEN_PAGES_OF_A_SITE, properties.executorSize());
            log.info("Data enrichment done: {}", job.run(input, output, limit));
        } catch (Exception e) {
            log.error("Data enrichment failed: {}", e.toString());
            status[0] = 1;
        }
        System.exit(SpringApplication.exit(context, () -> status[0]));
    }

    private static String option(ApplicationArguments args, String name) {
        var values = args.getOptionValues(name);
        if (values == null || values.size() != 1) {
            throw new IllegalArgumentException("Missing --" + name + "=<value>");
        }
        return values.get(0);
    }
}
