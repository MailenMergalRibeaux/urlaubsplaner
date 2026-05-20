package com.mmr.exception;

public class EinladungAbgelaufenException extends RuntimeException {
    public EinladungAbgelaufenException(String code) {
        super("Einladungscode '" + code + "' ist abgelaufen.");
    }
}
