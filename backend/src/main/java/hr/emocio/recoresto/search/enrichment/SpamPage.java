package hr.emocio.recoresto.search.enrichment;

import java.util.HashSet;
import java.util.Locale;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import org.jsoup.nodes.Document;
import org.jsoup.nodes.Element;

/**
 * Recognises a hacked restaurant website that now sells online gambling (a casino banner was shown on a card,
 * 2026-12-08): at least two different gambling words in the title, the descriptions or the start of the page text.
 * Nothing of such a page is used. One word alone is not enough ("Restaurant du Casino").
 * <p>
 * shortcut: a word list, so other kinds of hacked pages (pharmacy, adult) pass unless their words are added here.
 */
final class SpamPage {

    private static final Pattern WORDS = Pattern.compile(
            "\\b(slots?|gacor|jackpot|togel|judi|casino|maxwin|scatter|sbobet|pragmatic|poker|bandar|situs|porn|xxx|viagra)\\b",
            Pattern.CASE_INSENSITIVE);
    private static final int BODY_CHARACTERS = 3000;

    private SpamPage() {
    }

    static boolean test(Document document) {
        StringBuilder text = new StringBuilder(document.title());
        for (Element meta : document.select("meta[name=description], meta[property=og:title], "
                + "meta[property=og:description], meta[name=twitter:description]")) {
            text.append(' ').append(meta.attr("content"));
        }
        String body = document.body().text();
        text.append(' ').append(body, 0, Math.min(body.length(), BODY_CHARACTERS));
        Set<String> found = new HashSet<>();
        Matcher matcher = WORDS.matcher(text);
        while (matcher.find()) {
            found.add(matcher.group(1).toLowerCase(Locale.ROOT).replaceAll("s$", ""));
        }
        return found.size() >= 2;
    }
}
