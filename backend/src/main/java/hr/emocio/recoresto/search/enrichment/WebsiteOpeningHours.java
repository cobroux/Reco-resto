package hr.emocio.recoresto.search.enrichment;

import hr.emocio.recoresto.search.osm.OsmOpeningHours;
import hr.emocio.recoresto.search.restaurant.OpeningPeriod;
import java.time.DayOfWeek;
import java.time.LocalTime;
import java.time.format.DateTimeFormatter;
import java.time.format.DateTimeParseException;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import org.jsoup.nodes.Document;
import org.jsoup.nodes.Element;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

/**
 * Opening hours declared in the schema.org JSON-LD of a website, keyed like {@code Restaurant.openingHours}
 * ({@code MONDAY}...). Two forms are understood: {@code openingHours} strings (read by {@link OsmOpeningHours}, same
 * syntax) and {@code openingHoursSpecification} objects. A doubtful entry is dropped, never guessed.
 */
final class WebsiteOpeningHours {

    private static final JsonMapper JSON = JsonMapper.builder().build();
    private static final DateTimeFormatter HH_MM = DateTimeFormatter.ofPattern("HH:mm");

    private WebsiteOpeningHours() {
    }

    /** The hours of the first JSON-LD block that gives some; empty when none does. */
    static Map<String, List<OpeningPeriod>> read(Document document) {
        for (Element script : document.select("script[type=application/ld+json]")) {
            try {
                Map<String, List<OpeningPeriod>> hours = find(JSON.readTree(script.data()));
                if (!hours.isEmpty()) {
                    return hours;
                }
            } catch (RuntimeException e) {
                // not valid JSON: next block
            }
        }
        return Map.of();
    }

    private static Map<String, List<OpeningPeriod>> find(JsonNode node) {
        if (node.isObject()) {
            Map<String, List<OpeningPeriod>> hours = new LinkedHashMap<>();
            for (JsonNode line : each(node.get("openingHours"))) {
                // One line at a time: in this syntax a later rule for the same days would replace the earlier one.
                Map<String, List<OpeningPeriod>> week = OsmOpeningHours.parse(line.asString(""));
                if (week != null) {
                    week.forEach((day, periods) -> periods.forEach(p -> add(hours, day, p)));
                }
            }
            for (JsonNode spec : each(node.get("openingHoursSpecification"))) {
                OpeningPeriod period = period(spec.path("opens").asString(""), spec.path("closes").asString(""));
                for (JsonNode day : each(spec.get("dayOfWeek"))) {
                    String name = day.asString("").replaceFirst("^.*/", "").toUpperCase(Locale.ROOT);
                    if (period != null && isDay(name)) {
                        add(hours, name, period);
                    }
                }
            }
            if (!hours.isEmpty()) {
                return hours;
            }
        }
        for (JsonNode child : node) {
            Map<String, List<OpeningPeriod>> hours = find(child);
            if (!hours.isEmpty()) {
                return hours;
            }
        }
        return Map.of();
    }

    /** The elements of an array, or the node itself when it is a single value; nothing when absent. */
    private static Iterable<JsonNode> each(JsonNode node) {
        if (node == null || node.isNull() || node.isMissingNode()) {
            return List.of();
        }
        return node.isArray() ? node : List.of(node);
    }

    private static boolean isDay(String name) {
        try {
            DayOfWeek.valueOf(name);
            return true;
        } catch (IllegalArgumentException e) {
            return false;
        }
    }

    private static OpeningPeriod period(String opens, String closes) {
        try {
            return new OpeningPeriod(LocalTime.parse(opens).format(HH_MM), LocalTime.parse(closes).format(HH_MM));
        } catch (DateTimeParseException e) {
            return null;
        }
    }

    private static void add(Map<String, List<OpeningPeriod>> hours, String day, OpeningPeriod period) {
        hours.computeIfAbsent(day, k -> new ArrayList<>()).add(period);
    }
}
