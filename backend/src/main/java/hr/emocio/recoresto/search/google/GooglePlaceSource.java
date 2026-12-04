package hr.emocio.recoresto.search.google;

import hr.emocio.recoresto.search.restaurant.Place;
import hr.emocio.recoresto.search.restaurant.PlaceQuery;
import hr.emocio.recoresto.search.restaurant.PlaceSource;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import org.springframework.stereotype.Component;
import tools.jackson.databind.JsonNode;

/** The Google Places {@link PlaceSource}: Text Search, then mapping to {@link Place}. */
@Component
public class GooglePlaceSource implements PlaceSource {

    /** D9 (3): Google business statuses excluded; any other status, or none, is kept. */
    private static final Set<String> CLOSED_STATUSES = Set.of("CLOSED_TEMPORARILY", "CLOSED_PERMANENTLY",
            "FUTURE_OPENING");

    private final GooglePlacesClient client;
    private final GooglePlaceMapper mapper;

    public GooglePlaceSource(GooglePlacesClient client, GooglePlaceMapper mapper) {
        this.client = client;
        this.mapper = mapper;
    }

    @Override
    public List<Place> search(PlaceQuery query) {
        List<String> priceLevels = query.priceLevels().stream()
                .map(level -> "PRICE_LEVEL_" + level.toUpperCase(Locale.ROOT)).toList();
        Map<String, Place> places = new LinkedHashMap<>();
        for (JsonNode node : client.searchText(query.text(), query.center(), query.radiusMeters(), priceLevels)) {
            mapper.map(node, List.of(query.center())).ifPresent(place -> {
                if (place.id() != null) {
                    places.putIfAbsent(place.id(), toPlace(place, node));
                }
            });
        }
        return List.copyOf(places.values());
    }

    /** {@code node} is the raw Google place, for the fields only the model reads. */
    private static Place toPlace(GooglePlace place, JsonNode node) {
        JsonNode rating = node.path("rating");
        JsonNode summary = node.path("editorialSummary").path("text");
        return new Place(place.restaurant(), GooglePlaceTypes.isRestaurant(place.primaryType()),
                place.businessStatus() != null && CLOSED_STATUSES.contains(place.businessStatus()),
                rating.isNumber() ? rating.asDouble() : null, node.path("userRatingCount").asInt(0),
                summary.isString() && !summary.asString().isBlank() ? summary.asString().trim() : null);
    }
}
