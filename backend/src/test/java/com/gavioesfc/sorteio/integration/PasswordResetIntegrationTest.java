package com.gavioesfc.sorteio.integration;

import com.gavioesfc.sorteio.repository.CredencialAdminRepository;
import com.gavioesfc.sorteio.service.PasswordResetMailer;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.mock.mockito.MockBean;
import org.springframework.http.MediaType;
import org.springframework.test.annotation.DirtiesContext;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
@DirtiesContext(classMode = DirtiesContext.ClassMode.AFTER_CLASS)
class PasswordResetIntegrationTest {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private CredencialAdminRepository credencialRepository;

    @MockBean
    private PasswordResetMailer mailer;

    private String login(String password) throws Exception {
        return mockMvc.perform(post("/api/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"username\":\"admin\",\"password\":\"" + password + "\"}"))
                .andReturn().getResponse().getStatus() == 200 ? "ok" : "fail";
    }

    @Test
    void fullFlow_requestLinkThenSetNewPasswordWithoutLogin() throws Exception {
        when(mailer.isConfigured()).thenReturn(true);
        when(mailer.getMaskedRecipient()).thenReturn("jl•••@gmail.com");

        // Both endpoints are public (no Authorization header)
        mockMvc.perform(post("/api/auth/esqueci-senha").header("Origin", "http://localhost:5173"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.email").value("jl•••@gmail.com"));

        ArgumentCaptor<String> link = ArgumentCaptor.forClass(String.class);
        verify(mailer).sendResetLink(link.capture(), any());
        assertThat(link.getValue()).startsWith("http://localhost:5173/redefinir-senha?token=");
        String token = link.getValue().substring(link.getValue().indexOf("token=") + 6);

        mockMvc.perform(post("/api/auth/redefinir-senha")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"token\":\"" + token + "\",\"novaSenha\":\"curta\"}"))
                .andExpect(status().isBadRequest());

        mockMvc.perform(post("/api/auth/redefinir-senha")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"token\":\"" + token + "\",\"novaSenha\":\"minha-nova-senha\"}"))
                .andExpect(status().isNoContent());

        assertThat(credencialRepository.count()).isEqualTo(1);
        assertThat(login("minha-nova-senha")).isEqualTo("ok");
        assertThat(login("senha-de-teste")).isEqualTo("fail"); // the old environment password no longer works

        // The link is single-use
        mockMvc.perform(post("/api/auth/redefinir-senha")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"token\":\"" + token + "\",\"novaSenha\":\"outra-senha-forte\"}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.mensagem").value("Link inválido ou expirado. Peça um novo na tela de login."));
    }

    @Test
    void reportsWhenEmailIsNotConfigured() throws Exception {
        when(mailer.isConfigured()).thenReturn(false);

        mockMvc.perform(post("/api/auth/esqueci-senha"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.mensagem").value(org.hamcrest.Matchers.containsString("MAIL_HOST")));
    }
}
