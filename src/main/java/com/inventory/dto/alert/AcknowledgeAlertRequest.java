package com.inventory.dto.alert;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class AcknowledgeAlertRequest {

    @NotBlank(message = "Acknowledged by is required")
    @Size(max = 100, message = "Acknowledged by must not exceed 100 characters")
    private String acknowledgedBy;
}
