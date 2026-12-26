package com.example.todolist.service;

import org.junit.jupiter.api.Test;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

class AuthEmailTemplateTest {
    @Test
    void actionButtonSupportsPaddingAcrossEmailClients() {
        String html = AuthEmailTemplate.render(
                "Reset password",
                "Account security",
                "Hello member,",
                "Choose a new password.",
                List.of(),
                "Reset password",
                "https://app.example.test/reset-password",
                "Ignore this email if you did not request it.");

        assertThat(html)
                .contains("<table role=\"presentation\" width=\"100%\" cellspacing=\"0\" cellpadding=\"0\"><tr><td style=\"padding:24px 0 12px;\">")
                .contains("bgcolor=\"#545ee8\"")
                .contains("mso-padding-alt:13px 22px;")
                .contains("display:inline-block;padding:13px 22px")
                .contains("<a href=\"https://app.example.test/reset-password\"")
                .contains("display:block;max-width:100%;color:#545ee8;word-break:break-all;overflow-wrap:anywhere;");
    }
}
