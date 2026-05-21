package com.mmr.dto;

import com.mmr.domain.Bundesland;
import jakarta.validation.constraints.*;

public record RegisterFuehrungskraftRequest(
        @NotBlank(message = "ID darf nicht leer sein")
        String id,

        @NotBlank(message = "Vorname darf nicht leer sein")
        String vorname,

        @NotBlank(message = "Nachname darf nicht leer sein")
        String nachname,

        @NotBlank @Email(message = "Ungültige E-Mail-Adresse")
        String email,

        @NotBlank @Size(min = 8, message = "Passwort muss mindestens 8 Zeichen lang sein")
        String passwort,

        @NotNull(message = "Bundesland ist erforderlich")
        Bundesland bundesland,

        @Size(min = 5, max = 5)
        @Pattern(regexp = "^[A-Z2-9]{5}$")
        @NotBlank(message = "Invite-Code ist erforderlich")
        String inviteCode
) {
}
