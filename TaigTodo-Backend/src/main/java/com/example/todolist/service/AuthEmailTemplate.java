package com.example.todolist.service;

import java.util.List;

public final class AuthEmailTemplate {
    private AuthEmailTemplate() {}

    public static String render(
            String title,
            String preheader,
            String greeting,
            String message,
            List<Detail> details,
            String actionLabel,
            String actionUrl,
            String footer) {
        StringBuilder detailRows = new StringBuilder();
        for (Detail detail : details) {
            detailRows.append("<tr><td style=\"padding:10px 12px;color:#64748b;font-size:13px;border-bottom:1px solid #e8ecf4;\">")
                    .append(escape(detail.label()))
                    .append("</td><td style=\"padding:10px 12px;color:#15213b;font-size:14px;font-weight:700;text-align:right;border-bottom:1px solid #e8ecf4;\">")
                    .append(escape(detail.value()))
                    .append("</td></tr>");
        }

        String action = "";
        if (actionLabel != null && actionUrl != null) {
            action = "<table role=\"presentation\" width=\"100%\" cellspacing=\"0\" cellpadding=\"0\"><tr><td style=\"padding:24px 0 12px;\"><table role=\"presentation\" cellspacing=\"0\" cellpadding=\"0\" border=\"0\"><tr><td align=\"center\" bgcolor=\"#545ee8\" style=\"border-radius:10px;mso-padding-alt:13px 22px;\"><a href=\""
                    + escape(actionUrl)
                    + "\" style=\"display:inline-block;padding:13px 22px;color:#ffffff;background:#545ee8;border-radius:10px;text-decoration:none;font-size:14px;font-weight:700;\">"
                    + escape(actionLabel)
                    + "</a></td></tr></table><p style=\"margin:16px 0 0;color:#64748b;font-size:12px;line-height:1.6;\">If the button does not work, copy this link into your browser:<br><a href=\""
                    + escape(actionUrl)
                    + "\" style=\"display:block;max-width:100%;color:#545ee8;word-break:break-all;overflow-wrap:anywhere;\">"
                    + escape(actionUrl)
                    + "</a></p></td></tr></table>";
        }

        return "<!doctype html><html lang=\"en\"><head><meta charset=\"utf-8\"><meta name=\"viewport\" content=\"width=device-width,initial-scale=1\"><title>"
                + escape(title)
                + "</title></head><body style=\"margin:0;padding:0;background:#f2f5fb;font-family:Arial,Helvetica,sans-serif;color:#15213b;\">"
                + "<span style=\"display:none!important;visibility:hidden;opacity:0;height:0;width:0;overflow:hidden;\">"
                + escape(preheader)
                + "</span><table role=\"presentation\" width=\"100%\" cellspacing=\"0\" cellpadding=\"0\" style=\"background:#f2f5fb;padding:36px 12px;\"><tr><td align=\"center\">"
                + "<table role=\"presentation\" width=\"600\" cellspacing=\"0\" cellpadding=\"0\" style=\"width:100%;max-width:600px;background:#ffffff;border:1px solid #e4e9f2;border-radius:18px;overflow:hidden;box-shadow:0 18px 48px rgba(27,43,77,.10);\">"
                + "<tr><td style=\"padding:22px 32px;background:linear-gradient(115deg,#222d67,#5965e9);color:#ffffff;\"><span style=\"font-size:18px;font-weight:800;letter-spacing:.2px;\">TaigTodo</span><span style=\"float:right;padding:6px 10px;border:1px solid rgba(255,255,255,.35);border-radius:999px;color:#eef0ff;font-size:10px;letter-spacing:1px;text-transform:uppercase;\">Account security</span></td></tr>"
                + "<tr><td style=\"padding:34px 32px 30px;\"><p style=\"margin:0 0 8px;color:#5965e9;font-size:12px;font-weight:700;letter-spacing:1px;text-transform:uppercase;\">"
                + escape(preheader)
                + "</p><h1 style=\"margin:0 0 16px;color:#15213b;font-size:26px;line-height:1.25;letter-spacing:-.4px;\">"
                + escape(title)
                + "</h1><p style=\"margin:0 0 10px;color:#24324c;font-size:15px;line-height:1.65;\">"
                + escape(greeting)
                + "</p><p style=\"margin:0;color:#526079;font-size:14px;line-height:1.7;\">"
                + escape(message).replace("\n", "<br>")
                + "</p>"
                + (detailRows.isEmpty() ? "" : "<table role=\"presentation\" width=\"100%\" cellspacing=\"0\" cellpadding=\"0\" style=\"margin-top:20px;background:#f7f8fc;border:1px solid #e8ecf4;border-radius:12px;\">" + detailRows + "</table>")
                + action
                + "<p style=\"margin:22px 0 0;color:#64748b;font-size:12px;line-height:1.65;\">"
                + escape(footer)
                + "</p></td></tr><tr><td style=\"padding:17px 32px;background:#f8f9fc;border-top:1px solid #edf0f5;color:#7b879c;font-size:11px;line-height:1.6;\">This is an automated TaigTodo account message. Please do not reply to this email.</td></tr>"
                + "</table></td></tr></table></body></html>";
    }

    public record Detail(String label, String value) {}

    private static String escape(String value) {
        if (value == null) return "";
        return value.replace("&", "&amp;")
                .replace("<", "&lt;")
                .replace(">", "&gt;")
                .replace("\"", "&quot;")
                .replace("'", "&#39;");
    }
}
