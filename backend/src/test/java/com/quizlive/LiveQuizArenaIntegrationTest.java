package com.quizlive;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.apache.pdfbox.pdmodel.PDDocument;
import org.apache.pdfbox.pdmodel.PDPage;
import org.apache.pdfbox.pdmodel.PDPageContentStream;
import org.apache.pdfbox.pdmodel.font.PDType1Font;
import org.apache.pdfbox.pdmodel.font.Standard14Fonts;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;

import java.io.ByteArrayOutputStream;
import java.util.List;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@SpringBootTest(properties = {
        "spring.datasource.url=jdbc:h2:mem:quizarenatest;DB_CLOSE_DELAY=-1;MODE=PostgreSQL"
})
@AutoConfigureMockMvc
class LiveQuizArenaIntegrationTest {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private ObjectMapper objectMapper;

    private String loginAs(String email, String password) throws Exception {
        MvcResult res = mockMvc.perform(post("/api/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of("email", email, "password", password))))
                .andExpect(status().isOk())
                .andReturn();
        return objectMapper.readTree(res.getResponse().getContentAsString()).get("accessToken").asText();
    }

    @Test
    void fullEndToEndDemoFlow_authoringPdfGameReconnectAndCsvReport() throws Exception {
        String hostToken = loginAs("host@quizarena.local", "demo123");
        String adminToken = loginAs("admin@quizarena.local", "demo123");

        // 1. Generate and validate drafts from an uploaded PDF via PDFBox
        ByteArrayOutputStream pdfBytes = new ByteArrayOutputStream();
        try (PDDocument doc = new PDDocument()) {
            PDPage page = new PDPage();
            doc.addPage(page);
            try (PDPageContentStream cs = new PDPageContentStream(doc, page)) {
                cs.beginText();
                cs.setFont(new PDType1Font(Standard14Fonts.FontName.HELVETICA), 12);
                cs.newLineAtOffset(50, 700);
                cs.showText("Distributed systems rely on consensus algorithms like Raft for fault tolerance.");
                cs.newLineAtOffset(0, -20);
                cs.showText("Replication ensures availability even when individual server nodes fail.");
                cs.endText();
            }
            doc.save(pdfBytes);
        }

        MockMultipartFile pdfPart = new MockMultipartFile(
                "file", "distributed-notes.pdf", "application/pdf", pdfBytes.toByteArray());

        MvcResult pdfRes = mockMvc.perform(multipart("/api/quizzes/drafts/pdf")
                        .file(pdfPart)
                        .param("count", "4")
                        .header("Authorization", "Bearer " + hostToken))
                .andExpect(status().isOk())
                .andReturn();

        JsonNode pdfJson = objectMapper.readTree(pdfRes.getResponse().getContentAsString());
        assertThat(pdfJson.get("drafts").size()).isEqualTo(4);
        assertThat(pdfJson.get("validation").get("valid").asBoolean()).isTrue();

        // 2. Create a quiz with all 4 types (MCQ, TRUE_FALSE, TEXT_ANSWER, POLL)
        Map<String, Object> quizPayload = Map.of(
                "title", "Integration Demo Quiz",
                "description", "Covers MCQ, TF, Text, Poll",
                "category", "Engineering",
                "questions", List.of(
                        Map.of(
                                "type", "MCQ",
                                "text", "Which protocol is bidirectional?",
                                "timeLimitSeconds", 20,
                                "points", 100,
                                "speedBonusEnabled", true,
                                "orderIndex", 0,
                                "options", List.of(
                                        Map.of("text", "WebSocket", "isCorrect", true, "orderIndex", 0),
                                        Map.of("text", "POP3", "isCorrect", false, "orderIndex", 1)
                                )
                        ),
                        Map.of(
                                "type", "TRUE_FALSE",
                                "text", "TCP guarantees ordered delivery.",
                                "timeLimitSeconds", 15,
                                "points", 100,
                                "orderIndex", 1,
                                "options", List.of(
                                        Map.of("text", "True", "isCorrect", true, "orderIndex", 0),
                                        Map.of("text", "False", "isCorrect", false, "orderIndex", 1)
                                )
                        ),
                        Map.of(
                                "type", "TEXT_ANSWER",
                                "text", "What HTTP status means Created?",
                                "acceptedAnswers", "201|created",
                                "timeLimitSeconds", 20,
                                "points", 150,
                                "orderIndex", 2
                        ),
                        Map.of(
                                "type", "POLL",
                                "text", "Favorite backend framework?",
                                "timeLimitSeconds", 15,
                                "points", 0,
                                "orderIndex", 3,
                                "options", List.of(
                                        Map.of("text", "Spring Boot", "isCorrect", false, "orderIndex", 0),
                                        Map.of("text", "FastAPI", "isCorrect", false, "orderIndex", 1)
                                )
                        )
                )
        );

        MvcResult quizRes = mockMvc.perform(post("/api/quizzes")
                        .header("Authorization", "Bearer " + hostToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(quizPayload)))
                .andExpect(status().isCreated())
                .andReturn();
        String quizId = objectMapper.readTree(quizRes.getResponse().getContentAsString()).get("id").asText();

        // 3. Create live game and verify QR code
        MvcResult gameRes = mockMvc.perform(post("/api/games")
                        .header("Authorization", "Bearer " + hostToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of("quizId", quizId, "autoAdvance", false))))
                .andExpect(status().isCreated())
                .andReturn();
        JsonNode gameNode = objectMapper.readTree(gameRes.getResponse().getContentAsString());
        String gameId = gameNode.get("gameId").asText();
        String pin = gameNode.get("pin").asText();

        mockMvc.perform(get("/api/games/" + pin + "/qr"))
                .andExpect(status().isOk())
                .andExpect(content().contentType(MediaType.IMAGE_PNG));

        // 4. Join from two clients
        MvcResult p1Res = mockMvc.perform(post("/api/games/" + pin + "/join")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of("displayName", "Alice", "avatarEmoji", "🚀"))))
                .andExpect(status().isOk())
                .andReturn();
        JsonNode p1 = objectMapper.readTree(p1Res.getResponse().getContentAsString());
        String p1Id = p1.get("participantId").asText();

        MvcResult p2Res = mockMvc.perform(post("/api/games/" + pin + "/join")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of("displayName", "Bob", "avatarEmoji", "🦊"))))
                .andExpect(status().isOk())
                .andReturn();
        JsonNode p2 = objectMapper.readTree(p2Res.getResponse().getContentAsString());
        String p2Id = p2.get("participantId").asText();
        String p2Token = p2.get("reconnectToken").asText();

        // 5. Start game (Q1: MCQ)
        MvcResult startRes = mockMvc.perform(post("/api/games/" + gameId + "/start")
                        .header("Authorization", "Bearer " + hostToken))
                .andExpect(status().isOk())
                .andReturn();
        JsonNode q1State = objectMapper.readTree(startRes.getResponse().getContentAsString());
        assertThat(q1State.get("phase").asText()).isEqualTo("QUESTION_ACTIVE");
        String q1Id = q1State.get("currentQuestion").get("id").asText();
        String q1Opt1 = q1State.get("currentQuestion").get("options").get(0).get("id").asText();
        // Correct answer must NOT be leaked to players during QUESTION_ACTIVE
        assertThat(q1State.get("currentQuestion").get("options").get(0).get("isCorrect").isNull()).isTrue();

        // Player 1 answers Q1, then tries a second time -> must reject duplicate!
        mockMvc.perform(post("/api/games/" + gameId + "/answer")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of(
                                "participantId", p1Id, "questionId", q1Id, "optionId", q1Opt1))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.accepted").value(true));

        mockMvc.perform(post("/api/games/" + gameId + "/answer")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of(
                                "participantId", p1Id, "questionId", q1Id, "optionId", q1Opt1))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.accepted").value(false));

        // Player 2 reconnects mid-round and sees active Q1, then answers
        MvcResult recRes = mockMvc.perform(post("/api/games/" + pin + "/reconnect")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of(
                                "participantId", p2Id, "reconnectToken", p2Token))))
                .andExpect(status().isOk())
                .andReturn();
        JsonNode recNode = objectMapper.readTree(recRes.getResponse().getContentAsString());
        assertThat(recNode.get("phase").asText()).isEqualTo("QUESTION_ACTIVE");
        assertThat(recNode.get("currentQuestion").get("id").asText()).isEqualTo(q1Id);

        mockMvc.perform(post("/api/games/" + gameId + "/answer")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of(
                                "participantId", p2Id, "questionId", q1Id, "optionId", q1Opt1))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.accepted").value(true));

        // All players answered -> server auto-revealed Q1! Advance to Q2 (TRUE_FALSE)
        mockMvc.perform(post("/api/games/" + gameId + "/next")
                        .header("Authorization", "Bearer " + hostToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.phase").value("LEADERBOARD"));

        // Advance to Q2
        mockMvc.perform(post("/api/games/" + gameId + "/next")
                        .header("Authorization", "Bearer " + hostToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.currentQuestion.type").value("TRUE_FALSE"));

        // Skip Q2 reveal -> leaderboard -> Q3 (TEXT_ANSWER)
        mockMvc.perform(post("/api/games/" + gameId + "/reveal").header("Authorization", "Bearer " + hostToken)).andExpect(status().isOk());
        mockMvc.perform(post("/api/games/" + gameId + "/next").header("Authorization", "Bearer " + hostToken)).andExpect(status().isOk());
        MvcResult q3Res = mockMvc.perform(post("/api/games/" + gameId + "/next").header("Authorization", "Bearer " + hostToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.currentQuestion.type").value("TEXT_ANSWER"))
                .andReturn();
        String q3Id = objectMapper.readTree(q3Res.getResponse().getContentAsString()).get("currentQuestion").get("id").asText();

        // Player 1 submits text answer "201"
        mockMvc.perform(post("/api/games/" + gameId + "/answer")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of(
                                "participantId", p1Id, "questionId", q3Id, "textAnswer", "201"))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.accepted").value(true));

        // End game and download CSV report
        mockMvc.perform(post("/api/games/" + gameId + "/end")
                        .header("Authorization", "Bearer " + hostToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.phase").value("ENDED"));

        MvcResult csvRes = mockMvc.perform(get("/api/games/" + gameId + "/report.csv")
                        .header("Authorization", "Bearer " + hostToken))
                .andExpect(status().isOk())
                .andExpect(header().string("Content-Type", org.hamcrest.Matchers.containsString("text/csv")))
                .andReturn();
        String csv = csvRes.getResponse().getContentAsString();
        assertThat(csv).contains("Integration Demo Quiz", "Alice", "Bob", "201");

        // Admin overview check
        mockMvc.perform(get("/api/admin/overview")
                        .header("Authorization", "Bearer " + adminToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.totalUsers").isNumber());
    }

    @Test
    void serverTaskScheduler_automaticallyTransitionsToRevealWhenDeadlineExpires() throws Exception {
        String hostToken = loginAs("host@quizarena.local", "demo123");

        Map<String, Object> quizPayload = Map.of(
                "title", "Timer Deadline Test Quiz",
                "questions", List.of(
                        Map.of(
                                "type", "TRUE_FALSE",
                                "text", "Server drives deadlines.",
                                "timeLimitSeconds", 5,
                                "points", 100,
                                "orderIndex", 0,
                                "options", List.of(
                                        Map.of("text", "True", "isCorrect", true, "orderIndex", 0),
                                        Map.of("text", "False", "isCorrect", false, "orderIndex", 1)
                                )
                        )
                )
        );

        MvcResult quizRes = mockMvc.perform(post("/api/quizzes")
                        .header("Authorization", "Bearer " + hostToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(quizPayload)))
                .andExpect(status().isCreated())
                .andReturn();
        String quizId = objectMapper.readTree(quizRes.getResponse().getContentAsString()).get("id").asText();

        MvcResult gameRes = mockMvc.perform(post("/api/games")
                        .header("Authorization", "Bearer " + hostToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of("quizId", quizId, "autoAdvance", false))))
                .andExpect(status().isCreated())
                .andReturn();
        String gameId = objectMapper.readTree(gameRes.getResponse().getContentAsString()).get("gameId").asText();

        mockMvc.perform(post("/api/games/" + gameId + "/start")
                        .header("Authorization", "Bearer " + hostToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.phase").value("QUESTION_ACTIVE"));

        // Wait slightly over the 5s server deadline for TaskScheduler to fire
        Thread.sleep(5600);

        mockMvc.perform(get("/api/games/" + gameId + "/state"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.phase").value("QUESTION_REVEAL"));
    }
}
