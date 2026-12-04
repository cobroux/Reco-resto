package hr.emocio.recoresto.search.restaurant;

import java.util.List;

/** Where the restaurants come from. */
public interface PlaceSource {

    /** The places found, each with a distinct non-null {@code restaurant().placeId()}, in the source's order. */
    List<Place> search(PlaceQuery query);
}
