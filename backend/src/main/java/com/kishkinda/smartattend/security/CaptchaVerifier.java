package com.kishkinda.smartattend.security;

public interface CaptchaVerifier {
    boolean isConfigured();
    String getSiteKey();
    void verifyToken(String captchaToken, String remoteIp);
}
