package com.kishkinda.smartattend.security;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.kishkinda.smartattend.exception.AppException;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.util.StringUtils;

import java.net.InetAddress;
import java.net.URI;
import java.net.URLEncoder;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.time.Duration;

@Service
public class CaptchaVerificationService implements CaptchaVerifier {
    private static final Logger log = LoggerFactory.getLogger(CaptchaVerificationService.class);

    private final String siteKey;
    private final String secretKey;
    private final String verifyUrl;
    private final ObjectMapper objectMapper;
    private final HttpClient httpClient;

    public CaptchaVerificationService(
            @Value("${app.turnstile.site-key:}") String siteKey,
            @Value("${app.turnstile.secret-key:}") String secretKey,
            @Value("${app.turnstile.verify-url:https://challenges.cloudflare.com/turnstile/v0/siteverify}") String verifyUrl,
            ObjectMapper objectMapper) {
        this.siteKey = siteKey != null ? siteKey.trim() : "";
        this.secretKey = secretKey != null ? secretKey.trim() : "";
        this.verifyUrl = verifyUrl;
        this.objectMapper = objectMapper;
        this.httpClient = HttpClient.newBuilder()
                .connectTimeout(Duration.ofSeconds(10))
                .build();
    }

    public boolean isConfigured() {
        return StringUtils.hasText(siteKey) && StringUtils.hasText(secretKey);
    }

    public String getSiteKey() {
        return isConfigured() ? siteKey : "";
    }

    public void verifyToken(String captchaToken, String remoteIp) {
        if (!isConfigured()) {
            throw new AppException(HttpStatus.SERVICE_UNAVAILABLE,
                    "Human verification is temporarily unavailable. Please try again later or contact your administrator.");
        }
        if (!StringUtils.hasText(captchaToken)) {
            throw new AppException(HttpStatus.BAD_REQUEST,
                    "Please complete the \"I'm not a robot\" CAPTCHA verification.");
        }

        try {
            StringBuilder form = new StringBuilder();
            form.append("secret=").append(URLEncoder.encode(secretKey, StandardCharsets.UTF_8));
            form.append("&response=").append(URLEncoder.encode(captchaToken.trim(), StandardCharsets.UTF_8));
            if (isPublicIp(remoteIp)) {
                form.append("&remoteip=").append(URLEncoder.encode(remoteIp.trim(), StandardCharsets.UTF_8));
            }

            HttpRequest req = HttpRequest.newBuilder()
                    .uri(URI.create(verifyUrl))
                    .timeout(Duration.ofSeconds(10))
                    .header("Content-Type", "application/x-www-form-urlencoded")
                    .POST(HttpRequest.BodyPublishers.ofString(form.toString()))
                    .build();

            HttpResponse<String> resp = httpClient.send(req, HttpResponse.BodyHandlers.ofString());
            if (resp.statusCode() < 200 || resp.statusCode() >= 300) {
                log.warn("Turnstile verification HTTP error: status={}", resp.statusCode());
                throw new AppException(HttpStatus.BAD_GATEWAY, "Unable to verify CAPTCHA right now. Please try again.");
            }

            JsonNode root = objectMapper.readTree(resp.body());
            boolean success = root.path("success").asBoolean(false);
            if (!success) {
                String errorCodes = root.path("error-codes").toString();
                log.warn("Turnstile verification rejected token: errors={}", errorCodes);
                if (errorCodes.contains("timeout-or-duplicate")) {
                    throw new AppException(HttpStatus.BAD_REQUEST, "CAPTCHA expired or already used. Please verify again.");
                }
                throw new AppException(HttpStatus.BAD_REQUEST, "CAPTCHA verification failed. Please complete the verification again.");
            }
        } catch (AppException ex) {
            throw ex;
        } catch (Exception ex) {
            log.warn("Turnstile verification exception: {}", ex.getMessage());
            throw new AppException(HttpStatus.BAD_GATEWAY, "CAPTCHA verification service could not be reached.");
        }
    }

    private boolean isPublicIp(String remoteIp) {
        if (!StringUtils.hasText(remoteIp)) {
            return false;
        }
        try {
            InetAddress addr = InetAddress.getByName(remoteIp.trim());
            return !(addr.isAnyLocalAddress() || addr.isLoopbackAddress() || addr.isSiteLocalAddress() || addr.isLinkLocalAddress());
        } catch (Exception ex) {
            return false;
        }
    }
}
