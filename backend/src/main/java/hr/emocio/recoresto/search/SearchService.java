package hr.emocio.recoresto.search;

import hr.emocio.recoresto.search.api.Position;
import hr.emocio.recoresto.search.api.SearchErrorCode;
import hr.emocio.recoresto.search.api.SearchException;
import hr.emocio.recoresto.search.api.SearchRequest;
import hr.emocio.recoresto.search.config.SearchProperties;
import hr.emocio.recoresto.search.config.ToolSearchProperties;
import hr.emocio.recoresto.search.criteria.MomentResolver;
import hr.emocio.recoresto.search.criteria.SearchCriteria;
import hr.emocio.recoresto.search.google.GooglePlace;
import hr.emocio.recoresto.search.google.GooglePlaceMapper;
import hr.emocio.recoresto.search.google.GooglePlaceTypes;
import hr.emocio.recoresto.search.google.GooglePlacesClient;
import hr.emocio.recoresto.search.llm.JsonAnswers;
import hr.emocio.recoresto.search.llm.LlmChatClient;
import hr.emocio.recoresto.search.restaurant.DeckSelector;
import hr.emocio.recoresto.search.restaurant.Restaurant;
import hr.emocio.recoresto.search.restaurant.RestaurantFilters;
import hr.emocio.recoresto.search.restaurant.SearchResult;
import java.time.Clock;
import java.time.ZonedDateTime;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.stream.Collectors;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

/**
 * The language model drives the search by tool calling (prototype, no spec).
 * <ol>
 * <li>The model calls {@code search_restaurants} with the criteria it reads in the sentence.</li>
 * <li>The backend runs the tool: Google Text Search around the browser position (the model never gives a place),
 * then the strict filters (open, radius, diets, status, one per chain), and gives back compact candidates with short
 * ids ({@code r1}, {@code r2}...).</li>
 * <li>The model picks and ranks candidates by id, with a short reason and a dish to try; the backend builds the
 * cards from the Google data, so no restaurant can be invented.</li>
 * </ol>
 * At most {@code search.tool.max-rounds} model requests and {@code search.tool.max-tool-calls} searches. A model
 * that answers without searching did not take the sentence for a restaurant request: {@code NOT_UNDERSTOOD}. Any
 * failure of the model falls back to the backend: search with the raw sentence if the model never searched, backend
 * order if it never picked.
 */
@Service
public class SearchService {

    private static final Logger log = LoggerFactory.getLogger(SearchService.class);

    private static final String TOOL_NAME = "search_restaurants";

    private static final String GOOGLE_PRICE_PREFIX = "PRICE_LEVEL_";
    /** Tool price names ("inexpensive"...) to Google levels, from the single table of {@link GooglePlaceMapper}. */
    private static final Map<String, String> PRICE_LEVELS = GooglePlaceMapper.PRICE_LEVELS.keySet().stream()
            .collect(Collectors.toMap(level -> level.substring(GOOGLE_PRICE_PREFIX.length()).toLowerCase(Locale.ROOT),
                    level -> level));
    /** The diets Google can state, from the single table of {@link GooglePlaceTypes}. */
    private static final Set<String> DIETS = GooglePlaceTypes.DIET_TYPES.keySet();

    private static final DateTimeFormatter NOW_FORMAT = DateTimeFormatter.ofPattern("yyyy-MM-dd'T'HH:mm (EEEE)",
            Locale.ENGLISH);

    private static final String SYSTEM_PROMPT = """
            You help a user in France find a restaurant from a sentence written in French.
            Current local date and time: %s, time zone Europe/Paris.
            The system already knows the user's position: never ask for a place and never search for one.

            Step 1. Call the tool search_restaurants once with what the sentence asks for:
            - query: a short French text of what to eat, with the user's words (dish, cuisine, style), for example
              "pizza napolitaine", "ramen", "restaurant gastronomique"; "restaurant" when the sentence says nothing
              about food. Never put a place, a price, a moment or a distance in the query.
            - price_levels: only when the sentence talks about budget ("pas cher", "petit budget" = inexpensive;
              "moyen" = inexpensive and moderate; "chic", "gastronomique" = expensive and very_expensive).
            - open_at: "now", or the local date-time of the moment named (ce midi = 12:30, ce soir = 20:00, demain
              midi = tomorrow 12:30), never in the past.
            - radius_m only when a distance is given; walking_minutes only when a travel time is given.
            - diets: only the diets the user requires.
            Step 2. If the tool finds no candidate, you may call it ONE more time with a broader search (simpler query,
            no price, larger radius).
            Step 3. Answer with one JSON object only, no other text:
            {"picks":[{"id":"r3","reason":"...","dish":"..."}]}
            - Rank at least %d candidates (all of them when there are fewer), the best match for the sentence first.
              Only ids given by the tool. Leave out only a candidate that clearly does not match the sentence.
            - reason: one catchy French hook (at most 12 words) that makes the user want to go, for every pick, even
              when the sentence says nothing about food. Base it only on the data given by the tool: invent nothing.
            - dish: the name of one dish to try at this place (at most 5 words, in French), typical of its cuisine
              and matching the request when it names a dish or a food.
            - reason and dish are shown to the user: always write them in French, never in English, even when the
              sentence says nothing about food.""";

    private static final List<Object> TOOLS = List.of(Map.of("type", "function", "function", Map.of(
            "name", TOOL_NAME,
            "description", "Searches restaurants around the user's position that are open at the given moment. "
                    + "Returns candidates with an id, name, cuisine, price, rating, distance and summary.",
            "parameters", Map.of(
                    "type", "object",
                    "properties", Map.of(
                            "query", Map.of("type", "string",
                                    "description", "Short French text of what to eat, or \"restaurant\""),
                            "price_levels", Map.of("type", "array", "items", Map.of("type", "string", "enum",
                                    sorted(PRICE_LEVELS.keySet()))),
                            "open_at", Map.of("type", "string",
                                    "description", "\"now\" or a local date-time such as 2026-11-28T12:30"),
                            "radius_m", Map.of("type", "integer", "description", "Search radius in meters"),
                            "walking_minutes", Map.of("type", "integer", "description", "Travel time on foot"),
                            "diets", Map.of("type", "array", "items", Map.of("type", "string", "enum",
                                    sorted(DIETS)))),
                    "required", List.of("query")))));

    /** One pick of the model: the candidate index, then its reason and dish, {@code null} when not given. */
    private record Pick(int index, String reason, String dish) {
    }

    /** One run of the tool: what was searched, and the candidates in backend order. */
    private record ToolRun(SearchCriteria criteria, List<Restaurant> candidates, List<Restaurant> zone,
            Map<String, JsonNode> rawById) {
    }

    private final LlmChatClient llm;
    private final GooglePlacesClient google;
    private final GooglePlaceMapper placeMapper;
    private final RestaurantFilters filters;
    private final DeckSelector deckSelector;
    private final MomentResolver momentResolver;
    private final SearchProperties properties;
    private final ToolSearchProperties limits;
    private final JsonMapper mapper;
    private final Clock clock;

    public SearchService(LlmChatClient llm, GooglePlacesClient google, GooglePlaceMapper placeMapper,
            RestaurantFilters filters, DeckSelector deckSelector, MomentResolver momentResolver,
            SearchProperties properties, ToolSearchProperties limits, JsonMapper mapper, Clock clock) {
        this.llm = llm;
        this.google = google;
        this.placeMapper = placeMapper;
        this.filters = filters;
        this.deckSelector = deckSelector;
        this.momentResolver = momentResolver;
        this.properties = properties;
        this.limits = limits;
        this.mapper = mapper;
        this.clock = clock;
    }

    public SearchResult search(SearchRequest request, boolean includeZone) {
        Position position = request.position();
        if (position == null) {
            throw new SearchException(SearchErrorCode.PLACE_REQUIRED, "The browser position is required");
        }
        long start = System.nanoTime();
        log.info("Agent search received ({} characters)", request.sentence().length());
        List<Object> messages = new ArrayList<>();
        messages.add(Map.of("role", "system", "content", systemPrompt()));
        messages.add(Map.of("role", "user", "content", request.sentence()));

        ToolRun last = null;
        int toolCalls = 0;
        for (int round = 1; round <= limits.maxRounds(); round++) {
            long roundStart = System.nanoTime();
            JsonNode message;
            try {
                message = llm.chat(messages, TOOLS);
            } catch (SearchException e) {
                log.warn("Agent round {} failed, falling back to the backend", round);
                break;
            }
            log.info("Agent round {}: model answered in {} ms", round, millis(roundStart));
            JsonNode calls = message.path("tool_calls");
            if (calls.isArray() && !calls.isEmpty()) {
                messages.add(message);
                for (JsonNode call : calls) {
                    String arguments = call.path("function").path("arguments").asString();
                    String result;
                    if (toolCalls < limits.maxToolCalls()
                            && TOOL_NAME.equals(call.path("function").path("name").asString())) {
                        toolCalls++;
                        log.debug("Agent tool call {}: {}", toolCalls, arguments);
                        ToolRun run = runTool(arguments, position);
                        // A new search replaces the previous one only when it found something (never lose results).
                        if (last == null || !run.candidates().isEmpty()) {
                            last = run;
                        }
                        result = forModel(run);
                    } else {
                        result = "{\"error\":\"No more searches: give your final JSON answer now.\"}";
                    }
                    messages.add(Map.of("role", "tool", "tool_call_id", call.path("id").asString(), "content",
                            result));
                }
                continue;
            }
            if (last == null) {
                log.info("Agent round {}: the model answered without searching: not understood", round);
                throw new SearchException(SearchErrorCode.NOT_UNDERSTOOD, "The sentence is not a restaurant request");
            }
            SearchResult result = result(last, picks(message.path("content").asString(), last), includeZone);
            log.info("Agent search done in {} ms ({} model rounds, {} searches)", millis(start), round, toolCalls);
            return result;
        }
        if (last == null) {
            log.info("Agent fallback: search with the raw sentence");
            last = runTool(mapper.writeValueAsString(Map.of("query", request.sentence())), position);
        }
        log.info("Agent fallback: backend order");
        SearchResult result = result(last, List.of(), includeZone);
        log.info("Agent search done in {} ms (fallback)", millis(start));
        return result;
    }

    private String systemPrompt() {
        return SYSTEM_PROMPT.formatted(ZonedDateTime.now(clock.withZone(MomentResolver.ZONE)).format(NOW_FORMAT),
                properties.deckSize());
    }

    /** Runs the tool with checked arguments: anything invalid is dropped or clamped, never sent as is. */
    private ToolRun runTool(String argumentsJson, Position position) {
        long start = System.nanoTime();
        JsonNode args = JsonAnswers.firstObject(mapper, argumentsJson).orElse(mapper.createObjectNode());

        String query = text(args.path("query"));
        query = query == null ? "restaurant" : query.substring(0, Math.min(query.length(), limits.maxQueryLength()));

        List<String> googlePrices = new ArrayList<>();
        args.path("price_levels").forEach(level -> {
            String googleLevel = PRICE_LEVELS.get(level.asString().toLowerCase(Locale.ROOT));
            if (googleLevel != null && !googlePrices.contains(googleLevel)) {
                googlePrices.add(googleLevel);
            }
        });

        List<String> diets = new ArrayList<>();
        args.path("diets").forEach(diet -> {
            String value = diet.asString().toLowerCase(Locale.ROOT);
            if (DIETS.contains(value) && !diets.contains(value)) {
                diets.add(value);
            }
        });

        double radius = properties.defaultRadiusKm() * 1000;
        if (args.path("radius_m").isNumber()) {
            radius = args.path("radius_m").asDouble();
        } else if (args.path("walking_minutes").isNumber()) {
            radius = properties.walkingMeters(args.path("walking_minutes").asDouble());
        }
        radius = Math.clamp(radius, limits.minRadiusMeters(), limits.maxRadiusMeters());

        String openAt = text(args.path("open_at"));
        ZonedDateTime moment;
        try {
            moment = momentResolver.resolve(openAt);
        } catch (SearchException unreadableOrPast) {
            log.info("Agent tool: moment {} ignored, now used", openAt);
            openAt = "now";
            moment = momentResolver.resolve(null);
        }

        SearchCriteria criteria = new SearchCriteria(query, diets, openAt == null ? "now" : openAt,
                (int) Math.round(radius));

        List<JsonNode> raw = google.searchText(query, position, radius, googlePrices);
        Map<String, JsonNode> rawById = new LinkedHashMap<>();
        Map<String, GooglePlace> places = new LinkedHashMap<>();
        for (JsonNode node : raw) {
            placeMapper.map(node, List.of(position)).ifPresent(place -> {
                if (place.id() != null && places.putIfAbsent(place.id(), place) == null) {
                    rawById.put(place.id(), node);
                }
            });
        }
        // Nearest first: Google orders by relevance, and the deck and the model see only the first candidates.
        List<Restaurant> kept = filters.apply(List.copyOf(places.values()), criteria, radius, moment).stream()
                .sorted(Comparator.comparing(Restaurant::distanceMeters)).toList();
        DeckSelector.Selection selection = deckSelector.select(List.of(kept),
                Math.max(limits.maxCandidates(), properties.deckSize()));
        log.info("Agent tool: query of {} chars, prices {}, {} diets, radius {} m, moment {} -> Google {}, kept {}, "
                + "candidates {} in {} ms", query.length(), googlePrices, diets.size(), Math.round(radius), moment,
                raw.size(), kept.size(), selection.deck().size(), millis(start));
        return new ToolRun(criteria, selection.deck(), selection.zone(), rawById);
    }

    /** The compact candidates the model reads: short ids, no address, no photo, no hours. */
    private String forModel(ToolRun run) {
        List<Map<String, Object>> candidates = new ArrayList<>();
        for (int i = 0; i < run.candidates().size(); i++) {
            Restaurant restaurant = run.candidates().get(i);
            JsonNode raw = run.rawById().getOrDefault(restaurant.placeId(), mapper.createObjectNode());
            Map<String, Object> candidate = new LinkedHashMap<>();
            candidate.put("id", "r" + (i + 1));
            candidate.put("name", restaurant.name());
            putIfPresent(candidate, "cuisine", restaurant.cuisine());
            putIfPresent(candidate, "price", restaurant.priceLevel());
            if (raw.path("rating").isNumber()) {
                candidate.put("rating", raw.path("rating").asDouble());
                candidate.put("reviews", raw.path("userRatingCount").asInt(0));
            }
            putIfPresent(candidate, "distance_m", restaurant.distanceMeters());
            putIfPresent(candidate, "diets", restaurant.diets());
            putIfPresent(candidate, "summary", text(raw.path("editorialSummary").path("text")));
            candidates.add(candidate);
        }
        return mapper.writeValueAsString(Map.of("count", candidates.size(), "candidates", candidates));
    }

    /** The model's picks, in the model's order; unknown ids are ignored. */
    private List<Pick> picks(String content, ToolRun run) {
        log.debug("Agent final answer: {}", content);
        JsonNode answer = JsonAnswers.firstObject(mapper, content).orElse(null);
        if (answer == null || !answer.path("picks").isArray()) {
            log.warn("Agent final answer unreadable ({} characters): backend order used", content.length());
            return List.of();
        }
        Set<Integer> seen = new LinkedHashSet<>();
        List<Pick> picks = new ArrayList<>();
        for (JsonNode pick : answer.path("picks")) {
            String id = text(pick.path("id"));
            if (id == null || !id.matches("r\\d{1,3}")) {
                continue;
            }
            int index = Integer.parseInt(id.substring(1)) - 1;
            if (index < 0 || index >= run.candidates().size() || !seen.add(index)) {
                continue;
            }
            picks.add(new Pick(index, shortText(pick.path("reason")), shortText(pick.path("dish"))));
        }
        log.info("Agent picks: {} of {} candidates", picks.size(), run.candidates().size());
        return picks;
    }

    /** A text of the model cut to the longest card text, {@code null} when absent or blank. */
    private String shortText(JsonNode node) {
        String value = text(node);
        if (value == null || value.isBlank()) {
            return null;
        }
        return value.length() > limits.maxReasonLength() ? value.substring(0, limits.maxReasonLength()) : value;
    }

    private SearchResult result(ToolRun run, List<Pick> picks, boolean includeZone) {
        // The model's picks first, with their reason and dish; then the other valid candidates in backend order, so
        // that the deck is full whatever the number of picks.
        List<Restaurant> deck = new ArrayList<>();
        Set<Integer> used = new LinkedHashSet<>();
        for (Pick pick : picks) {
            if (deck.size() >= properties.deckSize()) {
                break;
            }
            Restaurant restaurant = run.candidates().get(pick.index());
            deck.add(restaurant.withSuggestion(pick.reason(),
                    pick.dish() == null ? restaurant.signatureDish() : pick.dish()));
            used.add(pick.index());
        }
        for (int i = 0; i < run.candidates().size() && deck.size() < properties.deckSize(); i++) {
            if (!used.contains(i)) {
                deck.add(run.candidates().get(i));
            }
        }
        if (deck.isEmpty()) {
            throw new SearchException(SearchErrorCode.NO_RESULT, "No restaurant matches the search");
        }
        return new SearchResult(run.criteria(), deck, includeZone ? run.zone() : null);
    }

    private static List<String> sorted(Set<String> values) {
        return values.stream().sorted().toList();
    }

    private static void putIfPresent(Map<String, Object> map, String key, Object value) {
        if (value != null && !(value instanceof List<?> list && list.isEmpty())) {
            map.put(key, value);
        }
    }

    private static String text(JsonNode node) {
        return node.isString() && !node.asString().isBlank() ? node.asString().trim() : null;
    }

    private static long millis(long startNanos) {
        return (System.nanoTime() - startNanos) / 1_000_000;
    }
}
