package com.micro.key.domain;

import android.content.ComponentName;
import java.util.List;
import java.util.HashSet;
import java.util.Set;

public final class ProviderRules {
    private ProviderRules() {}
    public static final String PERMISSION = "android.permission.WRITE_SECURE_SETTINGS";
    public static final String AUTOFILL_KEY = "autofill_service";
    public static final String PRIMARY_KEY = "credential_service_primary";
    public static final String ENABLED_KEY = "credential_service";

    public enum Role {
        AUTOFILL("密码自动填充", AUTOFILL_KEY, "android.service.autofill.AutofillService",
                "android.permission.BIND_AUTOFILL_SERVICE"),
        PASSKEY("通行密钥首选", PRIMARY_KEY, "android.service.credentials.CredentialProviderService",
                "android.permission.BIND_CREDENTIAL_PROVIDER_SERVICE");

        private final String label;
        public final String key;
        public final String action;
        public final String bindingPermission;

        Role(String label, String key, String action, String bindingPermission) {
            this.label = label;
            this.key = key;
            this.action = action;
            this.bindingPermission = bindingPermission;
        }

        public String label() {
            return label;
        }
    }

    public enum Provider {
        BITWARDEN("Bitwarden",
                List.of("com.x8bit.bitwarden/.Autofill.AutofillService"),
                List.of("com.x8bit.bitwarden/.Autofill.CredentialProviderService")),
        GOOGLE("Google 密码管理工具",
                List.of("com.google.android.gms/.autofill.service.AutofillService"),
                List.of("com.google.android.gms/.auth.api.credentials.credman.service.PasswordAndPasskeyService")),
        XIAOMI("小米密码管理器",
                List.of("com.miui.passwords/.newautofill.MiuiAutofillService"),
                List.of(
                        "com.miui.passwords/.credential.provider.XiaomiCredentialProviderService",
                        "com.miui.contentcatcher/com.miui.credential.provider.XiaomiCredentialProviderService"));

        private final String label;
        private final List<String> autofillComponents;
        private final List<String> passkeyComponents;

        Provider(String label, List<String> autofillComponents, List<String> passkeyComponents) {
            this.label = label;
            this.autofillComponents = autofillComponents;
            this.passkeyComponents = passkeyComponents;
        }

        public String label() {
            return label;
        }

        public List<String> components(Role role) {
            return role == Role.AUTOFILL ? autofillComponents : passkeyComponents;
        }
    }

    public record Snapshot(String autofill, String primary, String enabled) {
        public String current(Role role) {
            return role == Role.AUTOFILL ? autofill : primary;
        }
    }

    public static boolean sameComponent(String left, String right) {
        if (left == null || right == null || left.contains(":") || right.contains(":")) {
            return false;
        }
        ComponentName component = ComponentName.unflattenFromString(left);
        return component != null && component.equals(ComponentName.unflattenFromString(right));
    }

    public static String providerLabel(String component) {
        if (component == null || component.isBlank() || component.equals("null")) {
            return "未设置";
        }
        for (Provider provider : Provider.values()) {
            for (Role role : Role.values()) {
                for (String known : provider.components(role)) {
                    if (sameComponent(component, known)) {
                        return provider.label();
                    }
                }
            }
        }
        return component;
    }

    public static String enabledPrefix(String enabled) {
        return enabled == null || enabled.isBlank() || "null".equals(enabled) ? "" : enabled + ":";
    }

    public static boolean isCredentialSetting(String key) {
        return AUTOFILL_KEY.equals(key) || PRIMARY_KEY.equals(key) || ENABLED_KEY.equals(key);
    }

    public static int androidUserId(int uid) {
        // Android allocates a range of 100,000 UIDs to each user.
        return uid / 100_000;
    }

    public static boolean isAllowedWrite(String key, String value, String enabled) {
        if (!isCredentialSetting(key) || value == null) {
            return false;
        }
        String component = value;
        if (ENABLED_KEY.equals(key)) {
            String prefix = enabledPrefix(enabled);
            if (!value.startsWith(prefix)) {
                return false;
            }
            component = value.substring(prefix.length());
        }
        Role role = AUTOFILL_KEY.equals(key) ? Role.AUTOFILL : Role.PASSKEY;
        for (Provider provider : Provider.values()) {
            for (String allowed : provider.components(role)) {
                if (sameComponent(allowed, component)) {
                    return true;
                }
            }
        }
        return false;
    }

    public static String findEnabledEntry(String enabled, String component) {
        if (enabled == null) {
            return null;
        }
        for (String entry : enabled.split(":")) {
            if (sameComponent(entry, component)) {
                return entry;
            }
        }
        return null;
    }

    public static Set<String> enabledComponents(String value) {
        Set<String> components = new HashSet<>();
        if (value == null || value.equals("null")) return components;
        for (String entry : value.split(":")) {
            if (entry.isBlank()) continue;
            ComponentName component = ComponentName.unflattenFromString(entry);
            components.add(component == null ? entry : component.flattenToString());
        }
        return components;
    }

}
