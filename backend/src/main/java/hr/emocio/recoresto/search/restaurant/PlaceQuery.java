package hr.emocio.recoresto.search.restaurant;

import hr.emocio.recoresto.search.api.Position;
import java.util.List;
import java.util.Set;

/** What to ask a {@link PlaceSource}; {@code priceLevels} are among {@link #PRICE_LEVELS}, empty for any price. */
public record PlaceQuery(String text, Position center, double radiusMeters, List<String> priceLevels) {

    public static final Set<String> PRICE_LEVELS = Set.of("inexpensive", "moderate", "expensive", "very_expensive");

    /** The diets a search can require. */
    public static final Set<String> DIETS = Set.of("vegetarian", "vegan", "halal");
}
