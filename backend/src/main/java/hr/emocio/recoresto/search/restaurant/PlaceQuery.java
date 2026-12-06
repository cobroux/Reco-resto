package hr.emocio.recoresto.search.restaurant;

import hr.emocio.recoresto.search.api.Position;
import java.util.List;
import java.util.Set;

/**
 * What to ask a {@link PlaceSource}; {@code cuisines} are values of {@code search.tool.cuisines}, empty for any
 * cuisine.
 */
public record PlaceQuery(String text, Position center, double radiusMeters, List<String> cuisines) {

    /** The diets a search can require. */
    public static final Set<String> DIETS = Set.of("vegetarian", "vegan", "halal");
}
