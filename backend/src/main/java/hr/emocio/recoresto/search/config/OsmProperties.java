package hr.emocio.recoresto.search.config;

import org.springframework.boot.context.properties.ConfigurationProperties;

/**
 * OpenStreetMap source (spec 009); the values live in {@code application.yml} only.
 *
 * @param dataFile restaurant file produced by {@code infra/osm/import.sh}; the application does not start without it
 */
@ConfigurationProperties("osm")
public record OsmProperties(String dataFile) {
}
