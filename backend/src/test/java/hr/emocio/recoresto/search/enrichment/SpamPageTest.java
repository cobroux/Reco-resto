package hr.emocio.recoresto.search.enrichment;

import static org.assertj.core.api.Assertions.assertThat;

import org.jsoup.Jsoup;
import org.junit.jupiter.api.Test;

/** A hacked restaurant website sells online gambling: nothing of such a page is used (photo, hours). */
class SpamPageTest {

    private static boolean spam(String head, String body) {
        return SpamPage.test(Jsoup.parse("<html><head>" + head + "</head><body>" + body + "</body></html>"));
    }

    @Test
    void aPageSellingOnlineGamblingIsSpam() {
        assertThat(spam("<title>Slot88 > Situs Slot Gacor Hari Ini Link Resmi Slot777 Gampang Jackpot</title>"
                + "<meta property=\"og:image\" content=\"https://cdn.example/banner.png\">", "<p>slot gacor</p>")).isTrue();
    }

    @Test
    void thePageDescriptionAloneCanGiveItAway() {
        assertThat(spam("<title>Accueil</title><meta name=\"description\" "
                + "content=\"Le meilleur casino en ligne : bonus, jackpot et slots\">", "")).isTrue();
    }

    @Test
    void gamblingWordsAtTheStartOfThePageTextGiveItAway() {
        assertThat(spam("<title>Accueil</title>", "<p>Togel online, judi slot terpercaya</p>")).isTrue();
    }

    @Test
    void anOrdinaryRestaurantPageIsNotSpam() {
        assertThat(spam("<title>Chez Exemple - Pizzeria à Lyon</title>",
                "<h1>Bienvenue</h1><p>Pizzas au feu de bois, desserts maison. Horaires : lundi 12h-14h.</p>")).isFalse();
    }

    @Test
    void oneGamblingWordIsNotEnough() {
        assertThat(spam("<title>Restaurant du Casino de Vichy</title>", "<p>Cuisine de brasserie</p>")).isFalse();
    }

    @Test
    void aWordInsideAnotherWordDoesNotCount() {
        assertThat(spam("<title>Pizza Slotte</title>", "<p>Pokerface et Casinotte</p>")).isFalse();
    }
}
