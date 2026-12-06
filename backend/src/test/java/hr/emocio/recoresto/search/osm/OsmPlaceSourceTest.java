package hr.emocio.recoresto.search.osm;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import ch.qos.logback.classic.Logger;
import ch.qos.logback.classic.spi.ILoggingEvent;
import ch.qos.logback.core.read.ListAppender;
import hr.emocio.recoresto.search.api.Position;
import hr.emocio.recoresto.search.config.OsmProperties;
import hr.emocio.recoresto.search.config.TestCardEnrichmentProperties;
import hr.emocio.recoresto.search.config.ToolSearchProperties;
import java.util.Map;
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

    private static final ToolSearchProperties LIMITS = new ToolSearchProperties(300, 2500, 100, 120, 20, 3, 2,
            List.of("pizza", "italian", "asian", "seafood", "steak_house"),
            Map.of("pizza", List.of("pizz"), "italian", List.of("italien", "trattoria"),
                    "seafood", List.of("fruits de mer"), "steak_house", List.of("steakhouse")));

    private final JsonMapper json = JsonMapper.builder().build();

    @TempDir
    Path directory;

    private OsmPlaceSource source(String file) {
        return new OsmPlaceSource(new OsmProperties(file), LIMITS,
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

    private static String tagged(int id, double latitude, String name, String tags) {
        return feature(id, latitude).replace("\"R" + id + "\"", "\"" + name + "\"" + tags);
    }

    private static String cuisine(String value) {
        return ",\"cuisine\":\"" + value + "\"";
    }

    private List<String> names(OsmPlaceSource source, String text, String... cuisines) {
        return source.search(new PlaceQuery(text, OPERA, 2500, List.of(cuisines))).stream()
                .map(p -> p.restaurant().name()).toList();
    }

    /** Nearest first: ids and latitudes grow together. */
    private OsmPlaceSource known(String... rows) throws IOException {
        StringBuilder content = new StringBuilder(HEADER);
        for (int i = 0; i < rows.length; i += 2) {
            content.append(tagged(i / 2 + 1, 48.871 + i * 0.0005, rows[i], rows[i + 1]));
        }
        return source(gzip(content.toString()).toString());
    }

    @Test
    void aCuisineKeepsTheTaggedOrNamedRestaurantsOnly() throws IOException {
        OsmPlaceSource source = known(
                "Chez Anna", cuisine("italian;pizza"),
                "Bistrot", cuisine("french"),
                "Sans Tag", "",
                "PÍZZERIA Luigi", "",
                "Tokyo", cuisine("sushi; Japanese"),
                "Le Steak House", "",
                "Coffee House", "",
                "Caucasian Grill", "",
                "L'Asian Wok", "",
                "Trattoria Roma", "",
                "Le Steakhouse", "",
                "Aux Fruits de Mer", "");

        assertThat(names(source, "restaurant", "pizza")).containsExactly("Chez Anna", "PÍZZERIA Luigi");
        assertThat(names(source, "restaurant", "pizza", "japanese"))
                .containsExactly("Chez Anna", "PÍZZERIA Luigi", "Tokyo");
        assertThat(names(source, "restaurant", "steak_house")).containsExactly("Le Steak House", "Le Steakhouse");
        // start of a word only: "asian" is in "Caucasian" but does not start it
        assertThat(names(source, "restaurant", "asian")).containsExactly("L'Asian Wok");
        assertThat(names(source, "restaurant", "italian")).containsExactly("Chez Anna", "Trattoria Roma");
        assertThat(names(source, "restaurant", "seafood")).containsExactly("Aux Fruits de Mer");
    }

    @Test
    void theNamesMatchingTheWordsOfTheQueryComeFirstWithoutFilteringByName() throws IOException {
        OsmPlaceSource source = known(
                "Restaurant du Coin", "",
                "Bar Nem", "",
                "Crêperie Bretonne", "",
                "La Creperie", "",
                "Supercreperie", "");

        // accents and case ignored, nearest first among the matches, then the others
        assertThat(names(source, "une CRÊPERIE"))
                .containsExactly("Crêperie Bretonne", "La Creperie", "Restaurant du Coin", "Bar Nem", "Supercreperie");
        // words under 4 letters and "restaurant" do not count
        assertThat(names(source, "restaurant nem bar"))
                .containsExactly("Restaurant du Coin", "Bar Nem", "Crêperie Bretonne", "La Creperie", "Supercreperie");
    }

    @Test
    void aCuisineAndTheQueryNameCombine() throws IOException {
        OsmPlaceSource source = known(
                "Chez Anna", cuisine("pizza"),
                "Luigi", cuisine("pizza"),
                "Luigi Burger", cuisine("burger"));

        assertThat(names(source, "pizza luigi", "pizza")).containsExactly("Luigi", "Chez Anna");
    }

    @Test
    void aDietOnlyTagIsADiet() throws IOException {
        OsmPlaceSource source = known("Vert", ",\"diet:vegan\":\"only\",\"diet:halal\":\"no\"");

        assertThat(search(source, 500)).singleElement()
                .satisfies(p -> assertThat(p.restaurant().diets()).containsExactly("vegan"));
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
