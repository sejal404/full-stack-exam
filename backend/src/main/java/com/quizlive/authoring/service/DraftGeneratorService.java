package com.quizlive.authoring.service;

import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.quizlive.authoring.dto.AuthoringDtos.*;
import com.quizlive.core.exception.ApiException;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.apache.pdfbox.Loader;
import org.apache.pdfbox.pdmodel.PDDocument;
import org.apache.pdfbox.text.PDFTextStripper;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.web.multipart.MultipartFile;

import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.time.Duration;
import java.util.*;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

@Service
@RequiredArgsConstructor
@Slf4j
public class DraftGeneratorService {

    private final QuizValidatorService validatorService;
    private final ObjectMapper objectMapper;

    @Value("${app.llm.openai-api-key:}")
    private String openAiApiKey;

    @Value("${app.llm.openai-model:gpt-4o-mini}")
    private String openAiModel;

    @Value("${app.llm.gemini-api-key:}")
    private String geminiApiKey;

    @Value("${app.llm.gemini-model:gemini-2.0-flash}")
    private String geminiModel;

    public DraftGenerationResponse generateFromTopic(String topic, int count, List<String> requestedTypes) {
        int safeCount = Math.max(1, Math.min(count, 15));
        List<String> types = normalizeTypes(requestedTypes);

        Optional<List<QuestionDTO>> llmResult = tryLlmGeneration(
                "Generate " + safeCount + " classroom quiz draft questions about topic: \"" + topic + "\".",
                types, safeCount);

        String source = "TOPIC";
        List<QuestionDTO> drafts;
        if (llmResult.isPresent()) {
            source = hasOpenAi() ? "LLM_OPENAI" : "LLM_GEMINI";
            drafts = llmResult.get();
        } else {
            drafts = buildDeterministicTopicDrafts(topic.trim(), safeCount, types);
        }

        ValidationResultDTO validation = validatorService.validateDraftDtos(drafts);
        return DraftGenerationResponse.builder()
                .source(source)
                .extractedSummary("Generated " + drafts.size() + " draft question(s) for topic: " + topic)
                .drafts(drafts)
                .validation(validation)
                .build();
    }

    public DraftGenerationResponse generateFromPdf(MultipartFile file, int count, List<String> requestedTypes) {
        if (file == null || file.isEmpty()) {
            throw ApiException.badRequest("Please upload a non-empty PDF file.");
        }

        String extractedText;
        try (PDDocument doc = Loader.loadPDF(file.getBytes())) {
            PDFTextStripper stripper = new PDFTextStripper();
            stripper.setEndPage(Math.min(doc.getNumberOfPages(), 15));
            extractedText = stripper.getText(doc);
        } catch (Exception e) {
            throw ApiException.badRequest("Could not extract text from PDF: " + e.getMessage());
        }

        String cleaned = extractedText == null ? "" : extractedText.replaceAll("\\s+", " ").trim();
        if (cleaned.length() < 30) {
            throw ApiException.badRequest("Uploaded PDF does not contain enough selectable text to generate questions.");
        }

        int safeCount = Math.max(1, Math.min(count, 15));
        List<String> types = normalizeTypes(requestedTypes);

        String contextSnippet = cleaned.substring(0, Math.min(cleaned.length(), 6000));
        Optional<List<QuestionDTO>> llmResult = tryLlmGeneration(
                "Generate " + safeCount + " classroom quiz draft questions strictly grounded in this PDF excerpt:\n\n" + contextSnippet,
                types, safeCount);

        String source = "PDF";
        List<QuestionDTO> drafts;
        if (llmResult.isPresent()) {
            source = hasOpenAi() ? "LLM_OPENAI" : "LLM_GEMINI";
            drafts = llmResult.get();
        } else {
            drafts = buildDeterministicPdfDrafts(cleaned, file.getOriginalFilename(), safeCount, types);
        }

        ValidationResultDTO validation = validatorService.validateDraftDtos(drafts);
        String preview = cleaned.substring(0, Math.min(cleaned.length(), 220)) + (cleaned.length() > 220 ? "..." : "");
        return DraftGenerationResponse.builder()
                .source(source)
                .extractedSummary("Extracted " + cleaned.length() + " chars from " + file.getOriginalFilename() + ": " + preview)
                .drafts(drafts)
                .validation(validation)
                .build();
    }

    private List<String> normalizeTypes(List<String> requestedTypes) {
        if (requestedTypes == null || requestedTypes.isEmpty()) {
            return List.of("MCQ", "TRUE_FALSE", "TEXT_ANSWER", "POLL");
        }
        List<String> valid = requestedTypes.stream()
                .map(t -> t.trim().toUpperCase())
                .filter(t -> Set.of("MCQ", "TRUE_FALSE", "TEXT_ANSWER", "POLL").contains(t))
                .toList();
        return valid.isEmpty() ? List.of("MCQ", "TRUE_FALSE", "TEXT_ANSWER", "POLL") : valid;
    }

    private boolean hasOpenAi() {
        return openAiApiKey != null && !openAiApiKey.isBlank();
    }

    private boolean hasGemini() {
        return geminiApiKey != null && !geminiApiKey.isBlank();
    }

    private Optional<List<QuestionDTO>> tryLlmGeneration(String instruction, List<String> types, int count) {
        if (!hasOpenAi() && !hasGemini()) {
            return Optional.empty();
        }

        String systemPrompt = """
                You are an expert classroom quiz author. Return ONLY a raw JSON array (no markdown fences) of %d question objects.
                Allowed types: %s.
                Each object must have:
                - "type": one of %s
                - "text": string question prompt
                - "timeLimitSeconds": integer (15-45)
                - "points": integer (0 for POLL, 100-200 for graded)
                - "explanation": short string
                - "acceptedAnswers": pipe-separated accepted answers (REQUIRED for TEXT_ANSWER, null otherwise)
                - "options": array of {"text": string, "isCorrect": boolean, "orderIndex": integer} (empty for TEXT_ANSWER, 2 options for TRUE_FALSE, 4 options for MCQ/POLL; for POLL set all isCorrect=false).
                """.formatted(count, String.join(",", types), String.join(",", types));

        try {
            String rawJson;
            if (hasOpenAi()) {
                rawJson = callOpenAi(systemPrompt, instruction);
            } else {
                rawJson = callGemini(systemPrompt + "\n\n" + instruction);
            }
            String stripped = rawJson.trim();
            if (stripped.startsWith("```")) {
                stripped = stripped.replaceAll("^```[a-zA-Z]*\\s*", "").replaceAll("\\s*```$", "");
            }
            List<QuestionDTO> parsed = objectMapper.readValue(stripped, new TypeReference<>() {});
            for (int i = 0; i < parsed.size(); i++) {
                QuestionDTO q = parsed.get(i);
                q.setId(UUID.randomUUID());
                q.setOrderIndex(i);
                q.setSpeedBonusEnabled(!"POLL".equals(q.getType()));
                if (q.getOptions() == null) q.setOptions(new ArrayList<>());
                for (int j = 0; j < q.getOptions().size(); j++) {
                    q.getOptions().get(j).setId(UUID.randomUUID());
                    q.getOptions().get(j).setOrderIndex(j);
                }
            }
            return Optional.of(parsed);
        } catch (Exception e) {
            log.warn("Optional LLM call failed, falling back to deterministic draft generator: {}", e.getMessage());
            return Optional.empty();
        }
    }

    private String callOpenAi(String systemPrompt, String userPrompt) throws Exception {
        Map<String, Object> body = Map.of(
                "model", openAiModel,
                "temperature", 0.4,
                "messages", List.of(
                        Map.of("role", "system", "content", systemPrompt),
                        Map.of("role", "user", "content", userPrompt)
                )
        );
        HttpClient client = HttpClient.newBuilder().connectTimeout(Duration.ofSeconds(10)).build();
        HttpRequest req = HttpRequest.newBuilder()
                .uri(URI.create("https://api.openai.com/v1/chat/completions"))
                .timeout(Duration.ofSeconds(25))
                .header("Authorization", "Bearer " + openAiApiKey)
                .header("Content-Type", "application/json")
                .POST(HttpRequest.BodyPublishers.ofString(objectMapper.writeValueAsString(body)))
                .build();
        HttpResponse<String> res = client.send(req, HttpResponse.BodyHandlers.ofString());
        if (res.statusCode() >= 400) throw new RuntimeException("OpenAI HTTP " + res.statusCode());
        JsonNode root = objectMapper.readTree(res.body());
        return root.path("choices").get(0).path("message").path("content").asText();
    }

    private String callGemini(String prompt) throws Exception {
        Map<String, Object> body = Map.of(
                "contents", List.of(Map.of("parts", List.of(Map.of("text", prompt))))
        );
        HttpClient client = HttpClient.newBuilder().connectTimeout(Duration.ofSeconds(10)).build();
        String url = "https://generativelanguage.googleapis.com/v1beta/models/" + geminiModel + ":generateContent?key=" + geminiApiKey;
        HttpRequest req = HttpRequest.newBuilder()
                .uri(URI.create(url))
                .timeout(Duration.ofSeconds(25))
                .header("Content-Type", "application/json")
                .POST(HttpRequest.BodyPublishers.ofString(objectMapper.writeValueAsString(body)))
                .build();
        HttpResponse<String> res = client.send(req, HttpResponse.BodyHandlers.ofString());
        if (res.statusCode() >= 400) throw new RuntimeException("Gemini HTTP " + res.statusCode());
        JsonNode root = objectMapper.readTree(res.body());
        return root.path("candidates").get(0).path("content").path("parts").get(0).path("text").asText();
    }

    private List<QuestionDTO> buildDeterministicPdfDrafts(String text, String filename, int count, List<String> types) {
        List<String> sentences = Arrays.stream(text.split("(?<=[.!?])\\s+"))
                .map(String::trim)
                .filter(s -> s.length() >= 35 && s.length() <= 220)
                .distinct()
                .toList();

        List<String> keywords = extractKeywords(text);
        if (keywords.size() < 4) {
            keywords = new ArrayList<>(keywords);
            keywords.addAll(List.of("Abstraction", "Throughput", "Consistency", "Architecture"));
        }

        List<QuestionDTO> drafts = new ArrayList<>();
        String docLabel = filename != null ? filename.replaceAll("\\.pdf$", "") : "the uploaded document";

        for (int i = 0; i < count; i++) {
            String type = types.get(i % types.size());
            String sentence = sentences.isEmpty()
                    ? "Key concept in " + docLabel + " involves " + keywords.get(i % keywords.size()) + "."
                    : sentences.get(i % sentences.size());

            String keyTerm = findBestKeywordInSentence(sentence, keywords, i);

            switch (type) {
                case "TRUE_FALSE" -> drafts.add(QuestionDTO.builder()
                        .id(UUID.randomUUID())
                        .type("TRUE_FALSE")
                        .text("Based on " + docLabel + ": \"" + sentence + "\" — is this statement accurate?")
                        .explanation("Verified directly from the uploaded PDF content.")
                        .timeLimitSeconds(15)
                        .points(100)
                        .speedBonusEnabled(true)
                        .orderIndex(i)
                        .options(List.of(
                                opt("True", true, 0),
                                opt("False", false, 1)
                        ))
                        .build());

                case "TEXT_ANSWER" -> {
                    String blanked = sentence.replaceFirst("(?i)\\b" + Pattern.quote(keyTerm) + "\\b", "_____");
                    if (blanked.equals(sentence)) {
                        blanked = "Name the core term highlighted in " + docLabel + " (" + truncate(sentence, 100) + "):";
                    } else {
                        blanked = "Fill in the missing term from " + docLabel + ": \"" + blanked + "\"";
                    }
                    drafts.add(QuestionDTO.builder()
                            .id(UUID.randomUUID())
                            .type("TEXT_ANSWER")
                            .text(blanked)
                            .acceptedAnswers(keyTerm + "|" + keyTerm.toLowerCase())
                            .explanation("Expected term from source PDF: " + keyTerm)
                            .timeLimitSeconds(25)
                            .points(150)
                            .speedBonusEnabled(true)
                            .orderIndex(i)
                            .options(List.of())
                            .build());
                }

                case "POLL" -> drafts.add(QuestionDTO.builder()
                        .id(UUID.randomUUID())
                        .type("POLL")
                        .text("Which area of " + docLabel + " should we review in more detail next?")
                        .explanation("Live classroom pulse check (ungraded).")
                        .timeLimitSeconds(15)
                        .points(0)
                        .speedBonusEnabled(false)
                        .orderIndex(i)
                        .options(List.of(
                                opt(keywords.get(0 % keywords.size()), false, 0),
                                opt(keywords.get(1 % keywords.size()), false, 1),
                                opt(keywords.get(2 % keywords.size()), false, 2),
                                opt("All clear — move ahead", false, 3)
                        ))
                        .build());

                default -> { // MCQ
                    String blanked = sentence.replaceFirst("(?i)\\b" + Pattern.quote(keyTerm) + "\\b", "_____");
                    String prompt = !blanked.equals(sentence)
                            ? "Which concept completes this statement from " + docLabel + "? \"" + blanked + "\""
                            : "Which key concept is directly emphasized in: \"" + truncate(sentence, 120) + "\"?";

                    List<String> distractors = pickDistractors(keywords, keyTerm, 3);
                    List<OptionDTO> opts = new ArrayList<>();
                    opts.add(opt(keyTerm, true, 0));
                    for (int d = 0; d < distractors.size(); d++) {
                        opts.add(opt(distractors.get(d), false, d + 1));
                    }
                    Collections.shuffle(opts);
                    for (int j = 0; j < opts.size(); j++) opts.get(j).setOrderIndex(j);

                    drafts.add(QuestionDTO.builder()
                            .id(UUID.randomUUID())
                            .type("MCQ")
                            .text(prompt)
                            .explanation("Correct concept from PDF: " + keyTerm)
                            .timeLimitSeconds(20)
                            .points(100)
                            .speedBonusEnabled(true)
                            .orderIndex(i)
                            .options(opts)
                            .build());
                }
            }
        }
        return drafts;
    }

    private List<QuestionDTO> buildDeterministicTopicDrafts(String topic, int count, List<String> types) {
        List<QuestionDTO> drafts = new ArrayList<>();
        for (int i = 0; i < count; i++) {
            String type = types.get(i % types.size());
            switch (type) {
                case "TRUE_FALSE" -> drafts.add(QuestionDTO.builder()
                        .id(UUID.randomUUID())
                        .type("TRUE_FALSE")
                        .text("True or False: Mastering the core principles of " + topic + " improves real-world problem solving.")
                        .explanation("Draft T/F generated for topic: " + topic + ". Edit before publishing if needed.")
                        .timeLimitSeconds(15)
                        .points(100)
                        .speedBonusEnabled(true)
                        .orderIndex(i)
                        .options(List.of(opt("True", true, 0), opt("False", false, 1)))
                        .build());

                case "TEXT_ANSWER" -> drafts.add(QuestionDTO.builder()
                        .id(UUID.randomUUID())
                        .type("TEXT_ANSWER")
                        .text("In one or two words, name the primary subject of this quiz module:")
                        .acceptedAnswers(topic + "|" + topic.toLowerCase())
                        .explanation("Accepted answer defaults to topic keyword; customize for your exact prompt.")
                        .timeLimitSeconds(25)
                        .points(150)
                        .speedBonusEnabled(true)
                        .orderIndex(i)
                        .options(List.of())
                        .build());

                case "POLL" -> drafts.add(QuestionDTO.builder()
                        .id(UUID.randomUUID())
                        .type("POLL")
                        .text("What is your current familiarity with " + topic + "?")
                        .explanation("Ungraded classroom poll.")
                        .timeLimitSeconds(15)
                        .points(0)
                        .speedBonusEnabled(false)
                        .orderIndex(i)
                        .options(List.of(
                                opt("Beginner — just starting", false, 0),
                                opt("Intermediate — know the basics", false, 1),
                                opt("Advanced — ready for challenges", false, 2)
                        ))
                        .build());

                default -> drafts.add(QuestionDTO.builder()
                        .id(UUID.randomUUID())
                        .type("MCQ")
                        .text("Question " + (i + 1) + " on " + topic + ": Which approach represents best practice in " + topic + "?")
                        .explanation("Review and refine options before publishing.")
                        .timeLimitSeconds(20)
                        .points(100)
                        .speedBonusEnabled(true)
                        .orderIndex(i)
                        .options(List.of(
                                opt("Structured & validated " + topic + " workflow", true, 0),
                                opt("Ad-hoc unverified guesswork", false, 1),
                                opt("Skipping edge-case checks", false, 2),
                                opt("Ignoring core " + topic + " principles", false, 3)
                        ))
                        .build());
            }
        }
        return drafts;
    }

    private List<String> extractKeywords(String text) {
        Set<String> stopWords = Set.of("about", "above", "after", "again", "against", "because", "before", "between",
                "could", "during", "every", "first", "found", "having", "other", "should", "since", "their", "there",
                "these", "thing", "those", "through", "under", "using", "where", "which", "while", "would", "system");
        Map<String, Integer> freq = new LinkedHashMap<>();
        Matcher m = Pattern.compile("\\b[A-Za-z][A-Za-z0-9-]{4,22}\\b").matcher(text);
        while (m.find()) {
            String w = m.group();
            String lower = w.toLowerCase();
            if (!stopWords.contains(lower)) {
                freq.merge(capitalize(lower), 1, Integer::sum);
            }
        }
        return freq.entrySet().stream()
                .sorted((a, b) -> Integer.compare(b.getValue(), a.getValue()))
                .map(Map.Entry::getKey)
                .limit(20)
                .toList();
    }

    private String findBestKeywordInSentence(String sentence, List<String> keywords, int fallbackIdx) {
        String lower = sentence.toLowerCase();
        for (String kw : keywords) {
            if (lower.contains(kw.toLowerCase())) {
                return kw;
            }
        }
        return keywords.get(fallbackIdx % keywords.size());
    }

    private List<String> pickDistractors(List<String> keywords, String correct, int needed) {
        List<String> result = new ArrayList<>();
        for (String kw : keywords) {
            if (!kw.equalsIgnoreCase(correct) && result.size() < needed) {
                result.add(kw);
            }
        }
        while (result.size() < needed) {
            result.add("Concept " + (result.size() + 2));
        }
        return result;
    }

    private String capitalize(String s) {
        if (s == null || s.isEmpty()) return s;
        return Character.toUpperCase(s.charAt(0)) + s.substring(1);
    }

    private String truncate(String s, int max) {
        return s.length() <= max ? s : s.substring(0, max - 3) + "...";
    }

    private OptionDTO opt(String text, boolean correct, int order) {
        return OptionDTO.builder()
                .id(UUID.randomUUID())
                .text(text)
                .isCorrect(correct)
                .orderIndex(order)
                .build();
    }
}
