package hr.emocio.recoresto.search.google;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import hr.emocio.recoresto.search.api.Position;
import hr.emocio.recoresto.search.config.TestCardEnrichmentProperties;
import hr.emocio.recoresto.search.restaurant.Place;
import hr.emocio.recoresto.search.restaurant.PlaceQuery;
import java.util.Arrays;
import java.util.List;
import java.util.Locale;
import org.junit.jupiter.api.Test;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

class GooglePlaceSourceTest {

    private static final Position HERE = new Position(48.87, 2.33);

    private final JsonMapper json = JsonMapper.builder().build();
    private final GooglePlacesClient client = mock(GooglePlacesClient.class);
    private final GooglePlaceSource source = new GooglePlaceSource(client,
            new GooglePlaceMapper(TestCardEnrichmentProperties.defaults()));

    private List<Place> search(String... places) {
        List<JsonNode> nodes = Arrays.stream(places).map(json::readTree).toList();
        when(client.searchText("pizza", HERE, 500, List.of("PRICE_LEVEL_VERY_EXPENSIVE"))).thenReturn(nodes);
        return source.search(new PlaceQuery("pizza", HERE, 500, List.of("very_expensive")));
    }

    @Test
    void mapsTheGoogleFieldsToAPlace() {
        Place place = search("""
                {"id":"p1","displayName":{"text":"A"},"primaryType":"restaurant","types":["vegan_restaurant"],"rating":4.5,
                 "userRatingCount":12,"editorialSummary":{"text":" Bon "}}""").getFirst();

        assertThat(place.restaurant().placeId()).isEqualTo("p1");
        assertThat(place.isRestaurant()).isTrue();
        assertThat(place.closed()).isFalse();
        assertThat(place.restaurant().diets()).containsExactly("vegan");
        assertThat(place.rating()).isEqualTo(4.5);
        assertThat(place.reviews()).isEqualTo(12);
        assertThat(place.summary()).isEqualTo("Bon");
    }

    @Test
    void flagsClosedAndNonRestaurantPlacesAndLeavesAbsentFieldsEmpty() {
        Place place = search("""
                {"id":"p1","displayName":{"text":"A"},"primaryType":"bar",
                 "businessStatus":"CLOSED_PERMANENTLY"}""").getFirst();

        assertThat(place.isRestaurant()).isFalse();
        assertThat(place.closed()).isTrue();
        assertThat(place.rating()).isNull();
        assertThat(place.summary()).isNull();
    }

    /** 008 D9 (3). */
    @Test
    void onlyClosedAndFutureStatusesAreClosed() {
        List<Place> places = search("""
                {"id":"1","displayName":{"text":"A"},"businessStatus":"OPERATIONAL"}""", """
                {"id":"2","displayName":{"text":"B"}}""", """
                {"id":"3","displayName":{"text":"C"},"businessStatus":"CLOSED_TEMPORARILY"}""", """
                {"id":"4","displayName":{"text":"D"},"businessStatus":"CLOSED_PERMANENTLY"}""", """
                {"id":"5","displayName":{"text":"E"},"businessStatus":"FUTURE_OPENING"}""");

        assertThat(places).extracting(Place::closed).containsExactly(false, false, true, true, true);
    }

    /** The Google tables and the neutral vocabulary of PlaceQuery must not drift apart. */
    @Test
    void theGoogleTablesCoverExactlyTheQueryVocabulary() {
        assertThat(GooglePlaceTypes.DIET_TYPES.keySet()).isEqualTo(PlaceQuery.DIETS);
        assertThat(GooglePlaceMapper.PRICE_LEVELS.keySet()).containsExactlyInAnyOrderElementsOf(PlaceQuery.PRICE_LEVELS
                .stream().map(level -> "PRICE_LEVEL_" + level.toUpperCase(Locale.ROOT)).toList());
    }

    @Test
    void dropsPlacesWithoutIdOrNameAndKeepsTheFirstOfADuplicate() {
        List<Place> places = search("""
                {"id":"p1","displayName":{"text":"A"}}""", """
                {"displayName":{"text":"No id"}}""", """
                {"id":"p2"}""", """
                {"id":"p1","displayName":{"text":"B"}}""");

        assertThat(places).extracting(p -> p.restaurant().name()).containsExactly("A");
    }
}
