package com.iyte_yazilim.proje_pazari.application.commands.registerUser;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

import com.iyte_yazilim.proje_pazari.application.services.MessageService;
import java.util.Arrays;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

@ExtendWith(MockitoExtension.class)
class RegisterUserValidatorTest {

    @Mock private MessageService messageService;

    private RegisterUserValidator validator;

    @BeforeEach
    void setUp() {
        lenient()
                .when(messageService.getMessage("validation.consent.privacy.required"))
                .thenReturn("Privacy notice must be accepted");
        lenient()
                .when(messageService.getMessage("validation.consent.terms.required"))
                .thenReturn("Terms of Use must be accepted");
        validator = new RegisterUserValidator(messageService);
    }

    @Test
    @DisplayName("Should return empty array for valid command")
    void shouldReturnEmpty_whenCommandIsValid() {
        // Given
        RegisterUserCommand command =
                new RegisterUserCommand(
                        "test@std.iyte.edu.tr", "password123", "John", "Doe", true, true);

        // When
        String[] errors = validator.validate(command);

        // Then
        assertNotNull(errors);
        assertEquals(0, errors.length);
    }

    @Test
    @DisplayName("Should return errors for non-IYTE email - validator checks IYTE domain")
    void shouldReturnErrors_whenNonIyteEmail() {
        // Given - RegisterUserValidator now validates IYTE email via IyteEmail value
        // object
        RegisterUserCommand command =
                new RegisterUserCommand("test@gmail.com", "short", "A", "B", true, true);

        // When
        String[] errors = validator.validate(command);

        // Then
        assertNotNull(errors);
        assertTrue(errors.length > 0, "Should return validation errors for non-IYTE email");
    }

    @Test
    @DisplayName("Should return error when privacy notice is not accepted")
    void shouldReturnError_whenPrivacyNoticeNotAccepted() {
        RegisterUserCommand command =
                new RegisterUserCommand(
                        "test@std.iyte.edu.tr", "password123", "John", "Doe", false, true);

        String[] errors = validator.validate(command);

        assertTrue(
                Arrays.asList(errors).contains("Privacy notice must be accepted"),
                "Should require privacy notice acceptance");
    }

    @Test
    @DisplayName("Should return error when terms of use are not accepted")
    void shouldReturnError_whenTermsOfUseNotAccepted() {
        RegisterUserCommand command =
                new RegisterUserCommand(
                        "test@std.iyte.edu.tr", "password123", "John", "Doe", true, false);

        String[] errors = validator.validate(command);

        assertTrue(
                Arrays.asList(errors).contains("Terms of Use must be accepted"),
                "Should require terms of use acceptance");
    }

    @Test
    @DisplayName("Should return both errors when neither consent is accepted")
    void shouldReturnBothErrors_whenNeitherConsentAccepted() {
        RegisterUserCommand command =
                new RegisterUserCommand(
                        "test@std.iyte.edu.tr", "password123", "John", "Doe", false, false);

        String[] errors = validator.validate(command);

        assertEquals(2, errors.length);
    }
}
