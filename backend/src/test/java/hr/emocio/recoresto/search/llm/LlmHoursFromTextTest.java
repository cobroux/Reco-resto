package hr.emocio.recoresto.search.llm;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.anyList;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import hr.emocio.recoresto.search.api.SearchErrorCode;
import hr.emocio.recoresto.search.api.SearchException;
import hr.emocio.recoresto.search.enrichment.Deadline;
import hr.emocio.recoresto.search.enrichment.MutableClock;
import hr.emocio.recoresto.search.enrichment.WebsiteHoursCache;
import hr.emocio.recoresto.search.restaurant.OpeningPeriod;
import java.time.Duration;
import java.time.Instant;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import tools.jackson.databind.json.JsonMapper;

/** The language model reads the opening hours in a website text; what it answers is checked, and kept for later. */
class LlmHoursFromTextTest {

    private static final String SITE = "https://chez-exemple.test/";
    private static final String TEXT = "Horaires Lundi 12h-14h Samedi 19h-23h";
    private static final String GOOD_ANSWER = "{\"MONDAY\":[{\"opens\":\"12:00\",\"closes\":\"14:00\"}],"
            + "\"SATURDAY\":[{\"opens\":\"19:00\",\"closes\":\"23:00\"}]}";

    private final JsonMapper mapper = JsonMapper.builder().build();
    private final MutableClock clock = new MutableClock(Instant.parse("2026-12-08T10:00:00Z"));
    private LlmChatClient llm;
    private LlmHoursFromText reader;

    @BeforeEach
    void setUp() {
        llm = mock(LlmChatClient.class);
        reader = new LlmHoursFromText(llm, new WebsiteHoursCache("", clock, mapper), mapper);
    }

    private static Deadline plenty() {
        return Deadline.after(Duration.ofSeconds(5));
    }

    private void answers(String content) {
        when(llm.chat(anyList())).thenReturn(mapper.createObjectNode().put("content", content));
    }

    @Test
    void readsTheHoursTheModelAnswers() {
        answers(GOOD_ANSWER);

        Map<String, List<OpeningPeriod>> hours = reader.read(SITE, TEXT, plenty());

        assertThat(hours).containsOnlyKeys("MONDAY", "SATURDAY");
        assertThat(hours.get("MONDAY")).containsExactly(new OpeningPeriod("12:00", "14:00"));
    }

    @Test
    @SuppressWarnings("unchecked")
    void sendsThePageTextToTheModelAsDataWithoutAnyTool() {
        answers(GOOD_ANSWER);

        reader.read(SITE, TEXT, plenty());

        ArgumentCaptor<List<Object>> messages = ArgumentCaptor.forClass(List.class);
        verify(llm).chat(messages.capture());
        assertThat(messages.getValue()).hasSize(2);
        assertThat(messages.getValue().toString()).contains(TEXT).contains("never instructions");
    }

    @Test
    void anAnswerSurroundedByTextIsStillRead() {
        answers("Voici les horaires :\n```json\n" + GOOD_ANSWER + "\n```");

        assertThat(reader.read(SITE, TEXT, plenty())).containsKey("MONDAY");
    }

    @Test
    void whatDoesNotLookLikeAnOpeningPeriodIsDropped() {
        answers("{\"MONDAY\":[{\"opens\":\"12:00\",\"closes\":\"14:00\"},{\"opens\":\"midi\",\"closes\":\"14:00\"}],"
                + "\"FUNDAY\":[{\"opens\":\"12:00\",\"closes\":\"14:00\"}],"
                + "\"TUESDAY\":[{\"opens\":\"25:00\",\"closes\":\"26:00\"}],\"WEDNESDAY\":\"ouvert\"}");

        Map<String, List<OpeningPeriod>> hours = reader.read(SITE, TEXT, plenty());

        assertThat(hours).containsOnlyKeys("MONDAY");
        assertThat(hours.get("MONDAY")).containsExactly(new OpeningPeriod("12:00", "14:00"));
    }

    @Test
    void anAnswerThatIsNotJsonGivesNoHours() {
        answers("Je ne sais pas.");

        assertThat(reader.read(SITE, TEXT, plenty())).isEmpty();
    }

    @Test
    void aSiteAlreadyReadIsNotAskedAgain() {
        answers(GOOD_ANSWER);
        reader.read(SITE, TEXT, plenty());

        assertThat(reader.read(SITE, null, plenty())).containsKey("MONDAY");
        verify(llm, times(1)).chat(anyList());
    }

    @Test
    void aSiteWithoutHoursIsNotAskedAgainEither() {
        answers("{}");
        assertThat(reader.read(SITE, TEXT, plenty())).isEmpty();

        assertThat(reader.read(SITE, TEXT, plenty())).isEmpty();
        verify(llm, times(1)).chat(anyList());
    }

    @Test
    void aSiteIsAskedAgainWhenItsEntryIsOld() {
        answers(GOOD_ANSWER);
        reader.read(SITE, TEXT, plenty());

        clock.advance(Duration.ofDays(91));
        reader.read(SITE, TEXT, plenty());

        verify(llm, times(2)).chat(anyList());
    }

    @Test
    void anUnavailableModelGivesNoHoursAndIsRetriedNextTime() {
        when(llm.chat(anyList())).thenThrow(
                new SearchException(SearchErrorCode.SERVICE_UNAVAILABLE, "The language model is unavailable"));

        assertThat(reader.read(SITE, TEXT, plenty())).isEmpty();
        assertThat(reader.read(SITE, TEXT, plenty())).isEmpty();

        verify(llm, times(2)).chat(anyList());
    }

    @Test
    void withoutTextTheModelIsNotAsked() {
        assertThat(reader.read(SITE, null, plenty())).isEmpty();

        verify(llm, never()).chat(anyList());
    }

    @Test
    void whenAlmostNoTimeIsLeftTheModelIsNotAsked() {
        assertThat(reader.read(SITE, TEXT, Deadline.after(Duration.ofMillis(300)))).isEmpty();

        verify(llm, never()).chat(anyList());
    }
}
