package hr.emocio.recoresto.search;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.argThat;
import static org.mockito.ArgumentMatchers.anyList;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import hr.emocio.recoresto.search.api.Position;
import hr.emocio.recoresto.search.api.SearchErrorCode;
import hr.emocio.recoresto.search.api.SearchException;
import hr.emocio.recoresto.search.api.SearchRequest;
import hr.emocio.recoresto.search.config.ChainProperties;
import hr.emocio.recoresto.search.config.SearchProperties;
import hr.emocio.recoresto.search.config.ToolSearchProperties;
import hr.emocio.recoresto.search.criteria.CriteriaMatcher;
import hr.emocio.recoresto.search.criteria.MomentResolver;
import hr.emocio.recoresto.search.llm.LlmChatClient;
import hr.emocio.recoresto.search.restaurant.DeckSelector;
import hr.emocio.recoresto.search.restaurant.PlaceQuery;
import hr.emocio.recoresto.search.restaurant.PlaceSource;
import hr.emocio.recoresto.search.restaurant.Restaurant;
import hr.emocio.recoresto.search.restaurant.RestaurantFilters;
import hr.emocio.recoresto.search.restaurant.SearchResult;
import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.stream.IntStream;
import ch.qos.logback.classic.Level;
import ch.qos.logback.classic.Logger;
import ch.qos.logback.classic.spi.ILoggingEvent;
import ch.qos.logback.core.read.ListAppender;
import org.junit.jupiter.api.BeforeEach;
import org.slf4j.LoggerFactory;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

/** The tool-calling search, with the model and the source replaced by mocks; filters and deck are the real ones. */
class SearchServiceTest {

    private static final Position HERE = new Position(48.8700, 2.3300);
    /** Thursday 2026-11-26, 12:00 in Paris. */
    private static final Clock CLOCK = Clock.fixed(Instant.parse("2026-11-26T11:00:00Z"), ZoneOffset.UTC);
    private static final int DECK_SIZE = 4;
    private static final ToolSearchProperties LIMITS = new ToolSearchProperties(300, 2500, 100, 120, 20, 3, 2,
            List.of("pizza", "italian", "steak_house"), Map.of());

    private final JsonMapper mapper = JsonMapper.builder().build();
    private final LlmChatClient llm = mock(LlmChatClient.class);
    private final PlaceSource source = mock(PlaceSource.class);
    private SearchService service;

    @BeforeEach
    void setUp() {
        service = new SearchService(llm, source,
                new RestaurantFilters(new CriteriaMatcher()), new DeckSelector(new ChainProperties(null, null)),
                new MomentResolver(CLOCK), new SearchProperties(2.5, DECK_SIZE, 5), LIMITS, mapper, CLOCK);
    }

    private SearchResult search(String sentence) {
        return service.search(new SearchRequest(sentence, HERE), false);
    }

    /** The source finds "Resto 1".."Resto n", all with an address, 100 m apart from the position. */
    private void sourceFinds(int count) {
        when(source.search(any())).thenReturn(places(count));
    }

    private List<Restaurant> places(int count) {
        return IntStream.rangeClosed(1, count).mapToObj(i -> {
            Position location = new Position(48.8700 + i * 0.0009, 2.33);
            return place("p" + i, "Resto " + i, location, (int) Math.round(HERE.distanceMetersTo(location)),
                    i + " rue X");
        }).toList();
    }

    private JsonNode toolCall(String arguments) {
        return json("{\"role\":\"assistant\",\"tool_calls\":[{\"id\":\"c1\",\"type\":\"function\",\"function\":"
                + "{\"name\":\"search_restaurants\",\"arguments\":" + mapper.writeValueAsString(arguments) + "}}]}");
    }

    private JsonNode answer(String content) {
        return json("{\"role\":\"assistant\",\"content\":" + mapper.writeValueAsString(content) + "}");
    }

    private JsonNode json(String text) {
        return mapper.readTree(text);
    }

    private static List<String> names(SearchResult result) {
        return result.deck().stream().map(Restaurant::name).toList();
    }

    @Test
    void theModelSearchesThenItsPicksComeFirstWithTheirReasonAndDishAndTheDeckIsCompleted() {
        sourceFinds(3);
        when(llm.chat(anyList(), anyList())).thenReturn(
                toolCall("{\"query\":\"burger\",\"radius_m\":800}"),
                answer("{\"picks\":[{\"id\":\"r2\",\"reason\":\"Burger maison\",\"dish\":\"Cheeseburger\"}]}"));

        SearchResult result = search("un burger à moins de 800 m");

        verify(source).search(new PlaceQuery("burger", HERE, 800.0, List.of()));
        assertThat(names(result)).containsExactly("Resto 2", "Resto 1", "Resto 3");
        assertThat(result.deck()).extracting(Restaurant::reason).containsExactly("Burger maison", null, null);
        assertThat(result.deck()).extracting(Restaurant::signatureDish).containsExactly("Cheeseburger", null, null);
        assertThat(result.criteria().query()).isEqualTo("burger");
        assertThat(result.criteria().distanceLimitMeters()).isEqualTo(800);
        assertThat(result.criteria().moment()).isEqualTo("now");
        assertThat(result.zone()).isNull();
    }

    @Test
    void theDeckStopsAtTheDeckSizeAndTheZoneHoldsEveryCandidateWhenAsked() {
        sourceFinds(6);
        when(llm.chat(anyList(), anyList())).thenReturn(toolCall("{\"query\":\"pizza\"}"),
                answer("{\"picks\":[{\"id\":\"r6\",\"reason\":\"a\"},{\"id\":\"r5\",\"reason\":\"b\"}]}"));

        SearchResult result = service.search(new SearchRequest("pizza", HERE), true);

        assertThat(names(result)).containsExactly("Resto 6", "Resto 5", "Resto 1", "Resto 2");
        assertThat(result.zone()).hasSize(6);
    }

    @Test
    void unknownRepeatedOrMalformedIdsAreIgnoredAndALongReasonOrDishIsCut() {
        sourceFinds(2);
        String longReason = "x".repeat(200);
        when(llm.chat(anyList(), anyList())).thenReturn(toolCall("{\"query\":\"pizza\"}"),
                answer("Voici : {\"picks\":[{\"id\":\"r9\"},{\"id\":\"p1\"},{\"id\":\"r2\",\"reason\":\"" + longReason
                        + "\",\"dish\":\"" + longReason + "\"},{\"id\":\"r2\",\"reason\":\"again\"}]}"));

        SearchResult result = search("pizza");

        assertThat(names(result)).containsExactly("Resto 2", "Resto 1");
        assertThat(result.deck().getFirst().reason()).hasSize(120);
        assertThat(result.deck().getFirst().signatureDish()).hasSize(120);
    }

    @Test
    void theToolArgumentsAreCheckedBeforeTheSourceIsCalled() {
        sourceFinds(1);
        when(llm.chat(anyList(), anyList())).thenReturn(
                toolCall("{\"radius_m\":50,\"diets\":[\"kosher\"],\"open_at\":\"2020-01-01T12:00\"}"),
                answer("{\"picks\":[]}"));

        SearchResult result = search("n'importe quoi");

        // no query: any restaurant; radius below 300 m: 300 m; unknown diet dropped; past moment: now
        verify(source).search(new PlaceQuery("restaurant", HERE, 300.0, List.of()));
        assertThat(result.criteria().diets()).isEmpty();
        assertThat(result.criteria().moment()).isEqualTo("now");
    }

    @Test
    void aLargeRadiusIsCappedAndATravelTimeIsWalked() {
        sourceFinds(1);
        when(llm.chat(anyList(), anyList())).thenReturn(toolCall("{\"query\":\"a\",\"radius_m\":99999}"),
                answer("{\"picks\":[]}"), toolCall("{\"query\":\"b\",\"walking_minutes\":10}"),
                answer("{\"picks\":[]}"));

        search("a");
        search("b");

        verify(source).search(new PlaceQuery("a", HERE, 2500.0, List.of()));
        verify(source).search(new PlaceQuery("b", HERE, 833.0, List.of()));
    }

    @Test
    void theModelReadsCompactCandidatesWithShortIds() {
        sourceFinds(2);
        when(llm.chat(anyList(), anyList())).thenReturn(toolCall("{\"query\":\"pizza\"}"), answer("{\"picks\":[]}"));
        @SuppressWarnings("unchecked")
        ArgumentCaptor<List<Object>> messages = ArgumentCaptor.forClass(List.class);

        search("pizza");

        verify(llm, times(2)).chat(messages.capture(), anyList());
        Object toolResult = messages.getValue().stream().filter(m -> m instanceof Map<?, ?> map
                && "tool".equals(map.get("role"))).map(m -> ((Map<?, ?>) m).get("content")).findFirst().orElseThrow();
        JsonNode candidates = json((String) toolResult);
        assertThat(candidates.path("count").asInt()).isEqualTo(2);
        assertThat(candidates.path("candidates").path(0).path("id").asString()).isEqualTo("r1");
        assertThat(candidates.path("candidates").path(0).path("name").asString()).isEqualTo("Resto 1");
        assertThat(candidates.path("candidates").path(0).has("address")).isFalse();
    }

    @Test
    void withoutPositionTheSearchIsRefusedBeforeAnyRequest() {
        assertThatThrownBy(() -> service.search(new SearchRequest("pizza", null), false))
                .isInstanceOfSatisfying(SearchException.class,
                        e -> assertThat(e.code()).isEqualTo(SearchErrorCode.PLACE_REQUIRED));
        verify(llm, never()).chat(anyList(), anyList());
    }

    @Test
    void whenTheModelFailsTheRawSentenceIsSearchedInBackendOrder() {
        sourceFinds(2);
        when(llm.chat(anyList(), anyList()))
                .thenThrow(new SearchException(SearchErrorCode.SERVICE_UNAVAILABLE, "down"));

        SearchResult result = search("ramen");

        verify(source).search(new PlaceQuery("ramen", HERE, 2500.0, List.of()));
        assertThat(names(result)).containsExactly("Resto 1", "Resto 2");
    }

    /** A sentence the model does not search for is not a restaurant request ("blablabla"). */
    @Test
    void whenTheModelAnswersWithoutSearchingTheSentenceIsNotUnderstood() {
        when(llm.chat(anyList(), anyList())).thenReturn(answer("Je ne comprends pas."));

        assertThatThrownBy(() -> search("blablabla")).isInstanceOfSatisfying(SearchException.class,
                e -> assertThat(e.code()).isEqualTo(SearchErrorCode.NOT_UNDERSTOOD));
        verify(source, never()).search(any());
    }

    @Test
    void theOrderOfTheSourceIsKept() {
        when(source.search(any())).thenReturn(places(3).reversed());
        when(llm.chat(anyList(), anyList())).thenReturn(toolCall("{\"query\":\"pizza\"}"), answer("pas du JSON"));

        assertThat(names(search("pizza"))).containsExactly("Resto 3", "Resto 2", "Resto 1");
    }

    @Test
    void thePromptAndTheToolSchemaTellTheModelToFillCuisinesAndToQuoteOnlyCandidateFacts() {
        sourceFinds(2);
        when(llm.chat(anyList(), anyList())).thenReturn(toolCall("{\"query\":\"pizza\"}"), answer("{\"picks\":[]}"));
        @SuppressWarnings("unchecked")
        ArgumentCaptor<List<Object>> messages = ArgumentCaptor.forClass(List.class);
        @SuppressWarnings("unchecked")
        ArgumentCaptor<List<Object>> tools = ArgumentCaptor.forClass(List.class);

        search("une pizza");

        verify(llm, times(2)).chat(messages.capture(), tools.capture());
        assertThat(((Map<?, ?>) messages.getValue().getFirst()).get("content").toString())
                .contains("MUST contain it", "never leave cuisines empty", "facts present in the candidate data");
        assertThat(tools.getValue().toString()).contains("MUST contain it");
    }

    @Test
    void theModelIsAskedToRankAtLeastTheWholeDeck() {
        sourceFinds(2);
        when(llm.chat(anyList(), anyList())).thenReturn(toolCall("{\"query\":\"pizza\"}"), answer("{\"picks\":[]}"));
        @SuppressWarnings("unchecked")
        ArgumentCaptor<List<Object>> messages = ArgumentCaptor.forClass(List.class);

        search("pizza");

        verify(llm, times(2)).chat(messages.capture(), anyList());
        assertThat(((Map<?, ?>) messages.getValue().getFirst()).get("content").toString())
                .contains("Rank at least " + DECK_SIZE + " candidates");
    }

    @Test
    void anUnreadableFinalAnswerKeepsTheBackendOrder() {
        sourceFinds(2);
        when(llm.chat(anyList(), anyList())).thenReturn(toolCall("{\"query\":\"pizza\"}"), answer("pas du JSON"));

        assertThat(names(search("pizza"))).containsExactly("Resto 1", "Resto 2");
    }

    @Test
    void aThirdSearchIsRefusedAndTheLastCandidatesAreUsed() {
        sourceFinds(1);
        when(llm.chat(anyList(), anyList())).thenReturn(toolCall("{\"query\":\"a\"}"), toolCall("{\"query\":\"b\"}"),
                toolCall("{\"query\":\"c\"}"));

        assertThat(names(search("a"))).containsExactly("Resto 1");
        verify(llm, times(3)).chat(anyList(), anyList());
        verify(source, times(2)).search(any());
        verify(source, never()).search(argThat(query -> query.text().equals("c")));
    }

    /** PR #18 review: an empty second search must not discard the candidates of the first one. */
    @Test
    void anEmptySecondSearchKeepsTheCandidatesOfTheFirst() {
        sourceFinds(2);
        when(source.search(argThat(query -> query != null && query.text().equals("b")))).thenReturn(new ArrayList<>());
        when(llm.chat(anyList(), anyList())).thenReturn(toolCall("{\"query\":\"a\"}"), toolCall("{\"query\":\"b\"}"),
                answer("{\"picks\":[{\"id\":\"r2\",\"reason\":\"ok\"}]}"));

        assertThat(names(search("a"))).containsExactly("Resto 2", "Resto 1");
    }

    @Test
    void theCuisinesOfTheClosedListAreSentToTheSourceAndTheOthersIgnored() {
        sourceFinds(1);
        when(llm.chat(anyList(), anyList())).thenReturn(
                toolCall("{\"query\":\"a\",\"cuisines\":[\"PIZZA\",\"inventee\",\"pizza\",\"italian\"]}"),
                answer("{\"picks\":[]}"), toolCall("{\"query\":\"b\",\"cuisines\":[\"inventee\"]}"),
                answer("{\"picks\":[]}"));

        search("a");
        search("b");

        verify(source).search(new PlaceQuery("a", HERE, 2500.0, List.of("pizza", "italian")));
        verify(source).search(new PlaceQuery("b", HERE, 2500.0, List.of()));
    }

    /** Spec 009 FR-010: no price filter, "pas cher" excludes nothing. */
    @Test
    void theToolOffersTheCuisinesAndNoPrice() {
        sourceFinds(2);
        when(llm.chat(anyList(), anyList())).thenReturn(
                toolCall("{\"query\":\"a\",\"price_levels\":[\"inexpensive\"]}"), answer("{\"picks\":[]}"));
        @SuppressWarnings("unchecked")
        ArgumentCaptor<List<Object>> tools = ArgumentCaptor.forClass(List.class);
        @SuppressWarnings("unchecked")
        ArgumentCaptor<List<Object>> messages = ArgumentCaptor.forClass(List.class);

        assertThat(names(search("pas cher"))).containsExactly("Resto 1", "Resto 2");

        verify(llm, times(2)).chat(messages.capture(), tools.capture());
        JsonNode parameters = json(mapper.writeValueAsString(tools.getValue())).path(0).path("function")
                .path("parameters").path("properties");
        assertThat(parameters.propertyNames()).contains("cuisines").doesNotContain("price_levels");
        assertThat(parameters.path("cuisines").path("items").path("enum").valueStream().map(JsonNode::asString))
                .containsExactly("pizza", "italian", "steak_house");
        assertThat(((Map<?, ?>) messages.getValue().getFirst()).get("content").toString())
                .contains("cuisines").doesNotContain("price_levels", "budget");
    }

    /** Spec 009 story 3.5: no rating, review, summary nor price, even when the source has them. */
    @Test
    void theCandidatesHoldNoRatingReviewSummaryNorPrice() {
        Restaurant restaurant = new Restaurant("A", HERE, 100, "pizza", List.of("vegan"), null, "moderate", null,
                null, null, "1 rue X", null, null, null, "p1", null);
        when(source.search(any())).thenReturn(List.of(restaurant));
        when(llm.chat(anyList(), anyList())).thenReturn(toolCall("{\"query\":\"a\"}"), answer("{\"picks\":[]}"));
        @SuppressWarnings("unchecked")
        ArgumentCaptor<List<Object>> messages = ArgumentCaptor.forClass(List.class);

        search("a");

        verify(llm, times(2)).chat(messages.capture(), anyList());
        Object content = ((Map<?, ?>) messages.getValue().getLast()).get("content");
        assertThat(json((String) content).path("candidates").path(0).propertyNames())
                .containsExactly("id", "name", "cuisine", "distance_m", "diets");
    }

    /** PR #18 review: the number of candidates never caps a deck size above 20. */
    @Test
    void aDeckSizeAboveTwentyIsHonoured() {
        service = new SearchService(llm, source,
                new RestaurantFilters(new CriteriaMatcher()), new DeckSelector(new ChainProperties(null, null)),
                new MomentResolver(CLOCK), new SearchProperties(2.5, 22, 5), LIMITS, mapper, CLOCK);
        sourceFinds(22); // all within 2.5 km
        when(llm.chat(anyList(), anyList())).thenReturn(toolCall("{\"query\":\"a\",\"radius_m\":2500}"),
                answer("{\"picks\":[]}"));

        assertThat(search("a").deck()).hasSize(22);
    }

    /** FR-016: the INFO logs hold counts and durations, never the sentence, the criteria or the restaurants. */
    @Test
    void theInfoLogsHoldNoUserTextNorRestaurant() {
        sourceFinds(2);
        when(llm.chat(anyList(), anyList())).thenReturn(
                toolCall("{\"query\":\"ramen secret\",\"diets\":[\"halal\"]}"), answer("{\"picks\":[]}"),
                toolCall("{\"query\":\"ramen secret\"}"),
                answer("{\"picks\":[{\"id\":\"r1\",\"reason\":\"raison secrete\"}]}"));
        Logger logger = (Logger) LoggerFactory.getLogger(SearchService.class);
        Level before = logger.getLevel();
        ListAppender<ILoggingEvent> appender = new ListAppender<>();
        appender.start();
        logger.addAppender(appender);
        logger.setLevel(Level.INFO);
        try {
            // halal: no candidate left, the search ends in NO_RESULT; then a search that finds restaurants
            assertThatThrownBy(() -> search("ramen secret halal")).isInstanceOf(SearchException.class);
            assertThat(names(search("ramen secret"))).contains("Resto 1");
        } finally {
            logger.detachAppender(appender);
            logger.setLevel(before);
        }

        assertThat(appender.list).isNotEmpty().allSatisfy(event -> assertThat(event.getFormattedMessage())
                .doesNotContain("secret", "halal", "Resto", "rue X", "secrete"));
    }

    /** A source breaking the distinct non-null id contract must not fail the search. */
    @Test
    void duplicateOrMissingPlaceIdsAreDropped() {
        PlaceSource duplicates = query -> List.of(place("p1", "A"), place("p1", "B"), place(null, "C"));
        service = new SearchService(llm, duplicates, new RestaurantFilters(new CriteriaMatcher()),
                new DeckSelector(new ChainProperties(null, null)), new MomentResolver(CLOCK),
                new SearchProperties(2.5, DECK_SIZE, 5), LIMITS, mapper, CLOCK);
        when(llm.chat(anyList(), anyList())).thenReturn(toolCall("{\"query\":\"a\"}"), answer("{\"picks\":[]}"));

        assertThat(names(search("a"))).containsExactly("A");
    }

    private static Restaurant place(String id, String name) {
        return place(id, name, HERE, 100, "1 rue X");
    }

    private static Restaurant place(String id, String name, Position location, int distance, String address) {
        Restaurant restaurant = new Restaurant(name, location, distance, null, null, null, null, null, null, null,
                address, null, null, null, id, null);
        return restaurant;
    }

    @Test
    void noCandidateIsNoResult() {
        when(source.search(any())).thenReturn(new ArrayList<>());
        when(llm.chat(anyList(), anyList())).thenReturn(toolCall("{\"query\":\"pizza\"}"), answer("{\"picks\":[]}"));

        assertThatThrownBy(() -> search("pizza")).isInstanceOfSatisfying(SearchException.class,
                e -> assertThat(e.code()).isEqualTo(SearchErrorCode.NO_RESULT));
    }
}
