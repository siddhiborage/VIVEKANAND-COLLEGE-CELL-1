package com.vivekanand.placement;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.SecureRandom;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/auth")
public class ForgotPasswordController {

    private static final Logger log = LoggerFactory.getLogger(ForgotPasswordController.class);
    private static final SecureRandom RANDOM = new SecureRandom();
    private static final int OTP_EXPIRY_MINUTES = 10;
    private static final int MAX_REQUESTS_PER_15_MINUTES = 3;
    private static final int MAX_OTP_ATTEMPTS = 5;

    private final JdbcTemplate db;
    private final SmtpEmailService emailService;

    public ForgotPasswordController(
            JdbcTemplate db,
            SmtpEmailService emailService) {
        this.db = db;
        this.emailService = emailService;
    }

    @PostMapping("/forgot-password")
    public ResponseEntity<Map<String, Object>> requestReset(@RequestBody Map<String, Object> body) {
        String email = value(body, "email").toLowerCase(Locale.ROOT);
        String role = normalizeRole(value(body, "role"));
        String generic = "If an account exists for these details, a password reset OTP has been sent.";

        if (email.isBlank() || !email.matches("^[A-Za-z0-9.!#$%&'*+/=?^_`{|}~-]+@[A-Za-z0-9.-]+\\.[A-Za-z]{2,}$") || role == null) {
            return result(HttpStatus.OK, generic, true);
        }

        try {
            if (countAccounts(role, email) == 0) return result(HttpStatus.OK, generic, true);

            Integer recent = db.queryForObject(
                    "SELECT COUNT(*) FROM password_reset_links WHERE email = ? AND role = ? " +
                    "AND created_at >= DATE_SUB(UTC_TIMESTAMP(), INTERVAL 15 MINUTE)",
                    Integer.class, email, role);
            if (recent != null && recent >= MAX_REQUESTS_PER_15_MINUTES) {
                return result(HttpStatus.OK, generic, true);
            }

            db.update("UPDATE password_reset_links SET used = 1 WHERE email = ? AND role = ? AND used = 0",
                    email, role);

            String otp = String.format(Locale.ROOT, "%06d", RANDOM.nextInt(1_000_000));
            String otpHash = sha256(otp);
            db.update("INSERT INTO password_reset_links " +
                    "(email, role, token_hash, expires_at, used, attempts, created_at) " +
                    "VALUES (?, ?, ?, DATE_ADD(UTC_TIMESTAMP(), INTERVAL ? MINUTE), 0, 0, UTC_TIMESTAMP())",
                    email, role, otpHash, OTP_EXPIRY_MINUTES);

            try {
                emailService.sendPasswordResetOtp(email, otp, OTP_EXPIRY_MINUTES);
            } catch (Exception mailError) {
                db.update("UPDATE password_reset_links SET used = 1 WHERE email = ? AND role = ? AND token_hash = ?",
                        email, role, otpHash);
                log.error("Password reset OTP email could not be sent", mailError);
                return result(HttpStatus.SERVICE_UNAVAILABLE,
                        "We could not send the password reset OTP right now. Please check the SMTP configuration and try again.", false);
            }
            return result(HttpStatus.OK, generic, true);
        } catch (Exception ex) {
            log.error("Password reset request failed", ex);
            return result(HttpStatus.INTERNAL_SERVER_ERROR, "Password reset request failed. Please try again later.", false);
        }
    }

    @PostMapping("/verify-otp")
    @Transactional
    public ResponseEntity<Map<String, Object>> verifyOtp(@RequestBody Map<String, Object> body) {
        String email = value(body, "email").toLowerCase(Locale.ROOT);
        String role = normalizeRole(value(body, "role"));
        String otp = value(body, "otp");

        if (email.isBlank() || role == null || !otp.matches("\\d{6}")) {
            return result(HttpStatus.BAD_REQUEST, "Enter the 6-digit OTP sent to your email.", false);
        }

        try {
            List<Map<String, Object>> rows = db.queryForList(
                    "SELECT id, token_hash, attempts FROM password_reset_links " +
                    "WHERE email = ? AND role = ? AND used = 0 AND expires_at > UTC_TIMESTAMP() " +
                    "ORDER BY id DESC LIMIT 1 FOR UPDATE",
                    email, role);
            if (rows.isEmpty()) {
                return invalidOtp();
            }

            Map<String, Object> reset = rows.get(0);
            long resetId = ((Number) reset.get("id")).longValue();
            if (!matchesOtp(otp, reset)) {
                recordFailedOtpAttempt(resetId, reset);
                return invalidOtp();
            }

            return result(HttpStatus.OK, "OTP verified. You can now set your new password.", true);
        } catch (Exception ex) {
            log.error("Password reset OTP verification failed", ex);
            return result(HttpStatus.INTERNAL_SERVER_ERROR, "OTP could not be verified. Please try again later.", false);
        }
    }

    @PostMapping("/reset-password")
    @Transactional
    public ResponseEntity<Map<String, Object>> resetPassword(@RequestBody Map<String, Object> body) {
        String email = value(body, "email").toLowerCase(Locale.ROOT);
        String role = normalizeRole(value(body, "role"));
        String token = value(body, "otp");
        if (token.isBlank()) {
            token = value(body, "token");
        }
        String newPassword = value(body, "newPassword");

        if (email.isBlank() || role == null
                || !(token.matches("\\d{6}") || (token.length() >= 32 && token.length() <= 128))) {
            return result(HttpStatus.BAD_REQUEST, "This password reset OTP is invalid or expired. Request a new OTP.", false);
        }
        if (newPassword.length() < 12 || newPassword.length() > 64) {
            return result(HttpStatus.BAD_REQUEST, "Your new password must contain 12 to 64 characters.", false);
        }

        try {
            List<Map<String, Object>> rows = db.queryForList(
                    "SELECT id, token_hash, attempts FROM password_reset_links " +
                    "WHERE email = ? AND role = ? AND used = 0 AND expires_at > UTC_TIMESTAMP() " +
                    "ORDER BY id DESC LIMIT 1 FOR UPDATE",
                    email, role);
            if (rows.isEmpty()) {
                return invalidOtp();
            }

            Map<String, Object> reset = rows.get(0);
            long resetId = ((Number) reset.get("id")).longValue();
            if (!matchesOtp(token, reset)) {
                recordFailedOtpAttempt(resetId, reset);
                return invalidOtp();
            }

            String newHash = sha256(newPassword);
            int updated = updateAccountPassword(role, email, newHash);
            if (updated != 1) {
                return invalidOtp();
            }

            db.update("UPDATE password_reset_links SET used = 1 WHERE id = ?", resetId);
            db.update("UPDATE password_reset_links SET used = 1 WHERE email = ? AND role = ? AND used = 0", email, role);
            return result(HttpStatus.OK, "Password reset successfully. You can now sign in using your new password.", true);
        } catch (Exception ex) {
            log.error("Password reset failed", ex);
            return result(HttpStatus.INTERNAL_SERVER_ERROR, "Password could not be reset. Please try again later.", false);
        }
    }

    private int countAccounts(String role, String email) {
        String sql = switch (role) {
            case "student" -> "SELECT COUNT(*) FROM students WHERE LOWER(email) = ?";
            case "admin" -> "SELECT COUNT(*) FROM admins WHERE LOWER(email) = ?";
            case "hr" -> "SELECT COUNT(*) FROM hr WHERE LOWER(email) = ?";
            default -> throw new IllegalArgumentException("Unsupported account role");
        };
        Integer count = db.queryForObject(sql, Integer.class, email);
        return count == null ? 0 : count;
    }

    private boolean matchesOtp(String otp, Map<String, Object> reset) {
        String expectedHash = Objects.toString(reset.get("token_hash"), "");
        byte[] suppliedHash = sha256(otp).getBytes(StandardCharsets.US_ASCII);
        return MessageDigest.isEqual(suppliedHash, expectedHash.getBytes(StandardCharsets.US_ASCII));
    }

    private void recordFailedOtpAttempt(long resetId, Map<String, Object> reset) {
        int attempts = ((Number) reset.get("attempts")).intValue() + 1;
        db.update("UPDATE password_reset_links SET attempts = ?, used = ? WHERE id = ?",
                attempts, attempts >= MAX_OTP_ATTEMPTS, resetId);
    }

    private ResponseEntity<Map<String, Object>> invalidOtp() {
        return result(HttpStatus.BAD_REQUEST, "This password reset OTP is invalid or expired. Request a new OTP.", false);
    }

    private int updateAccountPassword(String role, String email, String hash) {
        String sql = switch (role) {
            case "student" -> "UPDATE students SET passwordHash = ? WHERE LOWER(email) = ?";
            case "admin" -> "UPDATE admins SET passwordHash = ? WHERE LOWER(email) = ?";
            case "hr" -> "UPDATE hr SET passwordHash = ? WHERE LOWER(email) = ?";
            default -> throw new IllegalArgumentException("Unsupported account role");
        };
        return db.update(sql, hash, email);
    }

    private String normalizeRole(String role) {
        return switch (role.toLowerCase(Locale.ROOT)) {
            case "student" -> "student";
            case "admin" -> "admin";
            case "company", "hr" -> "hr";
            default -> null;
        };
    }

    private String value(Map<String, Object> body, String key) {
        return Objects.toString(body.get(key), "").trim();
    }

    private String sha256(String input) {
        try {
            byte[] hash = MessageDigest.getInstance("SHA-256").digest(input.getBytes(StandardCharsets.UTF_8));
            StringBuilder out = new StringBuilder();
            for (byte b : hash) out.append(String.format("%02x", b));
            return out.toString();
        } catch (Exception ex) {
            throw new IllegalStateException("Token hashing failed", ex);
        }
    }

    private ResponseEntity<Map<String, Object>> result(HttpStatus status, String message, boolean success) {
        Map<String, Object> payload = new HashMap<>();
        payload.put("status", success ? "success" : "error");
        payload.put("message", message);
        return ResponseEntity.status(status).body(payload);
    }
}
