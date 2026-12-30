package com.pln.backend;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.user;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.multipart;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.pln.backend.domain.AuditEvent;
import com.pln.backend.domain.PieceJustificative;
import com.pln.backend.domain.StatutDossier;
import com.pln.backend.domain.StatutPiece;
import com.pln.backend.repository.AuditEventRepository;
import com.pln.backend.repository.ControlePieceRepository;
import com.pln.backend.repository.DossierRepository;
import com.pln.backend.repository.PieceJustificativeRepository;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Comparator;
import java.util.List;
import java.util.UUID;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.test.web.servlet.MvcResult;
import org.springframework.test.web.servlet.MockMvc;
import org.testcontainers.containers.PostgreSQLContainer;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;

@SpringBootTest
@AutoConfigureMockMvc
@Testcontainers(disabledWithoutDocker = true)
class BackendFlowIntegrationTest {
    private static final Path STORAGE_DIRECTORY = createStorageDirectory();

    @Container
    static final PostgreSQLContainer<?> POSTGRES = new PostgreSQLContainer<>("postgres:16-alpine")
            .withDatabaseName("pln_test")
            .withUsername("pln_test")
            .withPassword("pln_test");

    @Autowired
    private MockMvc mockMvc;
    @Autowired
    private ObjectMapper objectMapper;
    @Autowired
    private DossierRepository dossierRepository;
    @Autowired
    private PieceJustificativeRepository pieceRepository;
    @Autowired
    private ControlePieceRepository controleRepository;
    @Autowired
    private AuditEventRepository auditEventRepository;

    @DynamicPropertySource
    static void configureProperties(DynamicPropertyRegistry registry) {
        registry.add("spring.datasource.url", POSTGRES::getJdbcUrl);
        registry.add("spring.datasource.username", POSTGRES::getUsername);
        registry.add("spring.datasource.password", POSTGRES::getPassword);
        registry.add("spring.security.oauth2.resourceserver.jwt.issuer-uri",
                () -> "http://localhost:8080/realms/pln-realm");
        registry.add("spring.security.oauth2.resourceserver.jwt.jwk-set-uri",
                () -> "http://localhost:8080/realms/pln-realm/protocol/openid-connect/certs");
        registry.add("pln.storage.base-path", () -> STORAGE_DIRECTORY.toString());
        registry.add("pln.dossier.required-piece-types", () -> "IDENTITE");
    }

    @BeforeEach
    void cleanDatabase() {
        controleRepository.deleteAll();
        pieceRepository.deleteAll();
        dossierRepository.deleteAll();
        auditEventRepository.deleteAll();
    }

    @AfterAll
    static void removeTestFiles() throws IOException {
        if (Files.exists(STORAGE_DIRECTORY)) {
            try (var paths = Files.walk(STORAGE_DIRECTORY)) {
                for (Path path : paths.sorted(Comparator.reverseOrder()).toList()) {
                    Files.deleteIfExists(path);
                }
            }
        }
    }

    @Test
    void createsReviewsResubmitsAndAuditsACompleteDossierFlow() throws Exception {
        String dossierId = createDossier();
        String pieceV1Id = uploadFirstVersion(dossierId);

        mockMvc.perform(post("/api/dossiers/{id}/soumettre", dossierId)
                        .with(user("guichet1").roles("GUICHETIER")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.statut").value("NUMERISE"));

        mockMvc.perform(post("/api/pieces/{pieceId}/verifier", pieceV1Id)
                        .with(user("notaire1").roles("NOTAIRE"))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"decision\":\"REJETE\",\"motif\":\"Document illisible\"}"))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.decision").value("REJETE"));

        mockMvc.perform(post("/api/dossiers/{id}/valider", dossierId)
                        .with(user("notaire1").roles("NOTAIRE")))
                .andExpect(status().isUnprocessableEntity())
                .andExpect(jsonPath("$.details[0]").value("IDENTITE"));

        mockMvc.perform(post("/api/dossiers/{id}/demander-complement", dossierId)
                        .with(user("notaire1").roles("NOTAIRE")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.statut").value("COMPLEMENT_REQUIS"));

        MvcResult versionResult = mockMvc.perform(multipart("/api/pieces/{pieceId}/versions", pieceV1Id)
                        .file(file("identity-v2.pdf", "document corrigé"))
                        .with(user("guichet1").roles("GUICHETIER")))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.version").value(2))
                .andReturn();
        String pieceV2Id = objectMapper.readTree(versionResult.getResponse().getContentAsString())
                .get("id").asText();

        mockMvc.perform(post("/api/pieces/{pieceId}/verifier", pieceV2Id)
                        .with(user("notaire1").roles("NOTAIRE"))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"decision\":\"VALIDE\"}"))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.decision").value("VALIDE"));

        mockMvc.perform(post("/api/dossiers/{id}/valider", dossierId)
                        .with(user("notaire1").roles("NOTAIRE")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.statut").value("VALIDE"));

        UUID dossierUuid = UUID.fromString(dossierId);
        List<PieceJustificative> pieces = pieceRepository.findByDossierId(dossierUuid);
        assertEquals(2, pieces.size());
        assertTrue(pieces.stream().anyMatch(piece -> piece.getVersion() == 1
                && piece.getStatut() == StatutPiece.REJETE));
        assertTrue(pieces.stream().anyMatch(piece -> piece.getVersion() == 2
                && piece.getStatut() == StatutPiece.VALIDE));
        assertEquals(2, controleRepository.count());

        List<AuditEvent> dossierEvents = auditEventRepository.findAll().stream()
                .filter(event -> event.getEntityId().equals(dossierUuid))
                .toList();
        assertTrue(dossierEvents.stream().anyMatch(event -> event.getAction().equals("DOSSIER_CREE")));
        assertTrue(dossierEvents.stream().anyMatch(event -> event.getAction().equals("DOSSIER_VALIDE")));
        assertEquals(StatutDossier.VALIDE, dossierRepository.findById(dossierUuid).orElseThrow().getStatut());
    }

    private String createDossier() throws Exception {
        MvcResult result = mockMvc.perform(post("/api/dossiers")
                        .with(user("guichet1").roles("GUICHETIER"))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"reference\":\"PLN-IT-001\"}"))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.statut").value("BROUILLON"))
                .andReturn();
        JsonNode response = objectMapper.readTree(result.getResponse().getContentAsString());
        return response.get("id").asText();
    }

    private String uploadFirstVersion(String dossierId) throws Exception {
        MvcResult result = mockMvc.perform(multipart("/api/dossiers/{id}/pieces", dossierId)
                        .file(file("identity-v1.pdf", "document initial"))
                        .param("typePiece", "IDENTITE")
                        .with(user("guichet1").roles("GUICHETIER")))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.version").value(1))
                .andReturn();
        return objectMapper.readTree(result.getResponse().getContentAsString()).get("id").asText();
    }

    private MockMultipartFile file(String filename, String content) {
        return new MockMultipartFile("file", filename, "application/pdf",
                content.getBytes(StandardCharsets.UTF_8));
    }

    private static Path createStorageDirectory() {
        try {
            return Files.createTempDirectory("pln-backend-it-");
        } catch (IOException exception) {
            throw new ExceptionInInitializerError(exception);
        }
    }
}
