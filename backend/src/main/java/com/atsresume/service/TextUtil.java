package com.atsresume.service;

import java.util.*;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.stream.Collectors;

public final class TextUtil {
    private TextUtil() {}

    private static final Map<Pattern, String> SYNONYM_PATTERNS = Lexicon.SYNONYMS.entrySet().stream()
            .sorted((a, b) -> b.getKey().length() - a.getKey().length())
            .collect(Collectors.toMap(e -> boundary(e.getKey()), Map.Entry::getValue, (a, b) -> a, LinkedHashMap::new));

    private static final Pattern TOKEN = Pattern.compile("[a-z][a-z0-9+#./-]*[a-z0-9+#]|[a-z]");
    public static final Pattern EMAIL = Pattern.compile("[\\w.+-]+@[\\w-]+\\.[\\w.-]+");
    public static final Pattern PHONE = Pattern.compile("(\\+?\\d[\\d\\s().-]{8,}\\d)");
    public static final Pattern LINKEDIN = Pattern.compile("(https?://)?(www\\.)?linkedin\\.com/[\\w/-]+", Pattern.CASE_INSENSITIVE);
    public static final Pattern METRIC = Pattern.compile("(\\d+(\\.\\d+)?\\s*(%|percent|x\\b|k\\b|m\\b|\\+))|([$€£₹]\\s?\\d)|(\\b\\d{2,}\\b)");

    public static Pattern boundary(String term) {
        return Pattern.compile("(?<![a-z0-9])" + Pattern.quote(term) + "(?![a-z0-9])");
    }

    public static String normalize(String text) {
        if (text == null) return "";
        String t = text.toLowerCase(Locale.ROOT).replace('\u2019', '\'').replaceAll("[\\t\\x0B\\f\\r ]+", " ");
        for (Map.Entry<Pattern, String> e : SYNONYM_PATTERNS.entrySet()) {
            t = e.getKey().matcher(t).replaceAll(Matcher.quoteReplacement(e.getValue()));
        }
        return t;
    }

    public static boolean contains(String normText, String term) {
        if (boundary(term).matcher(normText).find()) return true;
        if (term.length() > 3 && !term.contains(" ")) {
            String alt = term.endsWith("s") ? term.substring(0, term.length() - 1) : term + "s";
            return boundary(alt).matcher(normText).find();
        }
        return false;
    }

    public static int count(String normText, String term) {
        Matcher m = boundary(term).matcher(normText);
        int c = 0;
        while (m.find()) c++;
        return c;
    }

    public static List<String> tokens(String normText) {
        List<String> out = new ArrayList<>();
        Matcher m = TOKEN.matcher(normText);
        while (m.find()) out.add(m.group().replaceAll("[./-]+$", ""));
        return out;
    }

    public static int wordCount(String text) {
        if (text == null || text.isBlank()) return 0;
        return text.trim().split("\\s+").length;
    }

    public static String firstWord(String line) {
        String t = line.replaceFirst("^[\\s•\\-*▪●◦·>]+", "").trim();
        int i = t.indexOf(' ');
        return (i < 0 ? t : t.substring(0, i)).toLowerCase(Locale.ROOT).replaceAll("[^a-z]", "");
    }

    public static boolean isBlank(String s) {
        return s == null || s.isBlank();
    }

    public static String titleCase(String s) {
        if (s.length() <= 4 && !s.contains(" ")) return s.toUpperCase(Locale.ROOT).equals(s) ? s : capitalizeSkill(s);
        return capitalizeSkill(s);
    }

    private static final Map<String, String> DISPLAY = Map.ofEntries(
            Map.entry("aws", "AWS"), Map.entry("sql", "SQL"), Map.entry("nosql", "NoSQL"), Map.entry("html", "HTML"),
            Map.entry("css", "CSS"), Map.entry("rest", "REST APIs"), Map.entry("graphql", "GraphQL"), Map.entry("grpc", "gRPC"),
            Map.entry("jpa", "JPA"), Map.entry("jdbc", "JDBC"), Map.entry("ci/cd", "CI/CD"), Map.entry("gcp", "GCP"),
            Map.entry("javascript", "JavaScript"), Map.entry("typescript", "TypeScript"), Map.entry("node.js", "Node.js"),
            Map.entry("next.js", "Next.js"), Map.entry("mysql", "MySQL"), Map.entry("postgresql", "PostgreSQL"),
            Map.entry("mongodb", "MongoDB"), Map.entry("dynamodb", "DynamoDB"), Map.entry("bigquery", "BigQuery"),
            Map.entry("github actions", "GitHub Actions"), Map.entry("gitlab ci", "GitLab CI"), Map.entry("devops", "DevOps"),
            Map.entry("llm", "LLM"), Map.entry("etl", "ETL"), Map.entry("sdlc", "SDLC"), Map.entry("jwt", "JWT"),
            Map.entry("oauth", "OAuth"), Map.entry("tcp/ip", "TCP/IP"), Map.entry("ec2", "EC2"), Map.entry("s3", "S3"),
            Map.entry("seo", "SEO"), Map.entry("crm", "CRM"), Map.entry("sap", "SAP"), Map.entry("itil", "ITIL"),
            Map.entry("pmp", "PMP"), Map.entry("tdd", "TDD"), Map.entry("bdd", "BDD"), Map.entry("pl/sql", "PL/SQL"),
            Map.entry("rxjs", "RxJS"), Map.entry("ngrx", "NgRx"), Map.entry("fastapi", "FastAPI"), Map.entry("asp.net", "ASP.NET"),
            Map.entry(".net", ".NET"), Map.entry("c#", "C#"), Map.entry("c++", "C++"), Map.entry("junit", "JUnit"),
            Map.entry("testng", "TestNG"), Map.entry("power bi", "Power BI"), Map.entry("a/b testing", "A/B Testing"),
            Map.entry("scikit-learn", "scikit-learn"), Map.entry("numpy", "NumPy"), Map.entry("pytorch", "PyTorch"),
            Map.entry("tensorflow", "TensorFlow"), Map.entry("openshift", "OpenShift"), Map.entry("rabbitmq", "RabbitMQ"),
            Map.entry("activemq", "ActiveMQ"), Map.entry("servicenow", "ServiceNow"), Map.entry("javascript es6", "JavaScript ES6"));

    public static String capitalizeSkill(String s) {
        String d = DISPLAY.get(s.toLowerCase(Locale.ROOT));
        if (d != null) return d;
        return Arrays.stream(s.split(" "))
                .map(w -> w.isEmpty() ? w : Character.toUpperCase(w.charAt(0)) + w.substring(1))
                .collect(Collectors.joining(" "));
    }
}
