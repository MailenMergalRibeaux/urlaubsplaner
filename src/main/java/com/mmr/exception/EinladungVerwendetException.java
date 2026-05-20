package com.mmr.exception;

public class EinladungVerwendetException extends RuntimeException {
    public EinladungVerwendetException(String code) {
        super("Einladungscode '" + code + "' wurde bereits verwendet.");
    }
}
