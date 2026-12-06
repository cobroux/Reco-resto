package hr.emocio.recoresto.search.config;

import java.util.List;
import java.util.Map;
import org.springframework.boot.context.properties.ConfigurationProperties;

/**
 * Limits of the tool-calling search; the values live in {@code application.yml} only.
 *
 * @param minRadiusMeters smallest search radius the model may ask for
 * @param maxRadiusMeters largest search radius the model may ask for
 * @param maxQueryLength longest text sent to Google Text Search, in characters
 * @param maxReasonLength longest reason or dish ("À goûter") of the model shown on a card, in characters
 * @param maxCandidates candidates shown to the model (at least the deck size is always kept)
 * @param maxRounds model requests of one search
 * @param maxToolCalls searches the model may run for one sentence
 * @param cuisines closed list of the OpenStreetMap {@code cuisine} values the model may ask for (spec 009 FR-012) * @param cuisineWords French words (more than one allowed) a name must start a word with to count as serving a cuisine,
 *        besides the cuisine value itself (developer, 2026-12-06)
 */
@ConfigurationProperties("search.tool")
public record ToolSearchProperties(int minRadiusMeters, int maxRadiusMeters, int maxQueryLength, int maxReasonLength,
        int maxCandidates, int maxRounds, int maxToolCalls, List<String> cuisines,
        Map<String, List<String>> cuisineWords) {
}
