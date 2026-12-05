package hr.emocio.recoresto.search.osm;

import hr.emocio.recoresto.search.api.Position;
import hr.emocio.recoresto.search.config.OsmProperties;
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
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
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

    private final List<Restaurant> restaurants;

    OsmPlaceSource(OsmProperties properties, OsmRestaurantMapper mapper, JsonMapper json) {
        this.restaurants = load(properties.dataFile(), mapper, json);
    }

    /** The restaurants within the radius, nearest first. */
    @Override
    public List<Place> search(PlaceQuery query) {
        Position center = query.center();
        Position.Box box = center.boundingBox(query.radiusMeters());
        List<Restaurant> found = new ArrayList<>();
        for (Restaurant restaurant : restaurants) {
            Position location = restaurant.location();
            if (location.latitude() < box.low().latitude() || location.latitude() > box.high().latitude()
                    || location.longitude() < box.low().longitude() || location.longitude() > box.high().longitude()) {
                continue;
            }
            double distance = center.distanceMetersTo(location);
            if (distance <= query.radiusMeters()) {
                found.add(restaurant.withLocation(location, (int) Math.round(distance)));
            }
        }
        return found.stream().sorted(Comparator.comparing(Restaurant::distanceMeters))
                .map(restaurant -> new Place(restaurant, true, false, null, 0, null)).toList();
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
