package hr.emocio.recoresto.search.restaurant;

import static hr.emocio.recoresto.search.restaurant.TestRestaurants.CENTER;
import static hr.emocio.recoresto.search.restaurant.TestRestaurants.everyDay;
import static hr.emocio.recoresto.search.restaurant.TestRestaurants.of;
import static org.assertj.core.api.Assertions.assertThat;

import hr.emocio.recoresto.search.criteria.CriteriaMatcher;
import hr.emocio.recoresto.search.criteria.SearchCriteria;
import java.time.ZoneId;
import java.time.ZonedDateTime;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.Test;

class RestaurantFiltersTest {

    private static final ZoneId PARIS = ZoneId.of("Europe/Paris");
    /** A Saturday. */
    private static final ZonedDateTime SATURDAY_NOON = ZonedDateTime.of(2026, 11, 28, 12, 0, 0, 0, PARIS);

    private static final SearchCriteria NO_CRITERIA = new SearchCriteria(null, null, null, null);

    private final RestaurantFilters filters = new RestaurantFilters(new CriteriaMatcher());

    /** The existing rules on the restaurant: no criteria. */
    private List<Restaurant> applyToRestaurants(List<Restaurant> restaurants, double radiusMeters,
            ZonedDateTime moment) {
        return filters.apply(restaurants,
                NO_CRITERIA, radiusMeters, moment);
    }

    private static Restaurant at(String name, int distanceMeters) {
        return of(name, "1 rue " + name, CENTER, distanceMeters, everyDay("00:00", "23:59"));
    }

    private List<String> names(List<Restaurant> restaurants) {
        return restaurants.stream().map(Restaurant::name).toList();
    }

    @Test
    void keepsOnlyRestaurantsWithinTheRadius() {
        List<Restaurant> all = List.of(at("near", 1000), at("edge", 2500), at("far", 3000));

        assertThat(names(applyToRestaurants(all, 2500, SATURDAY_NOON))).containsExactly("near", "edge");
        assertThat(names(applyToRestaurants(all, 5000, SATURDAY_NOON))).containsExactly("near", "edge", "far");
        assertThat(names(applyToRestaurants(all, 800, SATURDAY_NOON))).isEmpty();
    }

    @Test
    void restaurantWithoutKnownDistanceOrLocationIsExcluded() {
        Restaurant noDistance = of("a", "1 rue a", CENTER, null, everyDay("00:00", "23:59"));
        Restaurant noLocation = of("b", "1 rue b", null, 100, everyDay("00:00", "23:59"));

        assertThat(applyToRestaurants(List.of(noDistance, noLocation), 2500, SATURDAY_NOON)).isEmpty();
    }

    @Test
    void restaurantWithoutAddressIsExcluded() {
        Restaurant none = of("a", null, CENTER, 100, everyDay("00:00", "23:59"));
        Restaurant blank = of("b", "  ", CENTER, 100, everyDay("00:00", "23:59"));

        assertThat(applyToRestaurants(List.of(none, blank), 2500, SATURDAY_NOON)).isEmpty();
    }

    @Test
    void opensAtTheOpeningTimeAndClosesAtTheClosingTime() {
        Restaurant lunch = of("lunch", "1 rue l", CENTER, 100, Map.of("SATURDAY", List.of(
                new OpeningPeriod("12:00", "14:00"))));

        assertThat(applyToRestaurants(List.of(lunch), 2500, SATURDAY_NOON)).hasSize(1);
        assertThat(applyToRestaurants(List.of(lunch), 2500, SATURDAY_NOON.withHour(14))).isEmpty();
        assertThat(applyToRestaurants(List.of(lunch), 2500, SATURDAY_NOON.withHour(10).withMinute(59))).isEmpty();
    }

    @Test
    void usesTheDayOfTheTargetedMoment() {
        Restaurant mondayOnly = of("m", "1 rue m", CENTER, 100, Map.of("MONDAY", List.of(
                new OpeningPeriod("09:00", "23:00"))));

        assertThat(applyToRestaurants(List.of(mondayOnly), 2500, SATURDAY_NOON)).isEmpty();
        assertThat(applyToRestaurants(List.of(mondayOnly), 2500, SATURDAY_NOON.plusDays(2))).hasSize(1);
    }

    /** Changed 2026-11-25 at the request of the team (spec 002 FR-007 deviation, to report in the PR). */
    @Test
    void restaurantWithoutAnyKnownOpeningHoursIsKeptBecauseItIsNotKnownToBeClosed() {
        Map<String, List<OpeningPeriod>> noPeriod = new HashMap<>();
        noPeriod.put("MONDAY", null);
        noPeriod.put("TUESDAY", List.of());

        assertThat(applyToRestaurants(List.of(of("x", "1 rue x", CENTER, 100, null)), 2500, SATURDAY_NOON)).hasSize(1);
        assertThat(applyToRestaurants(List.of(of("y", "1 rue y", CENTER, 100, Map.of())), 2500, SATURDAY_NOON))
                .hasSize(1);
        assertThat(applyToRestaurants(List.of(of("z", "1 rue z", CENTER, 100, noPeriod)), 2500, SATURDAY_NOON))
                .hasSize(1);
    }

    @Test
    void restaurantWithKnownOpeningHoursThatDoNotCoverTheMomentIsStillExcluded() {
        Map<String, List<OpeningPeriod>> mondayOnly = Map.of("MONDAY", List.of(new OpeningPeriod("12:00", "14:00")));

        assertThat(applyToRestaurants(List.of(of("x", "1 rue x", CENTER, 100, mondayOnly)), 2500, SATURDAY_NOON))
                .isEmpty();
    }

    @Test
    void aClosingTimeNotAfterTheOpeningTimeMeansUntilTheEndOfTheDay() {
        Restaurant lateNight = of("night", "1 rue n", CENTER, 100, Map.of("SATURDAY", List.of(
                new OpeningPeriod("18:00", "00:00"))));

        assertThat(applyToRestaurants(List.of(lateNight), 2500, SATURDAY_NOON.withHour(23))).hasSize(1);
        assertThat(applyToRestaurants(List.of(lateNight), 2500, SATURDAY_NOON)).isEmpty();
    }

    @Test
    void forNowARestaurantOpeningWithinOneHourIsKept() {
        Restaurant soon = of("soon", "1 rue s", CENTER, 100,
                Map.of("SATURDAY", List.of(new OpeningPeriod("12:00", "14:00"))));
        Restaurant afterMidnight = of("late", "1 rue l", CENTER, 100,
                Map.of("SUNDAY", List.of(new OpeningPeriod("00:00", "02:00"))));

        assertThat(applyToRestaurants(List.of(soon), 2500, SATURDAY_NOON.withHour(11))).hasSize(1);
        assertThat(applyToRestaurants(List.of(soon), 2500, SATURDAY_NOON.withHour(10).withMinute(59))).isEmpty();
        assertThat(applyToRestaurants(List.of(afterMidnight), 2500, SATURDAY_NOON.withHour(23).withMinute(30)))
                .hasSize(1);
    }

    @Test
    void forANamedMomentARestaurantMustBeOpenAtThatMoment() {
        Restaurant soon = of("soon", "1 rue s", CENTER, 100,
                Map.of("SATURDAY", List.of(new OpeningPeriod("12:00", "14:00"))));
        SearchCriteria named = new SearchCriteria(null, null, "2026-11-28T11:30", null);

        assertThat(filters.apply(List.of(soon), named, 2500,
                SATURDAY_NOON.withHour(11).withMinute(30))).isEmpty();
    }

    /** A diet the user requires is filtered on what the restaurant states. */
    @Test
    void restaurantsNotStatingARequiredDietAreExcluded() {
        SearchCriteria vegetarian = new SearchCriteria("pizza", List.of("vegetarian"), null, null);
        Restaurant silent = new Restaurant("silent", CENTER, 100, null, null, null, null, null, null, null, "1 rue s",
                null, null, null, "id", null);

        assertThat(names(filters.apply(List.of(at("stating", 100), silent), vegetarian, 2500, SATURDAY_NOON)))
                .containsExactly("stating");
    }

    /** Address, radius and unknown hours rules. */
    @Test
    void theAddressRadiusAndHoursRulesApply() {
        List<Restaurant> restaurants = List.of(
                of("noAddress", null, CENTER, 100, null),
                of("far", "1 rue far", CENTER, 3000, null),
                of("unknownHours", "1 rue u", CENTER, 100, null),
                of("closedNow", "1 rue c", CENTER, 100, Map.of("MONDAY", List.of(new OpeningPeriod("12:00",
                        "14:00")))));

        assertThat(names(filters.apply(restaurants, NO_CRITERIA, 2500, SATURDAY_NOON)))
                .containsExactly("unknownHours");
    }
}
