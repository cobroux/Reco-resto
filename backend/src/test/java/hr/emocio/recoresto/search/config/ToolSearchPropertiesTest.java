package hr.emocio.recoresto.search.config;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.Test;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.boot.test.context.ConfigDataApplicationContextInitializer;
import org.springframework.boot.test.context.runner.ApplicationContextRunner;

class ToolSearchPropertiesTest {

    /** Developer decision 2026-12-06: French words matched at the start of a word of a name. */
    private static final Map<String, List<String>> WORDS = Map.ofEntries(
            Map.entry("french", List.of("francais")), Map.entry("pizza", List.of("pizz")),
            Map.entry("italian", List.of("italien", "trattoria")), Map.entry("asian", List.of("asiatique")),
            Map.entry("japanese", List.of("japon")), Map.entry("chinese", List.of("chinois")),
            Map.entry("indian", List.of("indien")), Map.entry("seafood", List.of("fruits de mer")),
            Map.entry("steak_house", List.of("steakhouse")), Map.entry("vietnamese", List.of("vietnam")),
            Map.entry("lebanese", List.of("liban")), Map.entry("fish", List.of("poisson")),
            Map.entry("mediterranean", List.of("mediterran")), Map.entry("turkish", List.of("turc")),
            Map.entry("american", List.of("americain")), Map.entry("african", List.of("africain")),
            Map.entry("korean", List.of("coreen")), Map.entry("moroccan", List.of("maroc")),
            Map.entry("portuguese", List.of("portugais")), Map.entry("mexican", List.of("mexic")));

    @EnableConfigurationProperties(ToolSearchProperties.class)
    static class Config {
    }

    private final ApplicationContextRunner runner = new ApplicationContextRunner()
            .withInitializer(new ConfigDataApplicationContextInitializer())
            .withUserConfiguration(Config.class);

    @Test
    void theLimitsOfApplicationYmlAreRead() {
        runner.run(context -> assertThat(context.getBean(ToolSearchProperties.class))
                .isEqualTo(new ToolSearchProperties(300, 2500, 100, 120, 20, 3, 2, List.of(
                        "french", "pizza", "italian", "asian", "japanese", "crepe",
                        "burger", "chinese", "indian", "seafood", "sushi", "steak_house",
                        "vietnamese", "thai", "kebab", "lebanese", "sandwich", "fish",
                        "mediterranean", "turkish", "american", "salad", "african", "korean",
                        "tapas", "pasta", "moroccan", "portuguese", "brasserie", "mexican"), WORDS)));
    }

    @Test
    void aLimitCanBeOverriddenByConfiguration() {
        runner.withPropertyValues("search.tool.max-candidates=30")
                .run(context -> assertThat(context.getBean(ToolSearchProperties.class).maxCandidates()).isEqualTo(30));
    }
}
