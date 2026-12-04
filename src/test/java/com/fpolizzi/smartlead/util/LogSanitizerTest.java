package com.fpolizzi.smartlead.util;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.NullAndEmptySource;

import static org.assertj.core.api.Assertions.assertThat;

class LogSanitizerTest {

    @ParameterizedTest
    @CsvSource({
            "jane.doe@example.com, j***@example.com",
            "a@b.io, a***@b.io"
    })
    void masksLocalPartKeepsDomain(String email, String expected) {
        assertThat(LogSanitizer.maskEmail(email)).isEqualTo(expected);
    }

    @ParameterizedTest
    @NullAndEmptySource
    void reportsMissingEmail(String email) {
        assertThat(LogSanitizer.maskEmail(email)).isEqualTo("<none>");
    }

    @Test
    void hidesValueThatIsNotAnEmail() {
        assertThat(LogSanitizer.maskEmail("not-an-email")).isEqualTo("***");
        assertThat(LogSanitizer.maskEmail("@example.com")).isEqualTo("***");
    }
}
