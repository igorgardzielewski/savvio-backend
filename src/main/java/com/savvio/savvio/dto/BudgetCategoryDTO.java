package com.savvio.savvio.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.LocalDateTime;

@Data
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class BudgetCategoryDTO {
    private Long id;
    private String name;
    private String iconUri;
    private String color;
    private Double allocated;
    private Double spent;
    private LocalDateTime createdAt;
    private LocalDateTime updatedAt;
}

