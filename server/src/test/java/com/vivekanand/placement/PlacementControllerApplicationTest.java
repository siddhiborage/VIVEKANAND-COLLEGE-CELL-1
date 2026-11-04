package com.vivekanand.placement;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.contains;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.util.List;
import java.util.Map;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.util.HexFormat;

import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.HttpStatus;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.boot.test.mock.mockito.MockBean;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.web.servlet.MockMvc;

@WebMvcTest(PlacementController.class)
class PlacementControllerApplicationTest {

    @Autowired
    private MockMvc mockMvc;

    @MockBean
    private JdbcTemplate jdbcTemplate;

    @MockBean
    private SmtpEmailService emailService;

    @Test
    void applicationsEndpointReturnsApplicationRows() throws Exception {
        when(jdbcTemplate.queryForList(
                anyString(),
                (Object[]) any()))
                .thenReturn(List.of(Map.of(
                        "id", 1,
                        "studentId", "STU001",
                        "fullName", "Asha Patil",
                        "department", "Computer Science",
                        "companyName", "Infosys",
                        "jobTitle", "Software Engineer",
                        "jobType", "Full Time",
                        "applicationStatus", "Applied",
                        "appliedAt", "2025-07-12"
                )));

        mockMvc.perform(get("/api/applications"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("success"))
                .andExpect(jsonPath("$.applications[0].companyName").value("Infosys"))
                .andExpect(jsonPath("$.applications[0].jobTitle").value("Software Engineer"));
    }

    @Test
    void genericLoginEndpointAuthenticatesStudentAndReturnsId() throws Exception {
        when(jdbcTemplate.queryForList(
                org.mockito.ArgumentMatchers.contains("FROM students"),
                (Object[]) any()))
                .thenReturn(List.of(Map.of(
                        "student_id", 7,
                        "fullName", "Asha Patil",
                        "email", "asha@example.com",
                        "username", "asha",
                        "mobile", "9876543210",
                        "course", "BCA",
                        "department", "Computer Science"
                )));

        mockMvc.perform(post("/api/auth/login")
                        .contentType("application/json")
                        .content("{\"username\":\"asha\",\"password\":\"secret\",\"role\":\"student\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("success"))
                .andExpect(jsonPath("$.role").value("student"))
                .andExpect(jsonPath("$.user.id").value(7))
                .andExpect(jsonPath("$.user.studentId").value("STU007"));
    }

    @Test
    void passwordResetOtpIsEmailedVerifiedAndApplied() throws Exception {
        String email = "asha@example.com";
        when(jdbcTemplate.queryForObject(contains("FROM students"), eq(Integer.class), eq(email)))
                .thenReturn(1);
        when(jdbcTemplate.queryForObject(contains("FROM password_reset_links"), eq(Integer.class),
                eq(email), eq("student")))
                .thenReturn(0);

        ForgotPasswordController controller =
                new ForgotPasswordController(jdbcTemplate, emailService);
        var request = controller.requestReset(Map.of("email", email, "role", "student"));
        assertEquals(HttpStatus.OK, request.getStatusCode());

        ArgumentCaptor<String> otpCaptor = ArgumentCaptor.forClass(String.class);
        verify(emailService).sendPasswordResetOtp(eq(email), otpCaptor.capture(), eq(10));
        String otp = otpCaptor.getValue();
        assertTrue(otp.matches("\\d{6}"));

        List<Map<String, Object>> otpRows = List.of(Map.of(
                "id", 1L,
                "token_hash", sha256(otp),
                "attempts", 0));
        when(jdbcTemplate.queryForList(contains("SELECT id, token_hash, attempts"),
                eq(email), eq("student")))
                .thenReturn(otpRows);
        when(jdbcTemplate.update(contains("UPDATE students SET passwordHash"), any(), eq(email)))
                .thenReturn(1);

        var verification = controller.verifyOtp(Map.of(
                "email", email,
                "role", "student",
                "otp", otp));
        assertEquals(HttpStatus.OK, verification.getStatusCode(), String.valueOf(verification.getBody()));

        String newPassword = "a-strong-password";
        var reset = controller.resetPassword(Map.of(
                "email", email,
                "role", "student",
                "otp", otp,
                "newPassword", newPassword));
        assertEquals(HttpStatus.OK, reset.getStatusCode());

        verify(jdbcTemplate).update(contains("UPDATE students SET passwordHash"),
                eq(sha256(newPassword)), eq(email));
    }

    private String sha256(String value) throws Exception {
        byte[] digest = MessageDigest.getInstance("SHA-256")
                .digest(value.getBytes(StandardCharsets.UTF_8));
        return HexFormat.of().formatHex(digest);
    }
}