package hr.emocio.recoresto.search.enrichment;

import hr.emocio.recoresto.search.restaurant.OpeningPeriod;
import java.net.URI;
import java.util.List;
import java.util.Map;

/**
 * What the enrichment uses of a website page (data-model.md "Website page"); internal, never returned.
 *
 * @param finalUrl the address after redirects
 * @param sharingImage the declared sharing image, resolved (absolute http/https); null when none (PO-5)
 * @param candidates the page images, in page order (FR-004 step 1, PO-3)
 * @param openingHours the hours declared in the page JSON-LD; empty when none
 * @param hoursText the part of the page text that may hold the hours, for {@link HoursFromText}; null when none
 * @param hijacked the page is a hacked site selling online gambling ({@link SpamPage}): nothing of it is used
 */
public record WebsitePage(URI finalUrl, String sharingImage, List<ImageCandidate> candidates,
        Map<String, List<OpeningPeriod>> openingHours, String hoursText, boolean hijacked) {

    public WebsitePage {
        candidates = List.copyOf(candidates);
    }

    static WebsitePage hijacked(URI finalUrl) {
        return new WebsitePage(finalUrl, null, List.of(), Map.of(), null, true);
    }
}
