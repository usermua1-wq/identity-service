package com.devteria.identity_service.configuration;

import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThatCode;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class JwtKeyCheckTest {
    @Test
    void acceptsAKeyLongEnoughForHs512() {
        assertThatCode(() -> new JwtKeyCheck("k".repeat(64))).doesNotThrowAnyException();
    }

    @Test
    void refusesAShortOrEmptyKey() {
        assertThatThrownBy(() -> new JwtKeyCheck("k".repeat(63))).hasMessageContaining("JWT_SIGNING_KEY");
        assertThatThrownBy(() -> new JwtKeyCheck("")).hasMessageContaining("JWT_SIGNING_KEY");
    }

    /** The key itself is public (Git history), so writing it here gives nothing away. */
    @Test
    void refusesTheKeyThatWasInGit() {
        assertThatThrownBy(() -> new JwtKeyCheck("32f246e932823105f0707c4a85648d72623d3183ea74944ec205842751af539a"))
                .hasMessageContaining("committed to Git");
    }
}
