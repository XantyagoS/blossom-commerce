package com.blossom.commerce.dto;

import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import java.util.UUID;

public record CheckoutRequest(
        @NotNull(message = "El cartId es obligatorio")
        UUID cartId,

        @NotBlank(message = "El nombre del cliente es obligatorio")
        @Size(max = 120, message = "El nombre no puede superar 120 caracteres")
        String customerName,

        @NotBlank(message = "El email es obligatorio")
        @Email(message = "El email no tiene un formato válido")
        @Size(max = 160, message = "El email no puede superar 160 caracteres")
        String customerEmail,

        @NotBlank(message = "La dirección de envío es obligatoria")
        @Size(max = 300, message = "La dirección no puede superar 300 caracteres")
        String shippingAddress) {
}
