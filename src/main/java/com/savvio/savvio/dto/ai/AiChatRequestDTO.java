package com.savvio.savvio.dto.ai;

import lombok.Data;

import java.util.List;

@Data
public class AiChatRequestDTO {
    private String message;
    private List<AiChatMessageDTO> history;
}
