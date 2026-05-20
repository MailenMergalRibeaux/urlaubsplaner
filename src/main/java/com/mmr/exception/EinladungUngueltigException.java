package com.mmr.exception;


import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.ResponseStatus;

@ResponseStatus(HttpStatus.BAD_REQUEST)
public class EinladungUngueltigException extends RuntimeException {
    public EinladungUngueltigException(String code) {
        super("Einladungscode '" + code + "' ist ungueltig.");
    }
}
