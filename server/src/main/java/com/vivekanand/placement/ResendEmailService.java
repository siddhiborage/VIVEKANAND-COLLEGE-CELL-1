package com.vivekanand.placement;

import java.util.List;
import java.util.Map;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.MediaType;
import org.springframework.stereotype.Service;
import org.springframework.web.client.RestClient;

@Service
public class ResendEmailService {

    private final RestClient client;
    private final String from;
    private final boolean configured;

    public ResendEmailService(
            RestClient.Builder builder,
            @Value("${resend.api-key:}") String apiKey,
            @Value("${resend.from:}") String from) {
        this.client = builder
                .baseUrl("https://api.resend.com")
                .defaultHeader("Authorization", "Bearer " + apiKey)
                .defaultHeader("User-Agent", "VivekanandPlacementCell/1.0")
                .build();
        this.from = from;
        this.configured = apiKey != null && !apiKey.isBlank();
    }

    private boolean clientConfigured() {
        return configured;
    }

    public void sendPasswordResetLink(String recipient, String resetLink) {
        if (from.isBlank() || !clientConfigured()) {
            throw new IllegalStateException("Resend API key and verified sender are not configured");
        }
        String html = "<div style='font-family:Arial,sans-serif;max-width:560px;margin:auto;padding:24px;color:#1f2937'>"
                + "<h2 style='color:#0b1f3a'>Password reset request</h2>"
                + "<p>We received a request to reset your VIVEKANAND COLLEGE PLACEMENT CELL account password.</p>"
                + "<p><a href='" + escapeHtml(resetLink) + "' style='display:inline-block;background:#1455a0;color:#fff;padding:12px 20px;border-radius:7px;text-decoration:none'>Reset Password</a></p>"
                + "<p>This link expires in 15 minutes and can be used only once.</p>"
                + "<p>If you did not request this change, you can ignore this email. Your password will remain unchanged.</p>"
                + "</div>";

        Map<String, Object> request = Map.of(
                "from", from,
                "to", List.of(recipient),
                "subject", "Reset your Placement Cell password",
                "html", html,
                "text", "Reset your Placement Cell password using this link (valid for 15 minutes): " + resetLink
        );

        client.post()
                .uri("/emails")
                .contentType(MediaType.APPLICATION_JSON)
                .body(request)
                .retrieve()
                .toBodilessEntity();
    }

    private String escapeHtml(String value) {
        return value.replace("&", "&amp;")
                .replace("\"", "&quot;")
                .replace("'", "&#39;")
                .replace("<", "&lt;")
                .replace(">", "&gt;");
    }
}
