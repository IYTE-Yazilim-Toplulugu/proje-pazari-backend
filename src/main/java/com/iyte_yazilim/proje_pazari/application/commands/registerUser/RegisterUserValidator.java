package com.iyte_yazilim.proje_pazari.application.commands.registerUser;

import com.iyte_yazilim.proje_pazari.application.services.MessageService;
import com.iyte_yazilim.proje_pazari.domain.models.IyteEmail;
import com.iyte_yazilim.proje_pazari.domain.validators.IValidator;
import java.util.ArrayList;
import java.util.List;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

/**
 * Validator for {@link RegisterUserCommand} registration requests.
 *
 * <p>Performs custom business rule validation beyond Jakarta Bean Validation annotations. Currently
 * relies on annotation-based validation.
 *
 * @author IYTE Yazılım Topluluğu
 * @version 1.0
 * @since 2024-01-01
 * @see RegisterUserCommand
 * @see RegisterUserHandler
 */
@Component
@RequiredArgsConstructor
public class RegisterUserValidator implements IValidator<RegisterUserCommand> {

    private final MessageService messageService;

    /**
     * Validates the registration command for business rule compliance.
     *
     * @param command the registration command to validate
     * @return array of error messages, empty if validation passes
     */
    @Override
    public String[] validate(RegisterUserCommand command) {
        List<String> errors = new ArrayList<>();

        // Validate IYTE email using Value Object
        try {
            IyteEmail.of(command.email());
        } catch (IllegalArgumentException e) {
            errors.add(e.getMessage());
        }

        // KVKK consents: both legal documents must be accepted at registration.
        if (!Boolean.TRUE.equals(command.acceptPrivacyNotice())) {
            errors.add(messageService.getMessage("validation.consent.privacy.required"));
        }
        if (!Boolean.TRUE.equals(command.acceptTermsOfUse())) {
            errors.add(messageService.getMessage("validation.consent.terms.required"));
        }

        // Bean Validation annotations (@Email, @ValidPassword) are checked automatically by Spring

        return errors.toArray(String[]::new);
    }
}
