package com.muledetection.integration;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.security.test.context.support.WithMockUser;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.test.web.servlet.MockMvc;

import java.nio.charset.StandardCharsets;

import static org.hamcrest.Matchers.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

// Run against a temporary database so tests can replace the active upload without touching saved work.
@SpringBootTest(properties = {"spring.datasource.url=jdbc:h2:mem:pipeline;DB_CLOSE_DELAY=-1",
        "app.login.emails=allowed@example.invalid", "app.login.resend-key=",
        "spring.mail.username=", "spring.mail.password="})
@AutoConfigureMockMvc
class PipelineIntegrationTest {

    @Autowired
    private MockMvc mockMvc;

    @Test
    void unknownAddressGetsDirectFeedbackWithoutExposingProtectedData() throws Exception {
        mockMvc.perform(post("/auth/code").param("email", "unknown@example.invalid").with(csrf()))
                .andExpect(status().isUnprocessableEntity())
                .andExpect(content().string("Unauthorized email address"));
        mockMvc.perform(post("/auth/code").param("email", "allowed@example.invalid").with(csrf()))
                .andExpect(status().isServiceUnavailable());
        mockMvc.perform(post("/auth/code").param("email", "unknown@example.invalid"))
                .andExpect(status().isForbidden());
        mockMvc.perform(get("/healthz")).andExpect(status().isServiceUnavailable());
        mockMvc.perform(get("/api/history")).andExpect(status().isUnauthorized());
    }

    @Test
    // Check the URLs directly. A working sign-in page alone would not prove the data routes are protected.
    void anonymousRequestsCannotReadInvestigations() throws Exception {
        mockMvc.perform(get("/")).andExpect(status().isOk());
        mockMvc.perform(get("/workspace.html")).andExpect(redirectedUrlPattern("**/login.html"));
        mockMvc.perform(get("/api/dataset/summary")).andExpect(status().isUnauthorized());
        mockMvc.perform(get("/api/reports/A/html")).andExpect(status().isUnauthorized());
    }

    @Test
    @WithMockUser
    @DisplayName("End-to-End Pipeline: Upload CSV -> Run Detection -> Query Suspicious Accounts -> Inspect Account -> Verify Graph")
    void testEndToEndPipeline() throws Exception {
        String csvData = "transaction_id,sender_account,receiver_account,amount,timestamp,transaction_type\n" +
                "TX01,SMURF1,MULE_NODE,49000.00,2026-09-01 10:00:00,TRANSFER\n" +
                "TX02,SMURF2,MULE_NODE,48500.00,2026-09-01 10:05:00,TRANSFER\n" +
                "TX03,MULE_NODE,EXIT_NODE,96000.00,2026-09-01 10:12:00,TRANSFER\n" +
                "TX04,CORP,USER_A,5000.00,2026-09-01 11:00:00,TRANSFER\n" +
                "TX05,CORP,USER_B,5000.00,2026-09-01 11:00:00,TRANSFER\n";

        MockMultipartFile file = new MockMultipartFile(
                "file",
                "pipeline_test.csv",
                "text/csv",
                csvData.getBytes(StandardCharsets.UTF_8)
        );

        mockMvc.perform(get("/api/dataset/summary"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.totalTransactions", is(0)))
                .andExpect(jsonPath("$.totalAccounts", is(0)));
        mockMvc.perform(get("/api/dataset/validation-report"))
                .andExpect(status().isNoContent());

        mockMvc.perform(multipart("/api/dataset/upload").file(file))
                .andExpect(status().isForbidden());

        // Step 1: Upload CSV
        mockMvc.perform(multipart("/api/dataset/upload").file(file).with(csrf()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.valid", is(true)))
                .andExpect(jsonPath("$.validRecords", is(5)));

        // Step 2: Query Dataset Summary
        mockMvc.perform(get("/api/dataset/summary"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.totalTransactions", is(5)))
                .andExpect(jsonPath("$.totalAccounts", greaterThanOrEqualTo(4)));

        mockMvc.perform(get("/api/dataset/overview"))
                .andExpect(jsonPath("$.preview", hasSize(5)))
                .andExpect(jsonPath("$.daily['2026-09-01']", is(5)));

        // Step 3: Query Suspicious Accounts
        mockMvc.perform(get("/api/accounts/suspicious"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$", not(empty())))
                .andExpect(jsonPath("$[0].accountId", notNullValue()));

        // Step 4: Account Investigation
        mockMvc.perform(get("/api/accounts/MULE_NODE"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.accountId", is("MULE_NODE")))
                .andExpect(jsonPath("$.passThroughRatio", greaterThan(0.9)))
                .andExpect(jsonPath("$.avgHoldingTimeMinutes", lessThanOrEqualTo(15.0)))
                .andExpect(jsonPath("$.explanation", notNullValue()));

        // Step 5: Network Graph
        mockMvc.perform(get("/api/graph"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.nodes", not(empty())))
                .andExpect(jsonPath("$.nodes[*].riskCategory", not(hasItem("LOW"))))
                .andExpect(jsonPath("$.edges", isA(java.util.List.class)));
        mockMvc.perform(get("/api/graph?maxNodes=1"))
                .andExpect(jsonPath("$.nodes", hasSize(1)));

        // Step 6: Ego Network
        mockMvc.perform(get("/api/graph/account/MULE_NODE?hops=1"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.centerAccountId", is("MULE_NODE")))
                .andExpect(jsonPath("$.nodes[*].riskCategory", not(hasItem("LOW"))))
                .andExpect(jsonPath("$.nodes", not(empty())));

        // Step 7: HTML Dossier Report
        mockMvc.perform(get("/api/reports/MULE_NODE/html"))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("Potential Money Mule Investigation Dossier")))
                .andExpect(content().string(containsString("MULE_NODE")));

        // Step 8: Empirical Model Comparison
        mockMvc.perform(get("/api/analysis/model-comparison"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.variants", hasSize(4)));

        String header = csvData.substring(0, csvData.indexOf('\n') + 1);
        MockMultipartFile invalid = new MockMultipartFile("file", "invalid.csv", "text/csv",
                (header + "BAD,A,B,-10,2026-09-01 10:00:00,TRANSFER\n").getBytes(StandardCharsets.UTF_8));
        mockMvc.perform(multipart("/api/dataset/upload").file(invalid).with(csrf()))
                .andExpect(status().isBadRequest());
        mockMvc.perform(get("/api/dataset/validation-report"))
                .andExpect(jsonPath("$.filename", is("pipeline_test.csv")));

        // A second file lets us check two promises together. The graph should change while the first
        // upload's report should still open from History.
        MockMultipartFile replacement = new MockMultipartFile("file", "replacement.csv", "text/csv",
                (header + "NEW,A,B,10,2026-09-01 10:00:00,TRANSFER\n").getBytes(StandardCharsets.UTF_8));
        mockMvc.perform(multipart("/api/dataset/upload").file(replacement).param("name", "  December review  ").with(csrf()))
                .andExpect(status().isOk());
        mockMvc.perform(get("/api/dataset/summary"))
                .andExpect(jsonPath("$.totalTransactions", is(1)))
                .andExpect(jsonPath("$.totalAccounts", is(2)));
        mockMvc.perform(get("/api/graph"))
                .andExpect(jsonPath("$.nodes", hasSize(2)))
                .andExpect(jsonPath("$.edges", hasSize(1)))
                .andExpect(content().string(not(containsString("MULE_NODE"))));

        mockMvc.perform(get("/api/history"))
                .andExpect(jsonPath("$", hasSize(2)))
                .andExpect(jsonPath("$[0].filename", is("replacement.csv")))
                .andExpect(jsonPath("$[0].name", is("December review")))
                .andExpect(jsonPath("$[1].name", is("pipeline_test.csv")));
        // Leave the token out on purpose. Even a signed-in user should need it to change a saved name.
        mockMvc.perform(post("/api/history/1/name").param("name", "Review"))
                .andExpect(status().isForbidden());
        mockMvc.perform(post("/api/history/1/name").param("name", "  ").with(csrf()))
                .andExpect(status().isBadRequest());
        mockMvc.perform(post("/api/history/1/name").param("name", "A".repeat(101)).with(csrf()))
                .andExpect(status().isBadRequest());
        mockMvc.perform(post("/api/history/1/name").param("name", "September review").with(csrf()))
                .andExpect(status().isOk());
        mockMvc.perform(get("/api/history"))
                .andExpect(jsonPath("$[1].name", is("September review")))
                .andExpect(jsonPath("$[1].filename", is("pipeline_test.csv")));
        mockMvc.perform(get("/api/dataset/summary"))
                .andExpect(jsonPath("$.totalTransactions", is(1)));
        mockMvc.perform(get("/api/history/1/accounts"))
                .andExpect(jsonPath("$", hasSize(7)));
        mockMvc.perform(get("/api/history/1/analysis"))
                .andExpect(jsonPath("$.name", is("September review")))
                .andExpect(jsonPath("$.validation.validRecords", is(5)))
                .andExpect(jsonPath("$.models.variants", hasSize(4)));
        mockMvc.perform(get("/api/history/1/report").param("account", "MULE_NODE"))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("TX03")));
    }
}
