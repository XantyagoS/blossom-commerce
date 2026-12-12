package com.blossom.commerce.exception;

import org.springframework.http.HttpStatus;

public class InsufficientStockException extends BusinessException {

    public InsufficientStockException(String productName, int requested, int available) {
        super(HttpStatus.CONFLICT, "Stock insuficiente para '" + productName + "': solicitado "
                + requested + ", disponible " + available);
    }
}
