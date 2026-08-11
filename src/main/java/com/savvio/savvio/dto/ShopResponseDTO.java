package com.savvio.savvio.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class ShopResponseDTO {
    private Long id;
    private String name;
    private String logoUrl;
    private Long categoryId;
    private String categoryName;
    private String categoryColor;
}

