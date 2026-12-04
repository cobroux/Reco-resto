package hr.emocio.recoresto.search.restaurant;

/**
 * One result of a {@link PlaceSource} before filtering. Internal: the response only carries {@code restaurant}.
 *
 * @param restaurant the response record; its {@code diets} are those the source states
 * @param isRestaurant false for a place that is something else (spec 008 D6)
 * @param closed closed or not yet open for business (spec 008 D9 (3))
 * @param rating null when the source gives none
 * @param reviews number of ratings, 0 when unknown
 * @param summary short description, null when the source gives none
 */
public record Place(Restaurant restaurant, boolean isRestaurant, boolean closed, Double rating, int reviews,
        String summary) {
}
