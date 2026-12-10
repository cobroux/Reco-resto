package hr.emocio.recoresto.search.enrichment;

import static org.assertj.core.api.Assertions.assertThat;

import hr.emocio.recoresto.search.restaurant.OpeningPeriod;
import java.util.List;
import java.util.Map;
import org.jsoup.Jsoup;
import org.junit.jupiter.api.Test;

/** Opening hours read from the schema.org JSON-LD of a restaurant website; anything doubtful gives no hours. */
class WebsiteOpeningHoursTest {

    private static Map<String, List<OpeningPeriod>> read(String jsonLd) {
        return WebsiteOpeningHours.read(Jsoup.parse(
                "<html><head><script type=\"application/ld+json\">" + jsonLd + "</script></head></html>"));
    }

    @Test
    void readsOpeningHoursStringsWithDayRangesAndSeveralPeriods() {
        var hours = read("""
                {"@type":"Restaurant","openingHours":["Mo-Fr 12:00-14:00","Mo-Fr 19:00-22:30","Sa 19:00-23:00"]}""");

        assertThat(hours.get("MONDAY")).containsExactly(new OpeningPeriod("12:00", "14:00"),
                new OpeningPeriod("19:00", "22:30"));
        assertThat(hours.get("FRIDAY")).hasSize(2);
        assertThat(hours.get("SATURDAY")).containsExactly(new OpeningPeriod("19:00", "23:00"));
        assertThat(hours).doesNotContainKey("SUNDAY");
    }

    @Test
    void readsOpeningHoursSpecificationWithSchemaOrgDayUrls() {
        var hours = read("""
                {"@type":"Restaurant","openingHoursSpecification":[
                  {"@type":"OpeningHoursSpecification","dayOfWeek":["https://schema.org/Tuesday","Wednesday"],
                   "opens":"11:30:00","closes":"15:00"}]}""");

        assertThat(hours.get("TUESDAY")).containsExactly(new OpeningPeriod("11:30", "15:00"));
        assertThat(hours.get("WEDNESDAY")).containsExactly(new OpeningPeriod("11:30", "15:00"));
        assertThat(hours).hasSize(2);
    }

    @Test
    void findsTheRestaurantInAGraphOrAnArray() {
        assertThat(read("""
                {"@graph":[{"@type":"WebSite"},{"@type":"Restaurant","openingHours":"Su 10:00-16:00"}]}"""))
                .containsKey("SUNDAY");
        assertThat(read("""
                [{"@type":"Organization"},{"@type":"Restaurant","openingHours":"Su 10:00-16:00"}]"""))
                .containsKey("SUNDAY");
    }

    @Test
    void ignoresWhatItDoesNotUnderstand() {
        assertThat(read("{\"openingHours\":\"open every day when we feel like it\"}")).isEmpty();
        assertThat(read("{\"openingHours\":\"Mo 25:00-26:00\"}")).isEmpty();
        assertThat(read("{ not json")).isEmpty();
        assertThat(WebsiteOpeningHours.read(Jsoup.parse("<html><body>no data</body></html>"))).isEmpty();
    }
}
