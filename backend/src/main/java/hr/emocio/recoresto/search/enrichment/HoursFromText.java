package hr.emocio.recoresto.search.enrichment;

import hr.emocio.recoresto.search.restaurant.OpeningPeriod;
import java.util.List;
import java.util.Map;

/**
 * Opening hours read in the text of a restaurant website page. The implementation lives in {@code search.llm}: no class
 * of this package may depend on the language model (see {@code EnrichmentWithoutLanguageModelTest}).
 */
public interface HoursFromText {

    /**
     * The hours of the site, by day ({@code MONDAY}...), empty when unknown.
     *
     * @param site the website address, the key of what was already read
     * @param text the page text that may hold the hours; null when the page has none
     * @param deadline the end of the enrichment budget
     */
    Map<String, List<OpeningPeriod>> read(String site, String text, Deadline deadline);
}
