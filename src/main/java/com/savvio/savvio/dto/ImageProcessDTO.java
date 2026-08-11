package com.savvio.savvio.dto;

import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class ImageProcessDTO {
    @NotNull
    @NotEmpty
    private String base64;

    @NotNull
    @NotEmpty
    private String filename;

    @NotNull
    @NotEmpty
    private String mimeType;
}
