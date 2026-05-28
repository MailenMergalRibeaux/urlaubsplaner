package com.mmr.controller;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.mmr.domain.Bundesland;
import com.mmr.domain.Mitarbeiter;
import com.mmr.domain.Rolle;
import com.mmr.dto.RegisterFuehrungskraftRequest;
import com.mmr.repository.MitarbeiterRepository;
import com.mmr.service.FuehrungskraftService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.annotation.DirtiesContext;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@AutoConfigureMockMvc
@DirtiesContext(classMode = DirtiesContext.ClassMode.BEFORE_EACH_TEST_METHOD)
@ActiveProfiles("test")
class AuthRegisterIntegrationTest {

    @Autowired
    private MockMvc mockMvc;

    private ObjectMapper objectMapper;

    @Autowired
    private FuehrungskraftService service;

    @Autowired
    private MitarbeiterRepository repository;

    @Autowired
    private PasswordEncoder encoder;

    @BeforeEach
    void setUp() {
        objectMapper = new ObjectMapper();
    }

    @Test
    void register_mitKorrektemInviteCode_legtFuehrungskraftAn() throws Exception {
        // Arrange: einladende FK + Einladung
        String vorgesetzterId = "FK-VORG-1";
        String inviteCode = createEinladendeFuehrungskraftMitEinladung(vorgesetzterId);

        RegisterFuehrungskraftRequest req =
                createValidRequest("FK-REG-1", "frieda@example.com", inviteCode);

        // Act & Assert
        mockMvc.perform(post("/api/auth/register")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(req)))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.id").value("FK-REG-1"))
                .andExpect(jsonPath("$.rolle").value(Rolle.FUEHRUNGSKRAFT.name()))
                .andExpect(jsonPath("$.passwort").doesNotExist())
                .andExpect(jsonPath("$.passwortHash").doesNotExist())
                .andExpect(jsonPath("$.vorgesetzterMitarbeiterId").value(vorgesetzterId));
    }

    @Test
    void register_mitFalschemInviteCode_gibtBadRequest() throws Exception {
        // Arrange: irgend eine einladende FK (nicht zwingend nötig) – Hauptsache: Code ist falsch
        RegisterFuehrungskraftRequest req =
                createValidRequest("FK-REG-2", "frank@example.com", "UNGUELTIGER-CODE");

        mockMvc.perform(post("/api/auth/register")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(req)))
                // IllegalArgumentException aus FuehrungskraftEinladungService → typischerweise 400 Bad Request
                .andExpect(status().isBadRequest());
    }

    @Test
    void register_ohneInviteCode_gibtBadRequest() throws Exception {
        String body = """
                {
                  "id":"FK-REG-3",
                  "vorname":"Otto",
                  "nachname":"Ohne",
                  "email":"otto@example.com",
                  "passwort":"Geheim1234",
                  "bundesland":"NW"
                }
                """;

        mockMvc.perform(post("/api/auth/register")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(body))
                // IllegalArgumentException aus FuehrungskraftEinladungService → typischerweise 400 Bad Request
                .andExpect(status().isBadRequest());
    }

    @Test
    void register_mitZuKurzemPasswort_gibtBadRequest() throws Exception {
        RegisterFuehrungskraftRequest req =
                createValidRequest("FK-REG-4", "karla@example.com", "TEST-INVITE-9999");

        mockMvc.perform(post("/api/auth/register")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(req)))
                .andExpect(status().isBadRequest());
    }

    @Test
    void register_doppelteEmail_gibtConflict() throws Exception {
        // Arrange: zwei Einladungen (ein Code pro Registrierung)
        String vorgesetzterId = "FK-VORG-3";
        String inviteCode1 = createEinladendeFuehrungskraftMitEinladung(vorgesetzterId);
        String inviteCode2 = service.createEinladung(vorgesetzterId).getCode();

        // Erste Registrierung mit Email doppel@example.com
        RegisterFuehrungskraftRequest first =
                createValidRequest("FK-REG-5", "doppel@example.com", inviteCode1);
        mockMvc.perform(post("/api/auth/register")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(first)))
                .andExpect(status().isCreated());

        // Zweite Registrierung mit gleicher Email, aber neuem Invite-Code
        RegisterFuehrungskraftRequest second =
                createValidRequest("FK-REG-6", "doppel@example.com", inviteCode2);
        mockMvc.perform(post("/api/auth/register")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(second)))
                .andExpect(status().isConflict());
    }

    private RegisterFuehrungskraftRequest createValidRequest(String id, String email, String inviteCode) {
        return new RegisterFuehrungskraftRequest(
                id,
                "Vorname-Test",
                "Nachname-Test",
                email,
                "Geheim1234",
                Bundesland.NW,
                inviteCode
        );
    }

    private String createEinladendeFuehrungskraftMitEinladung(String vorgesetzterId) {
        Mitarbeiter fk = new Mitarbeiter();
        fk.setId(vorgesetzterId);
        fk.setVorname("Vorgesetzter");
        fk.setNachname("Test");
        fk.setEmail(vorgesetzterId.toLowerCase() + "@example.com");
        fk.setRolle(Rolle.FUEHRUNGSKRAFT);
        fk.setBundesland(Bundesland.NW);
        fk.setPasswortHash(encoder.encode("Passwort123!"));
        repository.save(fk);

        return service.createEinladung(vorgesetzterId).getCode();
    }
}
