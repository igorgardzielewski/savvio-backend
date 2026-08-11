package com.savvio.savvio.service;

import com.google.api.services.gmail.model.Message;
import com.google.api.services.gmail.model.MessagePart;
import com.savvio.savvio.dto.NormalizedEmail;
import lombok.extern.slf4j.Slf4j;
import org.jsoup.Jsoup;
import org.jsoup.nodes.Document;
import org.jsoup.nodes.Element;
import org.jsoup.safety.Safelist;
import org.springframework.stereotype.Service;

import java.nio.charset.StandardCharsets;
import java.util.*;
import java.util.regex.Pattern;

@Slf4j
@Service
public class EmailNormalizer {

    private static final int MAX_BODY_LENGTH = 100_000;

    private static final Pattern BASE64_PATTERN = Pattern.compile("[A-Za-z0-9+/=]{200,}");
    private static final Pattern TRACKING_PIXEL = Pattern.compile("img[^>]*?(width|height)=[\"']?1[\"']?[^>]*?>");
    private static final Pattern CSS_COMMENTS = Pattern.compile("/\\*.*?\\*/", Pattern.DOTALL);

    public NormalizedEmail normalize(Message gmailMessage) {
        if (gmailMessage == null || gmailMessage.getPayload() == null) {
            return NormalizedEmail.builder().build();
        }

        try {
            Map<String, String> headerMap = extractHeaderMap(gmailMessage);
            String body = extractContentAsMarkdown(gmailMessage.getPayload());
            body = intelligentCleanup(body);

            if (body.length() > MAX_BODY_LENGTH) {
                body = smartTruncate(body, MAX_BODY_LENGTH);
            }

            return NormalizedEmail.builder()
                    .subject(headerMap.getOrDefault("Subject", ""))
                    .from(headerMap.getOrDefault("From", ""))
                    .date(headerMap.getOrDefault("Date", ""))
                    .body(body)
                    .build();

        } catch (Exception e) {
            log.error("Normalization error for message {}", gmailMessage.getId(), e);
            return NormalizedEmail.builder().build();
        }
    }

    private String extractContentAsMarkdown(MessagePart payload) {

        String html = findPartByMimeType(payload, "text/html");
        if (html != null && !html.isBlank()) {
            return convertHtmlToMarkdown(html);
        }

        String plain = findPartByMimeType(payload, "text/plain");
        if (plain != null && !plain.isBlank()) {
            return cleanPlainText(plain);
        }

        return "";
    }

    private String convertHtmlToMarkdown(String html) {
        try {
            Document doc = Jsoup.parse(html);

            doc.select("script, style, meta, iframe, noscript, svg").remove();
            doc.select("img[width='1'], img[height='1']").remove();
            doc.select("[style*='display:none'], [style*='visibility:hidden']").remove();

            Safelist safelist = Safelist.relaxed()
                    .addTags("table", "thead", "tbody", "tr", "td", "th")
                    .addAttributes("td", "colspan", "rowspan")
                    .addAttributes("th", "colspan", "rowspan");

            String cleaned = Jsoup.clean(html, safelist);
            Document cleanDoc = Jsoup.parse(cleaned);

            return convertToMarkdown(cleanDoc);

        } catch (Exception e) {
            log.warn("HTML parsing failed, returning raw", e);
            return html;
        }
    }

    private String convertToMarkdown(Document doc) {
        StringBuilder md = new StringBuilder();

        for (Element element : doc.body().children()) {
            processElement(element, md, 0);
        }

        return md.toString().trim();
    }

    private void processElement(Element element, StringBuilder md, int depth) {
        String tag = element.tagName();

        switch (tag) {
            case "h1":
                md.append("\n\n# ").append(element.text()).append("\n");
                break;
            case "h2":
                md.append("\n\n## ").append(element.text()).append("\n");
                break;
            case "h3":
                md.append("\n\n### ").append(element.text()).append("\n");
                break;
            case "p":
                md.append("\n").append(element.text()).append("\n");
                break;
            case "br":
                md.append("\n");
                break;
            case "strong", "b":
                md.append("**").append(element.text()).append("**");
                break;
            case "em", "i":
                md.append("*").append(element.text()).append("*");
                break;
            case "a":
                String href = element.attr("href");
                if (!href.isEmpty() && !href.startsWith("mailto:")) {
                    md.append("[").append(element.text()).append("](").append(href).append(")");
                } else {
                    md.append(element.text());
                }
                break;
            case "ul":
                md.append("\n");
                for (Element li : element.select("li")) {
                    md.append("  ".repeat(depth)).append("- ").append(li.text()).append("\n");
                }
                break;
            case "ol":
                md.append("\n");
                int counter = 1;
                for (Element li : element.select("li")) {
                    md.append("  ".repeat(depth)).append(counter++).append(". ").append(li.text()).append("\n");
                }
                break;
            case "table":
                processTable(element, md);
                break;
            case "div", "span":

                for (Element child : element.children()) {
                    processElement(child, md, depth);
                }
                if (element.children().isEmpty()) {
                    md.append(element.text());
                }
                break;
            default:

                if (!element.text().isEmpty()) {
                    md.append(element.text()).append(" ");
                }
        }
    }

    private void processTable(Element table, StringBuilder md) {
        md.append("\n\n");

        List<Element> rows = table.select("tr");
        if (rows.isEmpty())
            return;

        boolean hasHeader = !table.select("thead").isEmpty() || !rows.get(0).select("th").isEmpty();

        for (int i = 0; i < rows.size(); i++) {
            Element row = rows.get(i);
            List<Element> cells = row.select("td, th");

            if (cells.isEmpty())
                continue;

            md.append("| ");
            for (Element cell : cells) {
                md.append(cell.text().trim()).append(" | ");
            }
            md.append("\n");

            if (i == 0 && hasHeader) {
                md.append("|");
                for (int j = 0; j < cells.size(); j++) {
                    md.append(" --- |");
                }
                md.append("\n");
            }
        }

        md.append("\n");
    }

    private String cleanPlainText(String text) {

        text = text.replaceAll("\n{3,}", "\n\n");

        text = text.replaceAll("[ \\t]+$", "");
        return text.trim();
    }

    private String intelligentCleanup(String text) {

        text = BASE64_PATTERN.matcher(text).replaceAll("[BASE64_DATA]");

        text = CSS_COMMENTS.matcher(text).replaceAll("");

        text = text.replaceAll("[ \\t]+", " ");
        text = text.replaceAll("\n{4,}", "\n\n\n");

        text = text.replace("&nbsp;", " ")
                .replace("&amp;", "&")
                .replace("&lt;", "<")
                .replace("&gt;", ">")
                .replace("&quot;", "\"");

        return text.trim();
    }

    private String smartTruncate(String text, int maxLength) {
        if (text.length() <= maxLength)
            return text;

        int headSize = (int) (maxLength * 0.7);
        int tailSize = (int) (maxLength * 0.3);

        String head = text.substring(0, headSize);
        String tail = text.substring(text.length() - tailSize);

        return head + "\n\n[... TRUNCATED ...]\n\n" + tail;
    }

    private String findPartByMimeType(MessagePart part, String targetMimeType) {
        if (part == null)
            return null;

        if (part.getMimeType() != null && part.getMimeType().toLowerCase().contains(targetMimeType.toLowerCase())) {
            if (part.getBody() != null && part.getBody().getData() != null) {
                return decodeBase64(part.getBody().getData());
            }
        }

        if (part.getParts() != null) {
            for (MessagePart subPart : part.getParts()) {
                String result = findPartByMimeType(subPart, targetMimeType);
                if (result != null && !result.isBlank()) {
                    return result;
                }
            }
        }

        return null;
    }

    private String decodeBase64(String data) {
        try {
            byte[] decoded = Base64.getUrlDecoder().decode(data);
            return new String(decoded, StandardCharsets.UTF_8);
        } catch (Exception e) {
            log.warn("Base64 decode failed", e);
            return "";
        }
    }

    private Map<String, String> extractHeaderMap(Message message) {
        Map<String, String> map = new HashMap<>();
        if (message.getPayload() != null && message.getPayload().getHeaders() != null) {
            message.getPayload().getHeaders().forEach(header -> map.put(header.getName(), header.getValue()));
        }
        return map;
    }
}