package com.savvio.savvio.dto;

import com.google.api.services.gmail.model.MessagePartHeader;
import lombok.Builder;
import lombok.Data;

import java.util.List;

@Data
@Builder
public class NormalizedEmail {
    private String subject;
    private String from;
    private String date;
    private String body;
    private String snippet;
    private List<MessagePartHeader> headers;
    private int originalLength;
    private int cleanedLength;

    public String toLogString() {
        return String.format("From: %s | Subject: %s | Body: %d->%d chars",
                from, subject, originalLength, cleanedLength);
    }

    public String toGeminiPrompt() {
        StringBuilder sb = new StringBuilder();
        sb.append("FROM: ").append(from != null ? from : "Unknown").append("\n");
        sb.append("SUBJECT: ").append(subject != null ? subject : "No subject").append("\n");
        sb.append("DATE: ").append(date != null ? date : "Unknown").append("\n");
        sb.append("---\n");
        sb.append(body);
        return sb.toString();
    }
}
