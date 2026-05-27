package com.mmr.util;

import java.security.SecureRandom;
import java.util.Collections;
import java.util.List;
import java.util.stream.Collectors;

public final class PasswordGenerator {
    private static final String ALPHABET_UPPER = "ABCDEFGHJKLMNPQRSTUVWXYZ";
    private static final String ALPHABET_LOWER = "abcdefghijkmnpqrstuvwxyz";
    private static final String DIGITS = "23456789";
    private static final String SPECIAL = "!@#$%&*?";
    private static final String ALL = ALPHABET_UPPER + ALPHABET_LOWER + DIGITS + SPECIAL;
    private static final SecureRandom RANDOM = new SecureRandom();

    private PasswordGenerator() {
    }

    public static String generatePassword(int length) {
        if (length < 8) {
            throw new IllegalArgumentException("Passwortlänge muss mindestens 8 char sein.");
        }

        StringBuilder generate = new StringBuilder(length);
        generate.append(randomChar(ALPHABET_UPPER));
        generate.append(randomChar(ALPHABET_LOWER));
        generate.append(randomChar(DIGITS));
        generate.append(randomChar(SPECIAL));

        // Rest auffüllen
        for (int i = generate.length(); i < length; i++) {
            generate.append(randomChar(ALL));
        }

        return PasswordGenerator.createPassword(generate, length);
    }

    private static char randomChar(String chars) {
        return chars.charAt(RANDOM.nextInt(chars.length()));
    }

    private static String createPassword(StringBuilder builder, int length) {
        List<Character> chars = builder.chars()
                .mapToObj(c -> (char) c)
                .collect(Collectors.toList());
        Collections.shuffle(chars, RANDOM);

        StringBuilder result = new StringBuilder(length);
        chars.forEach(result::append);
        return result.toString();
    }


    public static String generateCode(int length) {
        if (length < 5) {
            throw new IllegalArgumentException("Code muss mindestens 5 char sein.");
        }

        String allowed = ALPHABET_UPPER + DIGITS;
        StringBuilder generate = new StringBuilder(length);
        generate.append(randomChar(ALPHABET_UPPER));
        generate.append(randomChar(DIGITS));

        // Rest auffüllen
        for (int i = generate.length(); i < length; i++) {
            generate.append(randomChar(allowed));
        }

        return PasswordGenerator.createPassword(generate, length);
    }
}
