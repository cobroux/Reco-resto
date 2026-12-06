package hr.emocio.recoresto.search.osm;

import hr.emocio.recoresto.search.api.Position;
import hr.emocio.recoresto.search.config.OsmProperties;
import hr.emocio.recoresto.search.config.ToolSearchProperties;
import hr.emocio.recoresto.search.restaurant.Place;
import hr.emocio.recoresto.search.restaurant.PlaceQuery;
import hr.emocio.recoresto.search.restaurant.PlaceSource;
import hr.emocio.recoresto.search.restaurant.Restaurant;
import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.text.Normalizer;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Comparator;
import java.util.IdentityHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Map;
import java.util.regex.Pattern;
import java.util.stream.Stream;
import java.util.zip.GZIPInputStream;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Component;
import tools.jackson.core.JacksonException;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

/**
 * The restaurants of the imported OpenStreetMap file (spec 009 contracts/fichier-osm.md), loaded once at startup and
 * scanned at each search.
 */
@Component
public class OsmPlaceSource implements PlaceSource {

    private static final Logger LOG = LoggerFactory.getLogger(OsmPlaceSource.class);

    private static final Pattern MARKS = Pattern.compile("\\p{M}+");
    private static final Pattern NOT_ALPHANUMERIC = Pattern.compile("[^\\p{L}\\p{N}]+");
    private static final int MIN_WORD_LENGTH = 4;

    private final List<Restaurant> restaurants;
    private final Map<String, List<String>> cuisineWords;

    OsmPlaceSource(OsmProperties properties, ToolSearchProperties tool, OsmRestaurantMapper mapper, JsonMapper json) {
        this.cuisineWords = tool.cuisineWords();
        this.restaurants = load(properties.dataFile(), mapper, json);
    }

    /**
     * The restaurants within the radius serving one of the cuisines (tag or name), those whose name holds a word of
     * the query first, then nearest first.
     */
    @Override
    public List<Place> search(PlaceQuery query) {
        Position center = query.center();
        Position.Box box = center.boundingBox(query.radiusMeters());
        List<String> words = Arrays.stream(words(query.text()).split(" "))
                .filter(word -> word.length() >= MIN_WORD_LENGTH && !word.equals("restaurant")).toList();
        List<Restaurant> found = new ArrayList<>();
        for (Restaurant restaurant : restaurants) {
            Position location = restaurant.location();
            if (location.latitude() < box.low().latitude() || location.latitude() > box.high().latitude()
                    || location.longitude() < box.low().longitude() || location.longitude() > box.high().longitude()) {
                continue;
            }
            double distance = center.distanceMetersTo(location);
            if (distance <= query.radiusMeters() && serves(restaurant, query.cuisines())) {
                found.add(restaurant.withLocation(location, (int) Math.round(distance)));
            }
        }
        // Normalizing a name is costly: matched once per restaurant, not at each comparison.
        Map<Restaurant, Boolean> named = new IdentityHashMap<>();
        found.forEach(restaurant -> named.put(restaurant, nameHolds(restaurant, words)));
        Comparator<Restaurant> namedFirst = Comparator.comparing(restaurant -> !named.get(restaurant));
        return found.stream().sorted(namedFirst.thenComparing(Restaurant::distanceMeters))
                .map(restaurant -> new Place(restaurant, true, false, null, 0, null)).toList();
    }

    /** Any cuisine when none is asked; else the tag lists one of them, or the name starts a word with one of its terms. */
    private boolean serves(Restaurant restaurant, List<String> cuisines) {
        if (cuisines.isEmpty()) {
            return true;
        }
        if (restaurant.cuisine() != null && Arrays.stream(restaurant.cuisine().split(";"))
                .anyMatch(value -> cuisines.contains(value.trim().toLowerCase(Locale.ROOT)))) {
            return true;
        }
        // "steak_house" is looked for as the whole expression "steak house"
        return nameHolds(restaurant, cuisines.stream()
                .flatMap(cuisine -> Stream.concat(Stream.of(cuisine), cuisineWords.getOrDefault(cuisine, List.of()).stream()))
                .map(OsmPlaceSource::words).toList());
    }

    /** Whether a word of the name starts with one of the terms (already in the form of {@link #words}). */
    private static boolean nameHolds(Restaurant restaurant, List<String> terms) {
        if (terms.isEmpty()) {
            return false;
        }
        String name = " " + words(restaurant.name()) + " ";
        return terms.stream().anyMatch(term -> name.contains(" " + term));
    }

    /** Lower case, accents removed, every other character than a letter or a digit read as a space. */
    private static String words(String text) {
        String plain = MARKS.matcher(Normalizer.normalize(text, Normalizer.Form.NFD)).replaceAll("")
                .toLowerCase(Locale.ROOT);
        return NOT_ALPHANUMERIC.matcher(plain).replaceAll(" ").trim();
    }

    private static List<Restaurant> load(String file, OsmRestaurantMapper mapper, JsonMapper json) {
        if (file == null || file.isBlank()) {
            throw new IllegalStateException("OSM_DATA_FILE is not set: give the restaurant file of infra/osm/import.sh");
        }
        String unusable = "OSM_DATA_FILE is not a usable restaurant file: " + file;
        try (BufferedReader lines = new BufferedReader(new InputStreamReader(
                new GZIPInputStream(Files.newInputStream(Path.of(file))), StandardCharsets.UTF_8))) {
            String header = lines.readLine();
            String timestamp = header == null ? "" : json.readTree(header).path("osm_timestamp").asString("");
            if (timestamp.isBlank()) {
                throw new IllegalStateException(unusable + " (no osm_timestamp header)");
            }
            List<Restaurant> loaded = new ArrayList<>();
            int ignored = 0;
            for (String line = lines.readLine(); line != null; line = lines.readLine()) {
                try {
                    // osmium may start a line with the RS separator of RFC 8142
                    JsonNode feature = json.readTree(line.startsWith("\u001e") ? line.substring(1) : line);
                    var restaurant = mapper.map(feature);
                    if (restaurant.isPresent()) {
                        loaded.add(restaurant.get());
                    } else {
                        ignored++;
                    }
                } catch (JacksonException e) {
                    ignored++;
                }
            }
            LOG.info("OpenStreetMap data of {}: {} restaurants loaded, {} lines ignored", timestamp, loaded.size(),
                    ignored);
            if (loaded.isEmpty()) {
                throw new IllegalStateException(unusable + " (no restaurant loaded)");
            }
            return List.copyOf(loaded);
        } catch (IOException | JacksonException e) {
            throw new IllegalStateException(unusable, e);
        }
    }
}
