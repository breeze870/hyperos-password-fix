package com.micro.key.domain;

import org.junit.Test;
import static org.junit.Assert.*;
import static com.micro.key.domain.ProviderRules.*;

public class ProviderRulesTest {
    @Test public void independentChoices() {
        Snapshot state = new Snapshot("manager-a", "manager-b", "manager-b:manager-c");
        assertEquals("manager-a", state.current(Role.AUTOFILL));
        assertEquals("manager-b", state.current(Role.PASSKEY));
        assertNull(new Snapshot(null, null, null).current(Role.AUTOFILL));
    }

    @Test public void keepOtherProviders() {
        assertEquals("", enabledPrefix(null));
        assertEquals("", enabledPrefix("null"));
        assertEquals("provider1:provider2:", enabledPrefix("provider1:provider2"));
    }

    @Test public void restrictSettings() {
        assertTrue(isCredentialSetting(AUTOFILL_KEY));
        assertTrue(isCredentialSetting(PRIMARY_KEY));
        assertFalse(isCredentialSetting("unrelated_setting"));
        assertFalse(isAllowedWrite("unrelated_setting", "unknown", null));
        assertFalse(isAllowedWrite(ENABLED_KEY, "replace", "previous"));
    }
}
