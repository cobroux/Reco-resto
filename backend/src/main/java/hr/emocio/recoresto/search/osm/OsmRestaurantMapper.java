package hr.emocio.recoresto.search.osm;

import hr.emocio.recoresto.search.api.Position;
import hr.emocio.recoresto.search.config.CardEnrichmentProperties;
import hr.emocio.recoresto.search.enrichment.WebsiteAddress;
import hr.emocio.recoresto.search.restaurant.DataProvider;
import hr.emocio.recoresto.search.restaurant.OpeningPeriod;
import hr.emocio.recoresto.search.restaurant.Restaurant;
import java.time.DayOfWeek;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Locale;
import java.util.Objects;
import java.util.Optional;
import java.util.TreeSet;
import java.util.stream.Collectors;
import java.util.stream.Stream;
import org.springframework.stereotype.Component;
import tools.jackson.databind.JsonNode;

/**
 * Makes a restaurant out of one GeoJSON feature of the imported OpenStreetMap file (spec 009 data-model.md
 * "Restaurant"), without distance. A field OpenStreetMap does not have stays absent.
 */
@Component
class OsmRestaurantMapper {

    private static final List<DataProvider> ATTRIBUTIONS = List.of(
            new DataProvider("© OpenStreetMap contributors", "https://www.openstreetmap.org/copyright"));

    /** Longest name or cuisine kept, in characters. */
    private static final int MAX_TEXT_LENGTH = 100;

    private final List<Integer> websitePorts;

    OsmRestaurantMapper(CardEnrichmentProperties enrichment) {
        this.websitePorts = enrichment.allowedPorts();
    }

    /** Empty when the feature is not a named restaurant with an identifier and valid coordinates. */
    Optional<Restaurant> map(JsonNode feature) {
        JsonNode tags = feature.path("properties");
        String name = cut(text(tags.path("name")));
        String type = text(tags.path("@type"));
        JsonNode id = tags.path("@id");
        Position location = location(feature.path("geometry"));
        if (name == null || type == null || !id.isIntegralNumber() || location == null
                || !"restaurant".equals(text(tags.path("amenity")))) {
            return Optional.empty();
        }
        String website = Stream.of("website", "contact:website").map(key -> text(tags.path(key)))
                .filter(value -> WebsiteAddress.parse(value, websitePorts).isPresent()).findFirst().orElse(null);
        List<String> diets = diets(tags);
        return Optional.of(new Restaurant(name, location, null, cut(text(tags.path("cuisine"))),
                diets.isEmpty() ? null : diets, null, null,
                openingHours(tags), photo(tags), null, address(tags, location),
                firstText(tags, "phone", "contact:phone"), null, website, type + "/" + id.asLong(),
                ATTRIBUTIONS));
    }

    /** The OSM hours, else the ones read once on the restaurant website ({@code reco:opening_hours}, see the data enrichment). */
    private static Map<String, List<OpeningPeriod>> openingHours(JsonNode tags) {
        Map<String, List<OpeningPeriod>> osm = OsmOpeningHours.parse(text(tags.path("opening_hours")));
        if (osm != null) {
            return osm;
        }
        Map<String, List<OpeningPeriod>> week = new LinkedHashMap<>();
        for (Map.Entry<String, JsonNode> day : tags.path("reco:opening_hours").properties()) {
            List<OpeningPeriod> periods = new ArrayList<>();
            for (JsonNode period : day.getValue()) {
                String opens = text(period.path("opens"));
                String closes = text(period.path("closes"));
                if (opens != null && closes != null) {
                    periods.add(new OpeningPeriod(opens, closes));
                }
            }
            if (isDay(day.getKey()) && !periods.isEmpty()) {
                week.put(day.getKey(), periods);
            }
        }
        return week.isEmpty() ? null : week;
    }

    private static boolean isDay(String name) {
        try {
            DayOfWeek.valueOf(name);
            return true;
        } catch (IllegalArgumentException e) {
            return false;
        }
    }

    /** The photo address read once on the restaurant website ({@code reco:photo}); http or https only. */
    private static String photo(JsonNode tags) {
        String photo = text(tags.path("reco:photo"));
        return photo != null && photo.matches("(?i)https?://\\S+") ? photo : null;
    }

    /** The point, or the center of the bounding box of a surface; null when missing or not a valid coordinate. */
    private static Position location(JsonNode geometry) {
        // {min longitude, min latitude, max longitude, max latitude}
        double[] box = {Double.MAX_VALUE, Double.MAX_VALUE, -Double.MAX_VALUE, -Double.MAX_VALUE};
        if (!extend(box, geometry.path("coordinates")) || box[0] > box[2]) {
            return null;
        }
        // 7 decimals, the precision of OpenStreetMap: hides the floating point noise of the middle.
        return new Position(Math.round((box[1] + box[3]) * 5e6) / 1e7, Math.round((box[0] + box[2]) * 5e6) / 1e7);
    }

    /** Walks the nested arrays of any geometry down to its [longitude, latitude] pairs. */
    private static boolean extend(double[] box, JsonNode coordinates) {
        if (coordinates.path(0).isNumber()) {
            double longitude = coordinates.path(0).asDouble();
            double latitude = coordinates.path(1).asDouble();
            if (!coordinates.path(1).isNumber() || !Position.isValid(latitude, longitude)) {
                return false;
            }
            box[0] = Math.min(box[0], longitude);
            box[1] = Math.min(box[1], latitude);
            box[2] = Math.max(box[2], longitude);
            box[3] = Math.max(box[3], latitude);
            return true;
        }
        for (JsonNode child : coordinates) {
            if (!extend(box, child)) {
                return false;
            }
        }
        return coordinates.isArray();
    }

    /**
     * "3 Rue X, 75002 Paris" with the parts present (FR-007), the number only with its street, else "latitude,
     * longitude" with 5 decimals.
     */
    private static String address(JsonNode tags, Position location) {
        String street = addressPart(tags, "street");
        String line = street == null ? null : join(addressPart(tags, "housenumber"), street);
        String address = Stream.of(line, join(addressPart(tags, "postcode"), addressPart(tags, "city")))
                .filter(part -> part != null && !part.isEmpty()).collect(Collectors.joining(", "));
        return address.isEmpty()
                ? String.format(Locale.ROOT, "%.5f, %.5f", location.latitude(), location.longitude())
                : address;
    }

    private static String addressPart(JsonNode tags, String part) {
        return firstText(tags, "addr:" + part, "contact:" + part);
    }

    private static String join(String... parts) {
        return Stream.of(parts).filter(Objects::nonNull).collect(Collectors.joining(" "));
    }

    private static String cut(String value) {
        return value == null || value.length() <= MAX_TEXT_LENGTH ? value : value.substring(0, MAX_TEXT_LENGTH);
    }

    private static String firstText(JsonNode tags, String key, String fallback) {
        String value = text(tags.path(key));
        return value != null ? value : text(tags.path(fallback));
    }

    /** The diets tagged {@code diet:<name>=yes} or {@code only}, in alphabetical order. */
    private static List<String> diets(JsonNode tags) {
        TreeSet<String> diets = new TreeSet<>();
        for (String key : tags.propertyNames()) {
            String value = text(tags.path(key));
            if (key.startsWith("diet:") && ("yes".equals(value) || "only".equals(value))) {
                diets.add(key.substring("diet:".length()));
            }
        }
        return new ArrayList<>(diets);
    }

    private static String text(JsonNode node) {
        return node.isString() && !node.asString().isBlank() ? node.asString().trim() : null;
    }
}
