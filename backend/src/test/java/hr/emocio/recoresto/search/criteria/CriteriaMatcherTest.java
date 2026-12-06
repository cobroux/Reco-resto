package hr.emocio.recoresto.search.criteria;

import static org.assertj.core.api.Assertions.assertThat;

import hr.emocio.recoresto.search.restaurant.Restaurant;
import java.util.List;
import org.junit.jupiter.api.Test;

/** Only the diets the user requires are checked on the restaurant. */
class CriteriaMatcherTest {

    private final CriteriaMatcher matcher = new CriteriaMatcher();

    private static SearchCriteria diets(String... diets) {
        return new SearchCriteria("restaurant", List.of(diets), null, null);
    }

    private static Restaurant stating(String... diets) {
        return new Restaurant("a", null, null, null, diets.length == 0 ? null : List.of(diets), null, null, null,
                null, null, null, null, null, null, "id", null);
    }

    @Test
    void noDietMatchesEveryRestaurant() {
        assertThat(matcher.matches(diets(), stating())).isTrue();
        assertThat(matcher.matches(new SearchCriteria(null, null, null, null), stating("vegan"))).isTrue();
    }

    /** The query is searched by the source, never compared with the restaurant. */
    @Test
    void theQueryIsNotMatched() {
        assertThat(matcher.matches(new SearchCriteria("pizza", null, null, null), stating())).isTrue();
    }

    @Test
    void aDietIsSatisfiedOnlyWhenTheDietIsStated() {
        assertThat(matcher.matches(diets("vegetarian"), stating("vegetarian"))).isTrue();
        assertThat(matcher.matches(diets("vegetarian"), stating())).isFalse();
        assertThat(matcher.matches(diets("vegan"), stating("vegetarian"))).isFalse();
        assertThat(matcher.matches(diets(" Vegetarian "), stating("vegetarian"))).isTrue();
    }

    @Test
    void everyRequiredDietMustBeStated() {
        assertThat(matcher.matches(diets("vegetarian", "halal"), stating("vegetarian", "halal"))).isTrue();
        assertThat(matcher.matches(diets("vegetarian", "halal"), stating("vegetarian"))).isFalse();
    }
}
