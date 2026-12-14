package hr.emocio.recoresto.search.enrichment;

import java.util.regex.Matcher;
import java.util.regex.Pattern;
import org.jsoup.nodes.Document;

/** The part of a page text that may hold the opening hours: about 200 tokens, instead of the whole page. */
final class WebsiteHoursText {

    private static final Pattern MENTION = Pattern.compile("horaires?|ouvert|opening hours", Pattern.CASE_INSENSITIVE);
    private static final Pattern TIME = Pattern.compile("\\d{1,2}\\s?[h:]\\s?\\d{0,2}", Pattern.CASE_INSENSITIVE);
    private static final int BEFORE = 50;
    private static final int LENGTH = 750;

    private WebsiteHoursText() {
    }

    /** The text around the first mention of the hours that is followed by a time; null when there is none. */
    static String read(Document document) {
        String text = document.body().text();
        Matcher mention = MENTION.matcher(text);
        while (mention.find()) {
            String window = text.substring(Math.max(0, mention.start() - BEFORE),
                    Math.min(text.length(), mention.start() + LENGTH - BEFORE));
            if (TIME.matcher(window).find()) {
                return window;
            }
        }
        return null;
    }
}
