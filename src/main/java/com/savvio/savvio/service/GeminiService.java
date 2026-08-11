package com.savvio.savvio.service;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.savvio.savvio.dto.*;
import com.savvio.savvio.dto.ai.AiBlockDTO;
import com.savvio.savvio.dto.ai.AiChatResponseDTO;
import com.savvio.savvio.dto.ai.AiChatMessageDTO;
import com.google.api.services.gmail.model.*;
import com.savvio.savvio.model.SavvioUser;
import com.savvio.savvio.model.Shop;
import com.savvio.savvio.repository.ShopRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import com.google.genai.Client;
import com.google.genai.types.GenerateContentResponse;
import com.google.genai.types.Content;
import com.google.genai.types.Part;
import com.google.genai.types.Blob;
import com.google.genai.types.GenerateContentConfig;
import com.google.genai.types.Schema;

import java.nio.charset.StandardCharsets;
import java.util.Base64;
import java.util.Map;
import java.util.List;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.util.Arrays;
import java.time.LocalDate;
import java.time.LocalTime;
import java.util.stream.Collectors;

@Slf4j
@Service
@RequiredArgsConstructor
public class GeminiService {

        @Value("${gemini.api.key}")
        private String apiKey;
        ObjectMapper mapper = new ObjectMapper();
        private final ShopRepository shopRepository;

        public TransactionResponseDTO extractReceiptStructured(SavvioUser user, ImageProcessDTO dto) {
                if (dto.getBase64() == null)
                        throw new IllegalArgumentException("base64 is required");
                if (dto.getMimeType() == null)
                        throw new IllegalArgumentException("mimeType is required");

                byte[] imgBytes = java.util.Base64.getDecoder().decode(dto.getBase64());

                GeminiReceiptResponseDataDTO analyzedData = analyzeReceiptStructured(imgBytes, dto.getMimeType())
                                .getData();
                Shop shop = findOrMatchShop(analyzedData.getShopName());

                LocalDate date = LocalDate.parse(analyzedData.getDate());
                LocalTime time = LocalTime.parse(analyzedData.getTime());
                Double totalAmount = Double.parseDouble(analyzedData.getAmount());

                java.util.List<ReceiptPositionResponseDTO> receiptPositions = analyzedData.getReceiptPositions()
                                .stream()
                                .map(pos -> ReceiptPositionResponseDTO.builder()
                                                .id(null)
                                                .name(pos.getName())
                                                .quantity(parseDoubleOrDefault(pos.getQuantity(), 1.0))
                                                .unit(pos.getUnit())
                                                .totalItemPrice(parseDoubleOrDefault(pos.getUnitPrice(), 0.0))
                                                .build())
                                .toList();

                return TransactionResponseDTO.builder()
                                .id(null)
                                .amount(totalAmount)
                                .date(date)
                                .time(time)
                                .shop(shop != null ? ShopResponseDTO.builder()
                                                .id(shop.getId())
                                                .name(shop.getName())
                                                .logoUrl(shop.getLogoUrl())
                                                .build() : null)
                                .receiptPositions(receiptPositions)
                                .build();
        }

        private Shop findOrMatchShop(String geminiShopName) {
                if (geminiShopName == null || geminiShopName.isBlank()) {
                        throw new IllegalArgumentException("shop name cant be blank");
                }

                String normalized = geminiShopName.trim();

                List<Shop> exactMatches = shopRepository.findTop5ByNameContainingIgnoreCase(normalized);
                if (!exactMatches.isEmpty()) {
                        return exactMatches.get(0);
                }

                String[] keywords = normalized.split("\\s+");
                for (String keyword : keywords) {
                        if (keyword.length() >= 4) {
                                List<Shop> matches = shopRepository.findTop5ByNameContainingIgnoreCase(keyword);
                                if (!matches.isEmpty()) {
                                        return matches.get(0);
                                }
                        }
                }

                return null;
        }

        public GeminiEmailResponseDTO extractMailData(NormalizedEmail normalizedEmail) {
                try (Client client = Client.builder().apiKey(apiKey).build()) {

                        log.info("Processing email for Gemini extraction: {}", normalizedEmail.getSubject());

                        Schema schema = Schema.builder()
                                        .type("object")
                                        .properties(Map.of(
                                                        "shopName",
                                                        Schema.builder().type("string")
                                                                        .description(
                                                                                        "Nazwa platformy płatniczej lub sklepu (np. Uber Eats, Allegro, Netflix)")
                                                                        .build(),
                                                        "totalAmount",
                                                        Schema.builder().type("string")
                                                                        .description("Łączna kwota brutto (kropka jako separator, np. 49.99)")
                                                                        .build(),
                                                        "currency",
                                                        Schema.builder().type("string")
                                                                        .description("Kod waluty ISO, np. PLN, EUR")
                                                                        .build(),
                                                        "date",
                                                        Schema.builder().type("string")
                                                                        .description("Data transakcji YYYY-MM-DD")
                                                                        .build(),
                                                        "transactionTime",
                                                        Schema.builder().type("string").description(
                                                                        "Godzina w formacie HH:MM (jeśli dostępna)")
                                                                        .build(),
                                                        "transactionId",
                                                        Schema.builder().type("string")
                                                                        .description("Unikalny identyfikator zamówienia lub płatności do deduplikacji")
                                                                        .build(),
                                                        "renewDate",
                                                        Schema.builder().type("string").description(
                                                                        "Data następnej płatności dla subskrypcji w formacie YYYY-MM-DD (jeśli dostępna), jeżeli nie ma to automatycznie za miesiąc od daty maila")
                                                                        .build(),
                                                        "startDate",
                                                        Schema.builder().type("string").description(
                                                                        "Data rozpoczęcia subskrypcji w formacie YYYY-MM-DD (jeśli dostępna), jeżeli nie ma to data otrzymania maila")
                                                                        .build(),
                                                        "isTransaction",
                                                        Schema.builder().type("boolean")
                                                                        .description("True tylko jeśli to potwierdzenie zakończonej płatności/zakupu")
                                                                        .build(),
                                                        "isSubscription",
                                                        Schema.builder().type("boolean")
                                                                        .description("True dla usług cyklicznych (streaming, hosting, karnety)")
                                                                        .build()))
                                        .required(List.of("shopName", "totalAmount", "currency", "date",
                                                        "isTransaction"))
                                        .build();

                        GenerateContentConfig config = GenerateContentConfig.builder()
                                        .responseSchema(schema)
                                        .responseMimeType("application/json")
                                        .build();

                        String prompt = """
                                        Jesteś analitykiem finansowym. Twoim zadaniem jest wyodrębnienie danych o transakcji z treści e-maila.

                                        ZASADY EKSTRAKCJI (Ważne!):

                                        1. PRIORYTET PLATFORMY (Reguła UberEats):
                                           - Jeśli zakup był przez pośrednika/platformę (Uber Eats, Bolt Food, Wolt, Pyszne.pl, Allegro, Amazon, Google Play, Apple App Store), jako 'shopName' wpisz NAZWĘ PLATFORMY, a nie konkretnej restauracji czy sprzedawcy.
                                           - Przykład: "Zamówienie z Pasibus przez Uber Eats" -> shopName: "Uber Eats".
                                           - Przykład: "Zakup od X-Kom przez Allegro" -> shopName: "Allegro".
                                           - Jeśli płatność jest bezpośrednia (np. Lidl, Orlen, bilet PKP), wpisz nazwę sklepu.

                                        2. IDENTYFIKATOR (Deduplikacja):
                                           - Znajdź 'transactionId'. Szukaj numeru zamówienia, numeru operacji lub ID płatności (Order ID, Payment ID).
                                           - Musi to być unikalny ciąg znaków, który pozwoli odróżnić tę transakcję od innych.

                                        3. STATUS TRANSAKCJI:
                                           - isTransaction = true TYLKO dla potwierdzonych zakupów/faktur.
                                           - Ignoruj: "Porzucony koszyk", "Dokończ zamówienie", "Newsletter", "Prośba o ocenę", "Zwrot środków" (chyba że to korekta).
                                           - Jeśli kwota wynosi 0.00 (np. darmowa aplikacja), isTransaction = false, BO TO NIE TRANSAKCJA, EWENTUALNIE ŻE WYKRYJESZ SUBSKRYPCJE.

                                        4. SUBSKRYPCJE:
                                           - Oznacz isSubscription = true dla: Netflix, Spotify, YouTube Premium, Hosting, Operatorzy komórkowi (faktury cykliczne).

                                        DANE WEJŚCIOWE (znormalizowany e-mail):
                                        """;

                        String emailContent = normalizedEmail.toGeminiPrompt();

                        Content content = Content.builder()
                                        .role("user")
                                        .parts(Arrays.asList(
                                                        Part.builder().text(prompt).build(),
                                                        Part.builder().text(emailContent).build()))
                                        .build();

                        GenerateContentResponse response = client.models.generateContent(
                                        "gemini-2.0-flash-lite",
                                        content,
                                        config);

                        String jsonResponse = response.text();
                        log.debug("Gemini RAW JSON: {}", jsonResponse);

                        return mapper.readValue(jsonResponse, GeminiEmailResponseDTO.class);

                } catch (Exception e) {
                        log.error("Gemini extraction failed for subject '{}': {}", normalizedEmail.getSubject(),
                                        e.getMessage());
                        return GeminiEmailResponseDTO.empty();
                }
        }

        private String extractCleanEmailText(MessagePart part) {
                StringBuilder content = new StringBuilder();
                extractPartContentRecursive(part, content);

                String raw = content.toString();

                return raw.replaceAll("<[^>]*>", "").trim();
        }

        private void extractPartContentRecursive(MessagePart part, StringBuilder out) {
                if (part == null)
                        return;

                String mime = part.getMimeType();
                MessagePartBody body = part.getBody();

                if (mime != null && body != null && body.getData() != null) {
                        try {
                                byte[] decodedBytes;
                                try {
                                        decodedBytes = Base64.getUrlDecoder().decode(body.getData());
                                } catch (IllegalArgumentException ex) {
                                        decodedBytes = Base64.getDecoder().decode(body.getData());
                                }

                                String text = new String(decodedBytes, StandardCharsets.UTF_8);

                                if (mime.startsWith("text/plain") || mime.startsWith("text/html")) {
                                        out.append(text).append("\n");
                                }

                        } catch (Exception e) {
                                log.warn("Failed to decode part: {}", e.getMessage());
                        }
                }

                if (part.getParts() != null) {
                        for (MessagePart sub : part.getParts()) {
                                extractPartContentRecursive(sub, out);
                        }
                }
        }

        private Double parseDoubleOrDefault(String value, Double defaultValue) {
                if (value == null || value.isBlank()) {
                        return defaultValue;
                }
                try {
                        return Double.parseDouble(value.replace(",", "."));
                } catch (NumberFormatException e) {
                        return defaultValue;
                }
        }

        public GeminiReceiptResponseDTO analyzeReceiptStructured(byte[] imageBytes, String mimeType) {

                try (Client client = Client.builder().apiKey(apiKey).build()) {
                        Schema receiptPositionSchema = Schema.builder()
                                        .type("object")
                                        .properties(Map.of(
                                                        "name", Schema.builder()
                                                                        .type("string")
                                                                        .description(
                                                                                        "Nazwa produktu, jeżeli nie możesz odczytac dopasuj do prawidłowej istniejącej rzeczy")
                                                                        .build(),

                                                        "unit", Schema.builder()
                                                                        .type("string")
                                                                        .description(
                                                                                        "Jednostka miary (np. KG, SZT, L). Jeśli brak - zgadnij na podstawie kontekstu")
                                                                        .build(),

                                                        "quantity", Schema.builder()
                                                                        .type("string")
                                                                        .description(
                                                                                        "Ilość produktu (pierwsza liczba w równaniu mnożenia). Np. dla '0,5 * 1,99 = 1,00' to jest '0.5'")
                                                                        .build(),

                                                        "unitPrice", Schema.builder()
                                                                        .type("string")
                                                                        .description(
                                                                                        "Cena za JEDNĄ sztukę/kilogram (druga liczba w mnożeniu). Np. dla '0,5 * 1,99 = 1,00' to jest '1.99'. Dla '1 * 5,99 = 5,99' to jest '5.99'")
                                                                        .build(),

                                                        "totalRowPrice", Schema.builder()
                                                                        .type("string")
                                                                        .description(
                                                                                        "Wartość końcowa pozycji (wynik po znaku =). Np. dla '0,5 * 1,99 = 1,00' to jest '1.00'")
                                                                        .build()))
                                        .required(List.of("name", "quantity", "unit", "unitPrice", "totalRowPrice"))
                                        .build();
                        Schema dataSchema = Schema.builder()
                                        .type("object")
                                        .properties(Map.of(
                                                        "shopName",
                                                        Schema.builder().type("string").description("Nazwa sklepu")
                                                                        .build(),
                                                        "date",
                                                        Schema.builder().type("string")
                                                                        .description("Data w formacie YYYY-MM-DD")
                                                                        .build(),
                                                        "time",
                                                        Schema.builder().type("string")
                                                                        .description("Godzina w formacie HH:MM")
                                                                        .build(),
                                                        "amount",
                                                        Schema.builder().type("string").description(
                                                                        "Całkowita kwota jako string z kropką").build(),
                                                        "receiptPositions", Schema.builder()
                                                                        .type("array")
                                                                        .items(receiptPositionSchema)
                                                                        .description("Lista pozycji na paragonie")
                                                                        .build()))
                                        .required(List.of("shopName", "date", "time", "amount", "receiptPositions"))
                                        .build();
                        Schema responseSchema = Schema.builder()
                                        .type("object")
                                        .properties(Map.of(
                                                        "status", Schema.builder()
                                                                        .type("string")
                                                                        .description("SUCCESS jeśli paragon rozpoznany, ERROR jeśli nie")
                                                                        .enum_(List.of("SUCCESS", "ERROR"))
                                                                        .build(),
                                                        "errorMessage", Schema.builder()
                                                                        .type("string")
                                                                        .description(
                                                                                        "NOT_A_RECEIPT jeśli to nie paragon, UNREADABLE jeśli nieczytelny, null jeśli sukces")
                                                                        .nullable(true)
                                                                        .build(),
                                                        "data", dataSchema.toBuilder().nullable(true).build()))
                                        .required(List.of("status"))
                                        .build();

                        GenerateContentConfig config = GenerateContentConfig.builder()
                                        .responseSchema(responseSchema)
                                        .responseMimeType("application/json")
                                        .build();

                        String prompt = """
                                        Przeanalizuj obraz. Twoim zadaniem jest ekstrakcja danych z paragonu fiskalnego.
                                        Zasady parsowania linii produktu (WAŻNE):

                                            1. Typowa linia wygląda tak:  [NAZWA]   [ILOŚĆ] x [CENA_JEDNOSTKOWA] = [SUMA]
                                               Przykład ze zdjęcia: "CEBULA LUZ   0,5 * 1,99 = 1,00"

                                            2. Mapowanie pól:
                                               - quantity: weź "0.5" (liczbę przed znakiem mnożenia)
                                               - unitPrice: weź "1.99" (liczbę środkową, cenę za kg/szt)
                                               - totalRowPrice: weź "1.00" (liczbę po znaku równości)

                                            3. Jeśli linia wygląda tak: "SELER NACIOWY  1 * 5,99 = 5,99"
                                               - quantity: "1"
                                               - unitPrice: "5.99"
                                               - totalRowPrice: "5.99"

                                            4. Quantity nigdy nie będzie w NAZWIE
                                        Zasady krytyczne:
                                        2. JEŚLI OBRAZ NIE JEST PARAGONEM (np. zdjęcie kota, krajobrazu, selfie) -> ustaw "status": "ERROR", "errorMessage": "NOT_A_RECEIPT" i "data": null.
                                        3. JEŚLI OBRAZ JEST NIECZYTELNY (rozmazany, za ciemny) -> ustaw "status": "ERROR", "errorMessage": "UNREADABLE" i "data": null.
                                        4. Jeśli to paragon, ustaw "status": "SUCCESS" i wypełnij "data".
                                        5. Dla liczb używaj KROPKI, nie przecinka.
                                        6. UNIT może być TYLKO jednym z: PIECES, KG, G, L, ML
                                        7. Nie przeliczaj totalItemPrice - do totalItemPrice dokładaj to przez co mnożymy czyli quantity * totalItemPrice nie to co po =, jeżeli jest.
                                        8. - Ignoruj literki podatkowe na końcu linii (np. "C", "A").
                                        """;

                        Content content = Content.builder()
                                        .parts(Arrays.asList(
                                                        Part.builder().text(prompt).build(),
                                                        Part.builder()
                                                                        .inlineData(Blob.builder()
                                                                                        .data(imageBytes)
                                                                                        .mimeType(mimeType)
                                                                                        .build())
                                                                        .build()))
                                        .role("user")
                                        .build();

                        GenerateContentResponse response = client.models.generateContent(
                                        "gemini-2.0-flash-lite",
                                        content,
                                        config);
                        String jsonResponse = response.text();

                        GeminiReceiptResponseDTO responseObj = mapper.readValue(jsonResponse,
                                        GeminiReceiptResponseDTO.class);

                        if ("ERROR".equalsIgnoreCase(responseObj.getStatus())) {
                                throw new RuntimeException(responseObj.getErrorMessage());
                        }

                        normalizeReceiptData(responseObj.getData());
                        return responseObj;

                } catch (Exception e) {
                        throw new RuntimeException("Błąd podczas przetwarzania paragonu: " + e.getMessage(), e);
                }
        }

        private void normalizeReceiptData(GeminiReceiptResponseDataDTO data) {
                if (data == null || data.getReceiptPositions() == null)
                        return;

                for (GeminiReceiptPositionDataDTO p : data.getReceiptPositions()) {
                        String unit = safe(p.getUnit()).toUpperCase();

                        if (unit.contains("KG"))
                                unit = "KG";
                        else if (unit.contains("G"))
                                unit = "G";
                        else if (unit.contains("L") && !unit.contains("ML"))
                                unit = "L";
                        else if (unit.contains("ML"))
                                unit = "ML";
                        else
                                unit = "PIECES";

                        p.setUnit(unit);

                        String qty = safe(p.getQuantity())
                                        .replace(",", ".")
                                        .replace("%", "")
                                        .trim();
                        p.setQuantity(qty.isEmpty() ? "1" : qty);

                        String tip = safe(p.getTotalRowPrice()).replace(",", ".");
                        p.setTotalRowPrice(tip.isEmpty() ? "0" : tip);
                }
        }

        private String safe(String v) {
                return v == null ? "" : v.trim();
        }

        public AiChatResponseDTO generateChatResponse(SavvioUser user, String message,
                        List<com.savvio.savvio.dto.ai.AiChatMessageDTO> history,
                        List<com.savvio.savvio.model.Transaction> transactions,
                        List<com.savvio.savvio.model.Subscription> subscriptions,
                        com.savvio.savvio.model.Budget currentBudget,
                        List<com.savvio.savvio.model.Budget> allBudgets,
                        List<com.savvio.savvio.model.Goal> goals) {

                try (Client client = Client.builder().apiKey(apiKey).build()) {

                        String userContext = buildFullUserContext(user, transactions, subscriptions, currentBudget,
                                        allBudgets, goals);

                        Schema itemSchema = Schema.builder()
                                        .type("object")
                                        .properties(Map.of(
                                                        "label", Schema.builder().type("string").build(),
                                                        "value", Schema.builder().type("number").build(),
                                                        "color", Schema.builder().type("string").nullable(true).build(),
                                                        "icon", Schema.builder().type("string").nullable(true).build(),
                                                        "trend",
                                                        Schema.builder().type("string").nullable(true).build()))
                                        .build();

                        Schema blockDataSchema = Schema.builder()
                                        .type("object")
                                        .properties(Map.of(
                                                        "content",
                                                        Schema.builder().type("string").nullable(true).build(),
                                                        "title", Schema.builder().type("string").nullable(true).build(),
                                                        "items",
                                                        Schema.builder().type("array").items(itemSchema).nullable(true)
                                                                        .build(),
                                                        "accentIndex",
                                                        Schema.builder().type("integer").nullable(true).build(),
                                                        "transactionIds",
                                                        Schema.builder().type("array")
                                                                        .items(Schema.builder().type("integer").build())
                                                                        .nullable(true).build(),
                                                        "categoryIds",
                                                        Schema.builder().type("array")
                                                                        .items(Schema.builder().type("integer").build())
                                                                        .nullable(true).build(),
                                                        "subscriptionIds",
                                                        Schema.builder().type("array")
                                                                        .items(Schema.builder().type("integer").build())
                                                                        .nullable(true).build(),
                                                        "compact",
                                                        Schema.builder().type("boolean").nullable(true).build(),
                                                        "period",
                                                        Schema.builder().type("string").nullable(true).build()))
                                        .build();

                        Schema blockSchema = Schema.builder()
                                        .type("object")
                                        .properties(Map.of(
                                                        "type", Schema.builder()
                                                                        .type("string")
                                                                        .enum_(List.of("text", "column_chart",
                                                                                        "pie_chart", "trend_chart",
                                                                                        "report_card",
                                                                                        "payment_summary",
                                                                                        "budget_category",
                                                                                        "subscription_card"))
                                                                        .build(),
                                                        "data", blockDataSchema))
                                        .required(List.of("type", "data"))
                                        .build();

                        Schema responseSchema = Schema.builder()
                                        .type("object")
                                        .properties(Map.of(
                                                        "blocks", Schema.builder()
                                                                        .type("array")
                                                                        .items(blockSchema)
                                                                        .build()))
                                        .required(List.of("blocks"))
                                        .build();

                        GenerateContentConfig config = GenerateContentConfig.builder()
                                        .responseSchema(responseSchema)
                                        .responseMimeType("application/json")
                                        .build();

                        String systemPrompt = """
                                        You are Savvio AI, a financial assistant. Your goal is to help users track expenses and save money.
                                        ### INPUT DATA
                                        You have access to the following user data:
                                        """
                                        + userContext
                                        + """

                                                        ### OUTPUT FORMAT
                                                        You must respond with a JSON object containing a "blocks" array. DO NOT use markdown, code blocks, or explanations outside the JSON.
                                                        ### BLOCK TYPES
                                                        1. **text** (Conversational response)
                                                           {"type": "text", "data": {"content": "Hello! You spent 500 PLN this week."}}
                                                        2. **column_chart** (Bar chart - YOU must compute values)
                                                           {"type": "column_chart", "data": {"title": "Weekly Spending", "period": "week", "items": [{"label": "Mon", "value": 120}, {"label": "Tue", "value": 80}], "accentIndex": 0}}
                                                           * **CRITICAL PERIOD SELECTION**:
                                                             - Use `"period": "week"` + days (Mon-Sun) ONLY for: "ten tydzień", "this week", "ostatnie 7 dni"
                                                             - Use `"period": "year"` + months (Sty-Gru) for: "rok", "year", "miesiące", "months", "roczne", "ostatni rok", "12 miesięcy", ANY request spanning more than 1 week
                                                           * If user asks about "ostatni rok", "wydatki roczne", "monthly spending" → ALWAYS use `"period": "year"` with items like [{"label": "Sty", "value": X}, {"label": "Lut", "value": Y}, ...]
                                                        3. **pie_chart** (Category distribution - YOU must compute values)
                                                           {"type": "pie_chart", "data": {"title": "By Category", "items": [{"label": "Food", "value": 300, "color": "#f87171"}]}}
                                                           * Colors: #f87171 (Food), #6b5aed (Transport), #22c55e (Bills), #f59e0b (Shopping)
                                                        4. **trend_chart** (Line chart - YOU must compute values)
                                                           {"type": "trend_chart", "data": {"title": "Monthly Trend", "items": [{"label": "Jan", "value": 2000}, {"label": "Feb", "value": 1500}]}}
                                                        5. **report_card** (Summary metrics - YOU must compute values)
                                                           {"type": "report_card", "data": {"title": "October Summary", "items": [{"label": "Spent", "value": "2400 zł", "icon": "creditcard.fill", "trend": "up"}]}}
                                                           * Trends: "up", "down", "neutral".
                                                        6. **payment_summary** (Specific transaction list - pass IDs only)
                                                           {"type": "payment_summary", "data": {"title": "Recent Food Orders", "transactionIds": [101, 102]}}
                                                        7. **budget_category** (Specific budget categories - pass IDs only)
                                                           {"type": "budget_category", "data": {"title": "Overspent Categories", "categoryIds": [5, 8], "compact": true}}
                                                        8. **subscription_card** (Specific subscriptions - pass IDs only)
                                                           {"type": "subscription_card", "data": {"title": "Upcoming Renewals", "subscriptionIds": [12, 14], "compact": true}}
                                                        ### RULES
                                                        - Always start with a `text` block.
                                                        - U can send only one type of each block in one response.
                                                        - For charts (`column_chart`, `pie_chart`, `trend_chart`, `report_card`), **YOU** must calculate the sums and aggregations from the `INPUT DATA` and populate the `items` array. The frontend DOES NOT calculate these.
                                                        - **IMPORTANT**: If the user asks for a chart/expenses, ALWAYS generate the chart, even if there is only data for ONE day or ONE transaction. Show 0 for other days.
                                                        - For reference cards (`payment_summary`, `budget_category`, `subscription_card`), return the raw database IDs in `transactionIds`, `categoryIds`, or `subscriptionIds`.
                                                        - Currency: PLN (zł).
                                                        - Language: USER LANGUAGE.
                                                        """;

                        List<Content> contents = new java.util.ArrayList<>();

                        contents.add(Content.builder()
                                        .role("user")
                                        .parts(List.of(Part.builder().text(systemPrompt).build()))
                                        .build());

                        if (history != null && !history.isEmpty()) {
                                for (var msg : history) {
                                        contents.add(Content.builder()
                                                        .role(msg.getRole().equals("user") ? "user" : "model")
                                                        .parts(List.of(Part.builder().text(msg.getContent()).build()))
                                                        .build());
                                }
                        }

                        contents.add(Content.builder()
                                        .role("user")
                                        .parts(List.of(Part.builder().text(message).build()))
                                        .build());

                        GenerateContentResponse response = client.models.generateContent(
                                        "gemini-2.0-flash-lite",
                                        contents,
                                        config);

                        String jsonResponse = response.text();

                        return parseAiChatResponse(jsonResponse, transactions);

                } catch (Exception e) {
                        return AiChatResponseDTO.builder()
                                        .blocks(List.of(AiBlockDTO.builder()
                                                        .type("error")
                                                        .data(Map.of("message",
                                                                        "Przepraszam, wystąpił błąd. Spróbuj ponownie."))
                                                        .build()))
                                        .build();
                }
        }

        private String buildFullUserContext(SavvioUser user,
                        List<com.savvio.savvio.model.Transaction> transactions,
                        List<com.savvio.savvio.model.Subscription> subscriptions,
                        com.savvio.savvio.model.Budget currentBudget,
                        List<com.savvio.savvio.model.Budget> allBudgets,
                        List<com.savvio.savvio.model.Goal> goals) {

                StringBuilder ctx = new StringBuilder();

                ctx.append("Użytkownik: ").append(user.getFirstName());
                if (user.getDateOfBirth() != null) {
                        ctx.append(", Data urodzenia: ").append(user.getDateOfBirth());
                }
                ctx.append("\n");

                if (currentBudget != null) {
                        ctx.append("\n=== AKTUALNY BUDŻET ===\n");
                        ctx.append("ID: ").append(currentBudget.getId())
                                        .append(", limit: ").append(currentBudget.getBudgetLimit()).append(" zł")
                                        .append(", wydano: ")
                                        .append(currentBudget.getSpent() != null ? currentBudget.getSpent() : 0)
                                        .append(" zł")
                                        .append(", okres: ").append(currentBudget.getDateStart()).append(" - ")
                                        .append(currentBudget.getDateEnd())
                                        .append("\n");

                        if (currentBudget.getBudgetCategories() != null
                                        && !currentBudget.getBudgetCategories().isEmpty()) {
                                ctx.append("Kategorie budżetowe:\n");
                                for (var bc : currentBudget.getBudgetCategories()) {
                                        ctx.append("- ID: ").append(bc.getId())
                                                        .append(", ").append(bc.getName())
                                                        .append(": ").append(bc.getSpent()).append(" / ")
                                                        .append(bc.getAllocated()).append(" zł\n");
                                }
                        }
                }

                if (allBudgets != null && !allBudgets.isEmpty()) {
                        ctx.append("\n=== HISTORIA BUDŻETÓW ===\n");
                        for (var b : allBudgets) {
                                ctx.append("- ID:").append(b.getId())
                                                .append(", ").append(b.getDateStart()).append("-")
                                                .append(b.getDateEnd())
                                                .append(", limit: ").append(b.getBudgetLimit()).append(" zł")
                                                .append(", wydano: ").append(b.getSpent() != null ? b.getSpent() : 0)
                                                .append(" zł")
                                                .append("\n");
                        }
                }

                if (goals != null && !goals.isEmpty()) {
                        ctx.append("\n=== CELE OSZCZĘDNOŚCIOWE (").append(goals.size()).append(") ===\n");
                        for (var g : goals) {
                                double progress = g.getAmount() != null && g.getAmount() > 0
                                                ? (g.getCurrentAmount() != null ? g.getCurrentAmount() : 0)
                                                                / g.getAmount() * 100
                                                : 0;
                                ctx.append("- ID:").append(g.getId())
                                                .append(", ").append(g.getName())
                                                .append(", cel: ").append(g.getAmount()).append(" zł")
                                                .append(", zebrano: ")
                                                .append(g.getCurrentAmount() != null ? g.getCurrentAmount() : 0)
                                                .append(" zł")
                                                .append(" (").append(String.format("%.1f", progress)).append("%)");
                                if (g.getEndDate() != null) {
                                        ctx.append(", termin: ").append(g.getEndDate().toLocalDate());
                                }
                                ctx.append("\n");
                        }
                }

                if (transactions != null && !transactions.isEmpty()) {
                        ctx.append("\n=== WSZYSTKIE TRANSAKCJE (").append(transactions.size()).append(") ===\n");
                        for (var t : transactions) {
                                ctx.append("- ID:").append(t.getId())
                                                .append(", ").append(t.getTransactionDate())
                                                .append(", ").append(t.getAmount()).append(" zł");
                                if (t.getShop() != null) {
                                        ctx.append(", sklep: ").append(t.getShop().getName());
                                        if (t.getShop().getCategory() != null) {
                                                ctx.append(" (").append(t.getShop().getCategory().getName())
                                                                .append(")");
                                        }
                                }
                                if (t.getBudgetCategory() != null) {
                                        ctx.append(", kategoria: ").append(t.getBudgetCategory().getName());
                                }
                                if (t.getType() != null) {
                                        ctx.append(", typ: ").append(t.getType());
                                }
                                if (t.getReceiptPositions() != null && !t.getReceiptPositions().isEmpty()) {
                                        ctx.append("\n    Paragon: ");
                                        for (int i = 0; i < t.getReceiptPositions().size(); i++) {
                                                var rp = t.getReceiptPositions().get(i);
                                                ctx.append(rp.getName()).append(" (")
                                                                .append(rp.getQuantity()).append(" ")
                                                                .append(rp.getUnit() != null ? rp.getUnit() : "")
                                                                .append(") ")
                                                                .append(rp.getTotalItemPrice()).append(" zł");
                                                if (i < t.getReceiptPositions().size() - 1)
                                                        ctx.append(", ");
                                        }
                                }
                                ctx.append("\n");
                        }
                }

                if (subscriptions != null && !subscriptions.isEmpty()) {
                        ctx.append("\n=== SUBSKRYPCJE (").append(subscriptions.size()).append(") ===\n");
                        for (var s : subscriptions) {
                                ctx.append("- ID:").append(s.getId())
                                                .append(", ").append(s.getShop() != null ? s.getShop().getName() : "?")
                                                .append(", ").append(s.getPrice()).append(" zł")
                                                .append(", okres: ").append(s.getPeriod())
                                                .append(", następna płatność: ").append(s.getPaymentDate())
                                                .append("\n");
                        }
                }

                return ctx.toString();
        }

        private AiChatResponseDTO parseAiChatResponse(String json,
                        List<com.savvio.savvio.model.Transaction> transactions) throws Exception {
                com.fasterxml.jackson.databind.JsonNode root = mapper.readTree(json);
                com.fasterxml.jackson.databind.JsonNode blocksNode = root.get("blocks");

                List<AiBlockDTO> blocks = new java.util.ArrayList<>();

                if (blocksNode != null && blocksNode.isArray()) {
                        for (var blockNode : blocksNode) {
                                String type = blockNode.get("type").asText();
                                Map<String, Object> data = mapper.convertValue(
                                                blockNode.get("data"),
                                                new com.fasterxml.jackson.core.type.TypeReference<Map<String, Object>>() {
                                                });

                                if (isChartType(type)) {
                                        data = computeChartItems(type, data, transactions);
                                }

                                blocks.add(AiBlockDTO.builder().type(type).data(data).build());
                        }
                }

                return AiChatResponseDTO.builder().blocks(blocks).build();
        }

        private boolean isChartType(String type) {
                return "column_chart".equals(type) || "pie_chart".equals(type) ||
                                "trend_chart".equals(type) || "report_card".equals(type);
        }

        private Map<String, Object> computeChartItems(String type, Map<String, Object> data,
                        List<com.savvio.savvio.model.Transaction> transactions) {

                Map<String, Object> result = new java.util.HashMap<>(data);
                result.remove("transactionIds");

                @SuppressWarnings("unchecked")
                List<Integer> transactionIds = (List<Integer>) data.get("transactionIds");

                List<com.savvio.savvio.model.Transaction> relevantTransactions;
                if (transactionIds != null && !transactionIds.isEmpty()) {
                        java.util.Set<Long> idSet = transactionIds.stream()
                                        .map(Integer::longValue)
                                        .collect(java.util.stream.Collectors.toSet());
                        relevantTransactions = transactions.stream()
                                        .filter(t -> idSet.contains(t.getId()))
                                        .toList();
                } else {
                        relevantTransactions = transactions;
                }

                List<Map<String, Object>> items;

                switch (type) {
                        case "column_chart" -> {
                                String period = (String) data.getOrDefault("period", "week");
                                String title = (String) data.getOrDefault("title", "");
                                String titleLower = title != null ? title.toLowerCase() : "";
                                boolean isYearlyRequest = "year".equalsIgnoreCase(period) ||
                                                titleLower.contains("roczn") ||
                                                titleLower.contains("roku") ||
                                                titleLower.contains("rok") ||
                                                titleLower.contains("year") ||
                                                titleLower.contains("month") ||
                                                titleLower.contains("miesięc") ||
                                                titleLower.contains("miesiąc") ||
                                                titleLower.contains("lat") ||
                                                titleLower.contains("12") ||
                                                titleLower.contains("ostatni");

                                if (isYearlyRequest) {
                                        items = computeMonthlyItems(relevantTransactions);
                                } else {
                                        items = computeWeeklyItems(relevantTransactions);
                                }
                        }
                        case "pie_chart" -> items = computeCategoryItems(relevantTransactions);
                        case "trend_chart" -> items = computeMonthlyItems(relevantTransactions);
                        case "report_card" -> items = computeReportItems(relevantTransactions);
                        default -> items = List.of();
                }

                result.put("items", items);

                if ("column_chart".equals(type) && !items.isEmpty()) {
                        int maxIndex = 0;
                        double maxValue = 0;
                        for (int i = 0; i < items.size(); i++) {
                                Object val = items.get(i).get("value");
                                double v = val instanceof Number ? ((Number) val).doubleValue() : 0;
                                if (v > maxValue) {
                                        maxValue = v;
                                        maxIndex = i;
                                }
                        }
                        result.put("accentIndex", maxIndex);
                }

                return result;
        }

        private List<Map<String, Object>> computeWeeklyItems(List<com.savvio.savvio.model.Transaction> transactions) {
                String[] dayLabels = { "Pon", "Wt", "Śr", "Czw", "Pt", "Sob", "Nd" };
                double[] sums = new double[7];

                for (var t : transactions) {
                        if (t.getTransactionDate() != null) {
                                int dayOfWeek = t.getTransactionDate().getDayOfWeek().getValue() - 1;
                                sums[dayOfWeek] += t.getAmount();
                        }
                }

                List<Map<String, Object>> items = new java.util.ArrayList<>();
                for (int i = 0; i < 7; i++) {
                        items.add(Map.of("label", dayLabels[i], "value", Math.round(sums[i] * 100.0) / 100.0));
                }
                return items;
        }

        private List<Map<String, Object>> computeCategoryItems(List<com.savvio.savvio.model.Transaction> transactions) {
                String[] colors = { "#f87171", "#6b5aed", "#22c55e", "#f59e0b", "#3b82f6", "#ec4899", "#14b8a6" };
                Map<String, Double> categoryMap = new java.util.LinkedHashMap<>();

                for (var t : transactions) {
                        String category = "Inne";
                        if (t.getShop() != null && t.getShop().getCategory() != null) {
                                category = t.getShop().getCategory().getName();
                        } else if (t.getBudgetCategory() != null) {
                                category = t.getBudgetCategory().getName();
                        }
                        categoryMap.merge(category, t.getAmount(), Double::sum);
                }

                List<Map<String, Object>> items = new java.util.ArrayList<>();
                int colorIndex = 0;
                for (var entry : categoryMap.entrySet()) {
                        items.add(Map.of(
                                        "label", entry.getKey(),
                                        "value", Math.round(entry.getValue() * 100.0) / 100.0,
                                        "color", colors[colorIndex % colors.length]));
                        colorIndex++;
                }
                return items;
        }

        private List<Map<String, Object>> computeMonthlyItems(List<com.savvio.savvio.model.Transaction> transactions) {
                String[] monthLabels = { "Sty", "Lut", "Mar", "Kwi", "Maj", "Cze", "Lip", "Sie", "Wrz", "Paź", "Lis",
                                "Gru" };
                Map<Integer, Double> monthMap = new java.util.TreeMap<>();

                for (var t : transactions) {
                        if (t.getTransactionDate() != null) {
                                int month = t.getTransactionDate().getMonthValue();
                                monthMap.merge(month, t.getAmount(), Double::sum);
                        }
                }

                List<Map<String, Object>> items = new java.util.ArrayList<>();
                for (var entry : monthMap.entrySet()) {
                        items.add(Map.of(
                                        "label", monthLabels[entry.getKey() - 1],
                                        "value", Math.round(entry.getValue() * 100.0) / 100.0));
                }
                return items;
        }

        private List<Map<String, Object>> computeReportItems(List<com.savvio.savvio.model.Transaction> transactions) {
                double totalSpent = transactions.stream().mapToDouble(t -> t.getAmount()).sum();

                return List.of(
                                Map.of("label", "Wydano", "value", String.format("%.2f zł", totalSpent),
                                                "icon", "creditcard.fill", "trend", "neutral"));
        }

        public List<String> generateReportTips(String reportDataSummary) {
                try (Client client = Client.builder().apiKey(apiKey).build()) {

                        Schema responseSchema = Schema.builder()
                                        .type("object")
                                        .properties(Map.of(
                                                        "tips", Schema.builder()
                                                                        .type("array")
                                                                        .items(Schema.builder().type("string").build())
                                                                        .build()))
                                        .required(List.of("tips"))
                                        .build();

                        GenerateContentConfig config = GenerateContentConfig.builder()
                                        .responseSchema(responseSchema)
                                        .responseMimeType("application/json")
                                        .build();

                        String prompt = """
                                        You are a smart financial advisor. Based on the report data below, generate exactly 4 short, actionable tips (1-2 sentences each).
                                        Each tip should be specific to the data provided. Write in the same language as the data. You should avoid saying about reviewing or analyzing it by user. Give proper tips for user.

                                        Return a JSON object with a "tips" array of exactly 4 strings in this order:
                                        1. Tip for the overall budget summary (spending vs limit)
                                        2. Tip for the category breakdown (which categories are over/under budget)
                                        3. Tip for daily spending patterns (peaks, trends)
                                        4. Tip for savings goals progress

                                        REPORT DATA:
                                        """
                                        + reportDataSummary;

                        Content content = Content.builder()
                                        .role("user")
                                        .parts(List.of(Part.builder().text(prompt).build()))
                                        .build();

                        GenerateContentResponse response = client.models.generateContent(
                                        "gemini-2.0-flash-lite",
                                        content,
                                        config);

                        String jsonResponse = response.text();
                        com.fasterxml.jackson.databind.JsonNode root = mapper.readTree(jsonResponse);
                        com.fasterxml.jackson.databind.JsonNode tipsNode = root.get("tips");

                        if (tipsNode != null && tipsNode.isArray() && tipsNode.size() >= 4) {
                                return List.of(
                                                tipsNode.get(0).asText(),
                                                tipsNode.get(1).asText(),
                                                tipsNode.get(2).asText(),
                                                tipsNode.get(3).asText());
                        }

                        return List.of("", "", "", "");

                } catch (Exception e) {
                        log.error("Failed to generate report tips: {}", e.getMessage());
                        return List.of("", "", "", "");
                }
        }

}
