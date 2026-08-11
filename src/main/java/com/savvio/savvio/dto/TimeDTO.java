package com.savvio.savvio.dto;

import com.fasterxml.jackson.databind.annotation.JsonDeserialize;
import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@NoArgsConstructor
@AllArgsConstructor
@JsonDeserialize(using = TimeDTODeserializer.class)
public class TimeDTO {
    private int hours;
    private int minutes;
}
