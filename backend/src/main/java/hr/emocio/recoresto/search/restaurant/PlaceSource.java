package hr.emocio.recoresto.search.restaurant;

import java.util.List;

/** Where the restaurants come from. */
public interface PlaceSource {

    /** The restaurants found, each with a distinct non-null {@code placeId()}, in the source's order. */
    List<Restaurant> search(PlaceQuery query);
}
