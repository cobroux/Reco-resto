package hr.emocio.recoresto.search.enrichment;

import static org.assertj.core.api.Assertions.assertThat;

import org.jsoup.Jsoup;
import org.junit.jupiter.api.Test;

/** The part of a page text that may hold the opening hours: what the language model reads, nothing else. */
class WebsiteHoursTextTest {

    private static String read(String body) {
        return WebsiteHoursText.read(Jsoup.parse("<html><body>" + body + "</body></html>"));
    }

    @Test
    void takesTheTextAroundTheMentionThatHasTimes() {
        String text = read("<nav><a>Horaires</a><a>Contact</a></nav><p>" + "lorem ipsum ".repeat(120) + "</p>"
                + "<section><h2>Nos horaires</h2><p>Lundi 12h-14h</p><p>Samedi 19h-23h</p></section>");

        assertThat(text).contains("Lundi 12h-14h").contains("Samedi 19h-23h").doesNotContain("Contact");
    }

    @Test
    void aMentionWithoutTimesGivesNothing() {
        assertThat(read("<a>Horaires</a><p>Bienvenue chez nous</p>")).isNull();
    }

    @Test
    void aPageWithoutMentionGivesNothing() {
        assertThat(read("<p>Menu du jour 14 euros</p>")).isNull();
    }

    @Test
    void theTextIsShort() {
        String text = read("<p>Horaires lundi 12h-14h " + "mot ".repeat(2000) + "</p>");

        assertThat(text).isNotNull();
        assertThat(text.length()).isLessThanOrEqualTo(800);
    }
}
