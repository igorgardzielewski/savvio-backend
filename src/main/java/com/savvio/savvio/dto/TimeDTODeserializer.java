package com.savvio.savvio.dto;

import com.fasterxml.jackson.core.JsonParser;
import com.fasterxml.jackson.core.JsonToken;
import com.fasterxml.jackson.databind.DeserializationContext;
import com.fasterxml.jackson.databind.JsonDeserializer;
import com.fasterxml.jackson.databind.JsonNode;

import java.io.IOException;
import java.time.LocalTime;

public class TimeDTODeserializer extends JsonDeserializer<TimeDTO> {

    @Override
    public TimeDTO deserialize(JsonParser p, DeserializationContext ctxt) throws IOException {
        JsonToken token = p.getCurrentToken();

        if (token == JsonToken.VALUE_STRING) {
            String text = p.getText().trim();
            if (text.isEmpty()) return null;
            LocalTime lt = LocalTime.parse(text);
            return new TimeDTO(lt.getHour(), lt.getMinute());
        }

        if (token == JsonToken.START_OBJECT) {
            JsonNode node = p.getCodec().readTree(p);
            int hours = node.has("hours") ? node.get("hours").asInt() : node.path("hour").asInt(0);
            int minutes = node.has("minutes") ? node.get("minutes").asInt() : node.path("minute").asInt(0);
            return new TimeDTO(hours, minutes);
        }

        return null;
    }
}
