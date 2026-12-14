package hr.emocio.recoresto.search.enrichment;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.regex.Pattern;

/**
 * The rules of a {@code robots.txt} for this project: the group naming our user agent product token, else the
 * {@code *} group. Longest matching rule wins, {@code Allow} wins a tie; {@code *} and a final {@code $} are understood.
 * A missing or empty file allows everything.
 */
final class RobotsTxt {

    private record Rule(Pattern pattern, int length, boolean allow) {
    }

    private final List<Rule> rules;

    private RobotsTxt(List<Rule> rules) {
        this.rules = rules;
    }

    static RobotsTxt parse(String body, String userAgent) {
        String token = userAgent.split("[/\\s]", 2)[0].toLowerCase(Locale.ROOT);
        List<Rule> own = new ArrayList<>();
        List<Rule> wildcard = new ArrayList<>();
        List<String> agents = new ArrayList<>();
        boolean readingAgents = false;
        for (String raw : body == null ? new String[0] : body.split("\\R")) {
            String line = raw.replaceFirst("#.*$", "").trim();
            int colon = line.indexOf(':');
            if (colon < 0) {
                continue;
            }
            String field = line.substring(0, colon).trim().toLowerCase(Locale.ROOT);
            String value = line.substring(colon + 1).trim();
            if (field.equals("user-agent")) {
                if (!readingAgents) {
                    agents.clear();
                }
                agents.add(value.toLowerCase(Locale.ROOT));
                readingAgents = true;
            } else if (field.equals("allow") || field.equals("disallow")) {
                readingAgents = false;
                if (value.isEmpty()) {
                    continue;
                }
                Rule rule = new Rule(pattern(value), value.length(), field.equals("allow"));
                if (agents.contains(token)) {
                    own.add(rule);
                } else if (agents.contains("*")) {
                    wildcard.add(rule);
                }
            }
        }
        return new RobotsTxt(own.isEmpty() ? wildcard : own);
    }

    boolean allows(String path) {
        Rule best = null;
        for (Rule rule : rules) {
            if (rule.pattern().matcher(path).find()
                    && (best == null || rule.length() > best.length() || (rule.length() == best.length() && rule.allow()))) {
                best = rule;
            }
        }
        return best == null || best.allow();
    }

    private static Pattern pattern(String rule) {
        boolean anchored = rule.endsWith("$");
        String body = anchored ? rule.substring(0, rule.length() - 1) : rule;
        StringBuilder regex = new StringBuilder("^");
        for (String part : body.split("\\*", -1)) {
            regex.append(Pattern.quote(part)).append(".*");
        }
        regex.setLength(regex.length() - 2);
        return Pattern.compile(regex + (anchored ? "$" : ""));
    }
}
