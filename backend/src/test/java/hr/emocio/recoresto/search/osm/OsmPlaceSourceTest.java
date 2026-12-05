package hr.emocio.recoresto.search.osm;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import ch.qos.logback.classic.Logger;
import ch.qos.logback.classic.spi.ILoggingEvent;
import ch.qos.logback.core.read.ListAppender;
import hr.emocio.recoresto.search.api.Position;
import hr.emocio.recoresto.search.config.OsmProperties;
import hr.emocio.recoresto.search.config.TestCardEnrichmentProperties;
import hr.emocio.recoresto.search.restaurant.Place;
import hr.emocio.recoresto.search.restaurant.PlaceQuery;
import java.io.IOException;
import java.io.InputStreamReader;
import java.io.BufferedReader;
import java.io.OutputStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.zip.GZIPInputStream;
import java.util.zip.GZIPOutputStream;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.slf4j.LoggerFactory;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

class OsmPlaceSourceTest {

    private static final Path FIXTURE = Path.of("src/test/resources/osm/opera.geojsonseq.gz");
    private static final Position OPERA = new Position(48.8708, 2.3318);
    private static final String HEADER = "{\"osm_timestamp\":\"2026-12-03T23:00:51Z\"}\n";

    private final JsonMapper json = JsonMapper.builder().build();

    @TempDir
    Path directory;

    private OsmPlaceSource source(String file) {
        return new OsmPlaceSource(new OsmProperties(file),
                new OsmRestaurantMapper(TestCardEnrichmentProperties.defaults()), json);
    }

    private static List<Place> search(OsmPlaceSource source, double radius) {
        return source.search(new PlaceQuery("restaurant", OPERA, radius, List.of()));
    }

    private Path gzip(String content) throws IOException {
        Path file = directory.resolve("r.geojsonseq.gz");
        try (OutputStream out = new GZIPOutputStream(Files.newOutputStream(file))) {
            out.write(content.getBytes(StandardCharsets.UTF_8));
        }
        return file;
    }

    private static String feature(int id, double latitude) {
        return "{\"type\":\"Feature\",\"geometry\":{\"type\":\"Point\",\"coordinates\":[2.3318," + latitude
                + "]},\"properties\":{\"@type\":\"node\",\"@id\":" + id
                + ",\"amenity\":\"restaurant\",\"name\":\"R" + id + "\"}}\n";
    }

    /** The expected ids are read from the fixture itself, points only needing no geometry work. */
    private List<String> pointIdsWithin(double radius) throws IOException {
        List<String> ids = new ArrayList<>();
        try (BufferedReader lines = new BufferedReader(new InputStreamReader(
                new GZIPInputStream(Files.newInputStream(FIXTURE)), StandardCharsets.UTF_8))) {
            lines.lines().skip(1).map(line -> json.readTree(line.replace("\u001e", ""))).forEach(feature -> {
                JsonNode c = feature.path("geometry").path("coordinates");
                JsonNode p = feature.path("properties");
                if (feature.path("geometry").path("type").asString().equals("Point") && p.has("name")
                        && OPERA.distanceMetersTo(new Position(c.path(1).asDouble(), c.path(0).asDouble())) <= radius) {
                    ids.add(p.path("@type").asString() + "/" + p.path("@id").asLong());
                }
            });
        }
        return ids;
    }

    @Test
    void onlyTheRestaurantsOfTheRadiusAreGivenNearestFirst() throws IOException {
        List<Place> places = search(source(FIXTURE.toString()), 300);

        assertThat(places).extracting(p -> p.restaurant().placeId())
                .filteredOn(id -> id.startsWith("node/"))
                .isNotEmpty().containsExactlyInAnyOrderElementsOf(pointIdsWithin(300));
        assertThat(places).extracting(p -> p.restaurant().placeId()).doesNotHaveDuplicates().doesNotContainNull();
        assertThat(places).extracting(p -> p.restaurant().distanceMeters())
                .isSorted().allSatisfy(distance -> assertThat(distance).isBetween(0, 300));
        assertThat(places).allSatisfy(p -> {
            assertThat(p.isRestaurant()).isTrue();
            assertThat(p.closed()).isFalse();
            assertThat(p.rating()).isNull();
            assertThat(p.reviews()).isZero();
            assertThat(p.summary()).isNull();
        });
    }

    @Test
    void recordSeparatorsAreIgnoredAndUnreadableLinesSkippedAndTheDataDateIsLogged() throws IOException {
        Path file = gzip(HEADER + "\u001e" + feature(2, 48.872) + "not json\n" + "{}\n" + "\u001e" + feature(1, 48.871)
                + feature(3, 48.9));
        Logger logger = (Logger) LoggerFactory.getLogger(OsmPlaceSource.class);
        ListAppender<ILoggingEvent> appender = new ListAppender<>();
        appender.start();
        logger.addAppender(appender);
        try {
            assertThat(search(source(file.toString()), 500)).extracting(p -> p.restaurant().name())
                    .containsExactly("R1", "R2");
        } finally {
            logger.detachAppender(appender);
        }
        assertThat(appender.list).extracting(ILoggingEvent::getFormattedMessage)
                .anySatisfy(message -> assertThat(message).contains("2026-12-03T23:00:51Z", "3 restaurants", "2 lines"));
    }

    private void fails(String file) {
        assertThatThrownBy(() -> source(file)).isInstanceOf(IllegalStateException.class)
                .hasMessageContaining("OSM_DATA_FILE");
    }

    @Test
    void anUnusableFileStopsTheStartupAndNamesTheSetting() throws IOException {
        fails("");
        fails(null);
        fails(directory.resolve("absent.gz").toString());
        fails(Files.createFile(directory.resolve("empty.gz")).toString());
        fails(Files.writeString(directory.resolve("plain.gz"), HEADER).toString());
        fails(gzip("").toString());
        fails(gzip(feature(1, 48.871)).toString());
        fails(gzip("not json\n").toString());
        fails(gzip(HEADER).toString());
        fails(gzip(HEADER + "{}\n").toString());
    }
}
