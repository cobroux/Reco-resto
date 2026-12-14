package hr.emocio.recoresto.search.enrichment;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.Test;

class RobotsTxtTest {

    private static final String AGENT = "RecoResto/0.1 (proof of concept)";

    @Test
    void everythingIsAllowedWithoutRules() {
        assertThat(RobotsTxt.parse("", AGENT).allows("/")).isTrue();
        assertThat(RobotsTxt.parse(null, AGENT).allows("/menu")).isTrue();
    }

    @Test
    void disallowedPrefixesAreRefusedForEveryone() {
        RobotsTxt robots = RobotsTxt.parse("User-agent: *\nDisallow: /private\n", AGENT);

        assertThat(robots.allows("/private/page")).isFalse();
        assertThat(robots.allows("/")).isTrue();
    }

    @Test
    void disallowSlashRefusesTheWholeSite() {
        assertThat(RobotsTxt.parse("User-agent: *\nDisallow: /\n", AGENT).allows("/")).isFalse();
    }

    @Test
    void theLongestMatchingRuleWinsAndAllowBeatsDisallowOnATie() {
        RobotsTxt robots = RobotsTxt.parse("User-agent: *\nDisallow: /a\nAllow: /a/public\n", AGENT);

        assertThat(robots.allows("/a/secret")).isFalse();
        assertThat(robots.allows("/a/public/x")).isTrue();
    }

    @Test
    void ourOwnGroupWinsOverTheWildcardGroup() {
        String file = "User-agent: *\nDisallow: /\n\nUser-agent: RecoResto\nDisallow: /admin\n";

        RobotsTxt robots = RobotsTxt.parse(file, AGENT);

        assertThat(robots.allows("/")).isTrue();
        assertThat(robots.allows("/admin")).isFalse();
    }

    @Test
    void wildcardsAndEndAnchorsAreUnderstoodAndCommentsIgnored() {
        RobotsTxt robots = RobotsTxt.parse("User-agent: *  # all\nDisallow: /*.pdf$\nDisallow:\n", AGENT);

        assertThat(robots.allows("/menu.pdf")).isFalse();
        assertThat(robots.allows("/menu.pdf.html")).isTrue();
    }
}
