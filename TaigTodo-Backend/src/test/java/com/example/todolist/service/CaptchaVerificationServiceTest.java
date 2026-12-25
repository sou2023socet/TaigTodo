package com.example.todolist.service;

import org.junit.jupiter.api.Test;

import java.util.regex.Matcher;
import java.util.regex.Pattern;

import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.junit.jupiter.api.Assertions.assertThrows;

class CaptchaVerificationServiceTest {
    private static final Pattern ARITHMETIC_QUESTION = Pattern.compile("(\\d+) ([+-]) (\\d+)");

    @Test
    void generatedQuestionsAcceptTheirDisplayedAnswerAndOnlyOnce() {
        CaptchaVerificationService service = new CaptchaVerificationService("");

        for (int attempt = 0; attempt < 100; attempt++) {
            CaptchaVerificationService.CaptchaChallenge challenge = service.createChallenge();
            Matcher matcher = ARITHMETIC_QUESTION.matcher(challenge.question());
            if (!matcher.matches()) {
                throw new AssertionError("Unexpected CAPTCHA question format");
            }
            long left = Long.parseLong(matcher.group(1));
            long right = Long.parseLong(matcher.group(3));
            long answer = "+".equals(matcher.group(2)) ? left + right : left - right;
            String token = "local:" + challenge.challengeId() + ":" + answer;

            assertDoesNotThrow(() -> service.verify(token));
            assertThrows(IllegalArgumentException.class, () -> service.verify(token));
        }
    }
}
