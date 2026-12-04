package com.fpolizzi.smartlead.dto;

import jakarta.validation.Validation;
import jakarta.validation.Validator;
import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

class InboundMessageRequestValidationTest {

    private static final Validator VALIDATOR = Validation.buildDefaultValidatorFactory().getValidator();

    /**
     * Builds an address of exactly {@code length} characters that is still well-formed: a 64-character local part
     * (the RFC maximum) and domain labels of at most 63 characters each.
     */
    private static String emailOfLength(int length) {
        String local = "a".repeat(64);
        int domainLength = length - local.length() - 1;
        String first = "d".repeat(63);
        String second = "e".repeat(63);
        String filler = "f".repeat(domainLength - first.length() - second.length() - 2 - ".com".length());
        return local + "@" + first + "." + second + "." + filler + ".com";
    }

    @Test
    void acceptsEmailAtColumnLimit() {
        var request = new InboundMessageRequest("hello", emailOfLength(InboundMessageRequest.MAX_EMAIL_LENGTH));

        assertThat(VALIDATOR.validate(request)).isEmpty();
    }

    @Test
    void rejectsEmailLongerThanColumnLimit() {
        var request = new InboundMessageRequest("hello", emailOfLength(InboundMessageRequest.MAX_EMAIL_LENGTH + 1));

        assertThat(VALIDATOR.validate(request))
                .extracting(violation -> violation.getPropertyPath().toString())
                .containsExactly("senderEmail");
    }
}
