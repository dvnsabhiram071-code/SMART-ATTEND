package com.kishkinda.smartattend.security;

import com.kishkinda.smartattend.exception.AppException;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Component;

import java.security.SecureRandom;
import java.util.ArrayList;
import java.util.List;

@Component
public class TemporaryPasswordGenerator {
    private static final String UPPER = "ABCDEFGHJKLMNPQRSTUVWXYZ";
    private static final String LOWER = "abcdefghijkmnopqrstuvwxyz";
    private static final String DIGITS = "23456789";
    private static final String SPECIAL = "@#$%^&*!-_+=?";
    private static final String ALL = UPPER + LOWER + DIGITS + SPECIAL;
    private static final int TEMP_LENGTH = 14;
    private static final SecureRandom RANDOM = new SecureRandom();

    public String generateTemporaryPassword() {
        List<Character> chars = new ArrayList<>(TEMP_LENGTH);
        // Guarantee uppercase, lowercase, digits, and special characters
        chars.add(randomChar(UPPER));
        chars.add(randomChar(UPPER));
        chars.add(randomChar(LOWER));
        chars.add(randomChar(LOWER));
        chars.add(randomChar(DIGITS));
        chars.add(randomChar(DIGITS));
        chars.add(randomChar(SPECIAL));
        chars.add(randomChar(SPECIAL));

        while (chars.size() < TEMP_LENGTH) {
            chars.add(randomChar(ALL));
        }

        // Fisher-Yates shuffle using SecureRandom
        for (int i = chars.size() - 1; i > 0; i--) {
            int j = RANDOM.nextInt(i + 1);
            Character tmp = chars.get(i);
            chars.set(i, chars.get(j));
            chars.set(j, tmp);
        }

        StringBuilder sb = new StringBuilder(TEMP_LENGTH);
        for (Character c : chars) {
            sb.append(c);
        }
        return sb.toString();
    }

    public void validateNewPasswordStrength(String password, String userCode, String fullName, String mobileNumber) {
        if (password == null || password.length() < 8) {
            throw new AppException(HttpStatus.BAD_REQUEST, "New password must be at least 8 characters long");
        }
        boolean hasUpper = password.chars().anyMatch(Character::isUpperCase);
        boolean hasLower = password.chars().anyMatch(Character::isLowerCase);
        boolean hasDigit = password.chars().anyMatch(Character::isDigit);
        boolean hasSpecial = password.chars().anyMatch(c -> !Character.isLetterOrDigit(c));
        if (!hasUpper || !hasLower || !hasDigit || !hasSpecial) {
            throw new AppException(HttpStatus.BAD_REQUEST,
                    "Password must include uppercase, lowercase, number, and special character");
        }
        String lowerPwd = password.toLowerCase();
        if (userCode != null && !userCode.isBlank() && lowerPwd.equalsIgnoreCase(userCode.trim())) {
            throw new AppException(HttpStatus.BAD_REQUEST, "Password cannot match your Registration ID");
        }
        if (mobileNumber != null && !mobileNumber.isBlank() && lowerPwd.contains(mobileNumber.trim())) {
            throw new AppException(HttpStatus.BAD_REQUEST, "Password cannot contain your mobile number");
        }
        if (fullName != null && fullName.trim().length() >= 4) {
            String firstToken = fullName.trim().split("\\s+")[0].toLowerCase();
            if (firstToken.length() >= 4 && lowerPwd.equals(firstToken)) {
                throw new AppException(HttpStatus.BAD_REQUEST, "Password cannot match your name");
            }
        }
    }

    private char randomChar(String alphabet) {
        return alphabet.charAt(RANDOM.nextInt(alphabet.length()));
    }
}
