package hr.emocio.recoresto.search.osm;

import static org.assertj.core.api.Assertions.assertThat;

import hr.emocio.recoresto.search.api.Position;
import hr.emocio.recoresto.search.config.TestCardEnrichmentProperties;
import hr.emocio.recoresto.search.restaurant.DataProvider;
import hr.emocio.recoresto.search.restaurant.OpeningPeriod;
import hr.emocio.recoresto.search.restaurant.Restaurant;
import java.util.Optional;
import org.junit.jupiter.api.Test;
import tools.jackson.databind.json.JsonMapper;

/** One GeoJSON feature of the imported file becomes one restaurant; nothing is invented. */
class OsmRestaurantMapperTest {

    private static final String POINT = "{\"type\":\"Point\",\"coordinates\":[2.332,48.869]}";

    private final JsonMapper json = JsonMapper.builder().build();
    private final OsmRestaurantMapper mapper = new OsmRestaurantMapper(TestCardEnrichmentProperties.defaults());

    private Optional<Restaurant> map(String geometry, String tags) {
        String extra = tags.isEmpty() ? "" : "," + tags;
        return mapper.map(json.readTree("{\"type\":\"Feature\",\"geometry\":" + geometry
                + ",\"properties\":{\"@type\":\"node\",\"@id\":123,\"amenity\":\"restaurant\"" + extra + "}}"));
    }

    private Restaurant named(String tags) {
        return map(POINT, "\"name\":\"A\"" + (tags.isEmpty() ? "" : "," + tags)).orElseThrow();
    }

    @Test
    void aFeatureBecomesARestaurantMadeOfItsTags() {
        Restaurant restaurant = named("""
                "cuisine":"coffee_shop;italian","addr:housenumber":"3","addr:street":"Rue X","addr:postcode":"75002",
                "addr:city":"Paris","phone":"+33 1","website":"https://a.fr","opening_hours":"Mo 12:00-14:30",
                "diet:vegetarian":"yes","diet:vegan":"no","diet:halal":"only"
                """);

        assertThat(restaurant.name()).isEqualTo("A");
        assertThat(restaurant.location()).isEqualTo(new Position(48.869, 2.332));
        assertThat(restaurant.distanceMeters()).isNull();
        assertThat(restaurant.cuisine()).isEqualTo("coffee_shop;italian");
        assertThat(restaurant.diets()).containsExactly("halal", "vegetarian");
        assertThat(restaurant.openingHours().get("MONDAY")).containsExactly(new OpeningPeriod("12:00", "14:30"));
        assertThat(restaurant.address()).isEqualTo("3 Rue X, 75002 Paris");
        assertThat(restaurant.phone()).isEqualTo("+33 1");
        assertThat(restaurant.website()).isEqualTo("https://a.fr");
        assertThat(restaurant.placeId()).isEqualTo("node/123");
        assertThat(restaurant.attributions()).containsExactly(new DataProvider("© OpenStreetMap contributors",
                "https://www.openstreetmap.org/copyright"));
    }

    @Test
    void thePhotoAndHoursFoundOnTheWebsiteAreUsedWhenPresent() {
        Restaurant restaurant = named("""
                "reco:photo":"https://cdn.example/a.jpg",
                "reco:opening_hours":{"MONDAY":[{"opens":"12:00","closes":"14:00"}]}
                """);

        assertThat(restaurant.photoUrl()).isEqualTo("https://cdn.example/a.jpg");
        assertThat(restaurant.openingHours().get("MONDAY")).containsExactly(new OpeningPeriod("12:00", "14:00"));
    }

    @Test
    void theOsmHoursWinOverTheWebsiteHours() {
        Restaurant restaurant = named("""
                "opening_hours":"Mo 19:00-22:00",
                "reco:opening_hours":{"MONDAY":[{"opens":"12:00","closes":"14:00"}]}
                """);

        assertThat(restaurant.openingHours().get("MONDAY")).containsExactly(new OpeningPeriod("19:00", "22:00"));
    }

    @Test
    void aWebsitePhotoThatIsNotAnHttpAddressAndBrokenWebsiteHoursAreIgnored() {
        Restaurant restaurant = named("""
                "reco:photo":"javascript:alert(1)",
                "reco:opening_hours":{"FUNDAY":[{"opens":"12:00","closes":"14:00"}],"MONDAY":"always"}
                """);

        assertThat(restaurant.photoUrl()).isNull();
        assertThat(restaurant.openingHours()).isNull();
    }

    @Test
    void whatIsNotTaggedStaysAbsent() {
        Restaurant restaurant = named("\"image\":\"https://img/1.jpg\"");

        assertThat(restaurant).extracting(Restaurant::cuisine, Restaurant::diets, Restaurant::openingHours,
                Restaurant::phone, Restaurant::website, Restaurant::photoUrl, Restaurant::priceLevel,
                Restaurant::keywords, Restaurant::menu, Restaurant::signatureDish).containsOnlyNulls();
    }

    @Test
    void aPartialAddressKeepsThePresentPartsAndNoAddressGivesTheCoordinates() {
        assertThat(named("\"addr:postcode\":\"75002\",\"addr:city\":\"Paris\"").address()).isEqualTo("75002 Paris");
        assertThat(named("\"addr:street\":\"Rue X\",\"addr:city\":\"Paris\"").address()).isEqualTo("Rue X, Paris");
        assertThat(named("").address()).isEqualTo("48.86900, 2.33200");
    }

    @Test
    void phoneAndWebsiteFallBackToTheContactTags() {
        Restaurant restaurant = named("\"contact:phone\":\"+33 2\",\"contact:website\":\"https://b.fr\"");

        assertThat(restaurant.phone()).isEqualTo("+33 2");
        assertThat(restaurant.website()).isEqualTo("https://b.fr");
    }

    @Test
    void aWebsiteTheBackendRefusesIsDropped() {
        assertThat(named("\"website\":\"ftp://a.fr\"").website()).isNull();
    }

    @Test
    void aSurfaceIsLocatedByTheCenterOfItsBoundingBox() {
        assertThat(map("{\"type\":\"Polygon\",\"coordinates\":[[[2.0,48.0],[2.4,48.0],[2.4,48.2],[2.0,48.0]]]}",
                "\"name\":\"A\"").orElseThrow().location()).isEqualTo(new Position(48.1, 2.2));
        assertThat(map("{\"type\":\"MultiPolygon\",\"coordinates\":[[[[2.0,48.0],[2.1,48.1],[2.0,48.0]]],"
                + "[[[2.4,48.4],[2.5,48.5],[2.4,48.4]]]]}", "\"name\":\"A\"").orElseThrow().location())
                .isEqualTo(new Position(48.25, 2.25));
    }

    @Test
    void withoutNameCoordinatesAmenityOrIdThereIsNoRestaurant() {
        assertThat(map(POINT, "")).isEmpty();
        assertThat(map(POINT, "\"name\":\"  \"")).isEmpty();
        assertThat(map("{\"type\":\"Point\",\"coordinates\":[2.3,99]}", "\"name\":\"A\"")).isEmpty();
        assertThat(map("{\"type\":\"Point\",\"coordinates\":[\"a\",\"b\"]}", "\"name\":\"A\"")).isEmpty();
        assertThat(map("{\"type\":\"Polygon\",\"coordinates\":[]}", "\"name\":\"A\"")).isEmpty();
        assertThat(map("null", "\"name\":\"A\"")).isEmpty();
        assertThat(mapper.map(json.readTree("{\"geometry\":" + POINT
                + ",\"properties\":{\"@type\":\"node\",\"@id\":1,\"name\":\"A\"}}"))).isEmpty();
        assertThat(mapper.map(json.readTree("{\"geometry\":" + POINT
                + ",\"properties\":{\"amenity\":\"restaurant\",\"name\":\"A\"}}"))).isEmpty();
    }
    @Test
    void theStreetNumberNeedsTheStreet() {
        assertThat(named("\"addr:housenumber\":\"3\",\"addr:city\":\"Paris\"").address()).isEqualTo("Paris");
        assertThat(named("\"addr:housenumber\":\"3\"").address()).isEqualTo("48.86900, 2.33200");
    }

    @Test
    void theAddressFallsBackToTheContactTags() {
        assertThat(named("\"contact:housenumber\":\"41\",\"contact:street\":\"Rue Y\","
                + "\"contact:postcode\":\"75001\",\"contact:city\":\"Paris\"").address())
                .isEqualTo("41 Rue Y, 75001 Paris");
        assertThat(named("\"addr:street\":\"Rue X\",\"contact:street\":\"Rue Y\",\"contact:city\":\"Paris\"")
                .address()).isEqualTo("Rue X, Paris");
    }

    @Test
    void anUnusableWebsiteGivesWayToAUsableContactWebsite() {
        assertThat(named("\"website\":\"www.a.fr\",\"contact:website\":\"https://b.fr\"").website())
                .isEqualTo("https://b.fr");
    }

    @Test
    void theNameAndTheCuisineAreCutAtAHundredCharacters() {
        String longText = "x".repeat(150);
        Restaurant restaurant = map(POINT, "\"name\":\"" + longText + "\",\"cuisine\":\"" + longText + "\"")
                .orElseThrow();

        assertThat(restaurant.name()).hasSize(100);
        assertThat(restaurant.cuisine()).hasSize(100);
    }
}
