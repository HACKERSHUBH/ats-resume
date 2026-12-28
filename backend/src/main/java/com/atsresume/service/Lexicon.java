package com.atsresume.service;

import java.util.*;

public final class Lexicon {
    private Lexicon() {}

    public static final Set<String> STOPWORDS = Set.copyOf(Arrays.asList(
            "a", "an", "the", "and", "or", "but", "if", "then", "so", "of", "to", "in", "on", "for", "with", "at", "by",
            "from", "as", "is", "are", "was", "were", "be", "been", "being", "have", "has", "had", "do", "does", "did",
            "will", "would", "shall", "should", "can", "could", "may", "might", "must", "this", "that", "these", "those",
            "it", "its", "we", "our", "you", "your", "they", "their", "them", "he", "she", "his", "her", "i", "me", "my",
            "us", "who", "whom", "which", "what", "when", "where", "why", "how", "all", "any", "both", "each", "few",
            "more", "most", "other", "some", "such", "no", "not", "only", "own", "same", "than", "too", "very", "also",
            "into", "about", "over", "under", "within", "across", "through", "per", "via", "etc", "including", "include",
            "includes", "using", "use", "used", "able", "ability", "strong", "excellent", "good", "great", "well",
            "work", "working", "works", "job", "role", "position", "candidate", "candidates", "team", "teams", "company",
            "years", "year", "experience", "experienced", "required", "requirements", "preferred", "plus", "responsibilities",
            "qualifications", "skills", "skill", "knowledge", "understanding", "ideal", "looking", "join", "opportunity",
            "new", "help", "make", "build", "ensure", "across", "based", "related", "relevant", "minimum", "least",
            "equivalent", "degree", "bachelor", "bachelors", "master", "masters", "field", "etc.", "e.g", "eg", "ie",
            "day", "days", "time", "environment", "world", "people", "every", "like", "one", "two", "three", "within",
            "who", "while", "up", "out", "need", "needs", "want", "apply", "benefits", "salary", "location", "remote",
            "hybrid", "office", "full", "part", "please", "equal", "employer", "applicants", "status", "regard",
            "without", "race", "color", "religion", "gender", "sexual", "orientation", "national", "origin", "disability",
            "veteran", "protected", "law", "us", "including", "highly", "proven", "track", "record", "demonstrated"));

    public static final Map<String, String> SYNONYMS = Map.ofEntries(
            Map.entry("js", "javascript"), Map.entry("ts", "typescript"), Map.entry("k8s", "kubernetes"),
            Map.entry("springboot", "spring boot"), Map.entry("nodejs", "node.js"),
            Map.entry("reactjs", "react"), Map.entry("react.js", "react"), Map.entry("angularjs", "angular"),
            Map.entry("vuejs", "vue"), Map.entry("vue.js", "vue"), Map.entry("postgres", "postgresql"),
            Map.entry("mongo", "mongodb"), Map.entry("ml", "machine learning"),
            Map.entry("nlp", "natural language processing"),
            Map.entry("gcp", "google cloud"), Map.entry("amazon web services", "aws"), Map.entry("ms azure", "azure"),
            Map.entry("ci cd", "ci/cd"), Map.entry("cicd", "ci/cd"), Map.entry("rest api", "rest"),
            Map.entry("restful", "rest"), Map.entry("restful api", "rest"), Map.entry("restful apis", "rest"),
            Map.entry("rest apis", "rest"), Map.entry("micro services", "microservices"), Map.entry("oop", "object oriented programming"),
            Map.entry("dotnet", ".net"), Map.entry("c sharp", "c#"), Map.entry("sql server", "sql server"),
            Map.entry("mssql", "sql server"), Map.entry("ms excel", "excel"), Map.entry("powerbi", "power bi"),
            Map.entry("gen ai", "generative ai"), Map.entry("genai", "generative ai"),
            Map.entry("llms", "llm"), Map.entry("ux", "user experience"),
            Map.entry("ui", "user interface"), Map.entry("qa", "quality assurance"), Map.entry("hr", "human resources"));

    public static final List<String> SKILLS = List.of(
            "java", "python", "javascript", "typescript", "c++", "c#", ".net", "asp.net", "golang", "rust", "kotlin", "swift",
            "scala", "ruby", "php", "matlab", "perl", "bash", "shell scripting", "powershell", "sql", "pl/sql", "nosql",
            "html", "css", "sass", "spring", "spring boot", "spring cloud", "spring security", "hibernate", "jpa", "jdbc",
            "microservices", "rest", "graphql", "grpc", "soap", "kafka", "rabbitmq", "activemq", "redis", "elasticsearch",
            "angular", "react", "vue", "next.js", "node.js", "express", "django", "flask", "fastapi", "rxjs", "redux", "ngrx",
            "jquery", "bootstrap", "tailwind", "webpack", "junit", "mockito", "jest", "cypress", "selenium", "playwright",
            "testng", "cucumber", "postman", "tdd", "bdd", "unit testing", "integration testing",
            "mysql", "postgresql", "oracle", "sql server", "mongodb", "cassandra", "dynamodb", "snowflake", "bigquery",
            "aws", "azure", "google cloud", "docker", "kubernetes", "openshift", "terraform", "ansible", "jenkins",
            "github actions", "gitlab ci", "ci/cd", "devops", "git", "linux", "unix", "maven", "gradle", "helm", "prometheus",
            "grafana", "splunk", "datadog", "ec2", "s3", "lambda", "serverless", "cloudformation",
            "machine learning", "deep learning", "artificial intelligence", "generative ai", "llm", "natural language processing",
            "computer vision", "tensorflow", "pytorch", "scikit-learn", "pandas", "numpy", "spark", "hadoop", "airflow",
            "databricks", "etl", "data warehousing", "data modeling", "data analysis", "data visualization", "tableau",
            "power bi", "excel", "statistics", "a/b testing",
            "agile", "scrum", "kanban", "jira", "confluence", "sdlc", "object oriented programming", "design patterns",
            "system design", "distributed systems", "multithreading", "data structures", "algorithms", "oauth", "jwt",
            "security", "cybersecurity", "networking", "tcp/ip", "api design", "api gateway", "event-driven architecture",
            "performance tuning", "troubleshooting", "debugging", "code review",
            "project management", "product management", "stakeholder management", "leadership", "mentoring",
            "communication", "problem solving", "collaboration", "salesforce", "sap", "servicenow", "figma",
            "user experience", "user interface", "quality assurance", "business analysis", "requirements gathering",
            "risk management", "budgeting", "forecasting", "financial analysis", "accounting", "marketing", "seo",
            "content strategy", "sales", "customer success", "crm", "human resources", "recruiting", "supply chain",
            "operations", "six sigma", "lean", "itil", "pmp");

    public static final Set<String> SECTION_HEADINGS = Set.of(
            "summary", "professional summary", "profile", "objective", "career objective", "about me",
            "experience", "work experience", "professional experience", "employment history", "work history",
            "education", "academic background", "qualifications", "skills", "technical skills", "core competencies",
            "key skills", "projects", "personal projects", "key projects", "certifications", "certificates", "licenses",
            "achievements", "awards", "accomplishments", "publications", "languages", "interests", "volunteer");

    public static final Set<String> ACTION_VERBS = Set.of(
            "achieved", "accelerated", "architected", "automated", "built", "championed", "collaborated", "created",
            "decreased", "delivered", "designed", "developed", "directed", "drove", "enabled", "engineered", "enhanced",
            "established", "executed", "expanded", "generated", "grew", "implemented", "improved", "increased",
            "initiated", "integrated", "introduced", "launched", "led", "managed", "mentored", "migrated", "modernized",
            "negotiated", "optimized", "orchestrated", "owned", "pioneered", "reduced", "refactored", "resolved",
            "restructured", "revamped", "saved", "scaled", "secured", "spearheaded", "streamlined", "strengthened",
            "transformed", "upgraded", "analyzed", "coordinated", "deployed", "maintained", "supported", "trained",
            "authored", "consolidated", "facilitated", "identified", "standardized", "partnered", "headed", "oversaw");

    public static final Map<String, String> WEAK_PHRASES = new LinkedHashMap<>();
    static {
        WEAK_PHRASES.put("was responsible for", "Owned");
        WEAK_PHRASES.put("responsible for", "Owned");
        WEAK_PHRASES.put("worked on", "Developed");
        WEAK_PHRASES.put("worked with", "Collaborated with");
        WEAK_PHRASES.put("helped to", "Contributed to");
        WEAK_PHRASES.put("helped", "Contributed to");
        WEAK_PHRASES.put("assisted in", "Supported");
        WEAK_PHRASES.put("assisted with", "Supported");
        WEAK_PHRASES.put("was involved in", "Contributed to");
        WEAK_PHRASES.put("involved in", "Contributed to");
        WEAK_PHRASES.put("participated in", "Contributed to");
        WEAK_PHRASES.put("did", "Executed");
        WEAK_PHRASES.put("made", "Created");
        WEAK_PHRASES.put("handled", "Managed");
        WEAK_PHRASES.put("tasked with", "Delivered");
    }
}
