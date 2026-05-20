package com.mmr.exception;

public class EinladungUngueltigException extends RuntimeException {
    public EinladungUngueltigException(String code) {
        super("Einladungscode '" + code + "' ist ungueltig.");
    }
}
