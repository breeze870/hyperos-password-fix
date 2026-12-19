package com.micro.key.data;

import com.micro.key.platform.ShizukuAccess;
import static com.micro.key.domain.ProviderRules.*;

import android.content.ComponentName;
import android.content.ContentResolver;
import android.content.Context;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.content.pm.ResolveInfo;
import android.content.pm.ServiceInfo;
import android.provider.Settings;

import java.util.EnumMap;
import java.util.Map;

public final class ProviderSettings {
    private final Context context;
    private final ContentResolver resolver;
    private final ShizukuAccess shizuku;

    public ProviderSettings(Context context, ShizukuAccess shizuku) {
        this.context = context.getApplicationContext();
        this.resolver = this.context.getContentResolver();
        this.shizuku = shizuku;
    }

    public Snapshot read() {
        boolean remote = hasWritePermission();
        return new Snapshot(readSetting(AUTOFILL_KEY, remote), readSetting(PRIMARY_KEY, remote),
                readSetting(ENABLED_KEY, remote));
    }

    public boolean hasWritePermission() {
        return shizuku.canWrite();
    }

    public Map<Provider, String> available(Role role, String current) {
        Map<Provider, String> available = new EnumMap<>(Provider.class);
        for (Provider provider : Provider.values()) {
            String component = availableComponent(role, provider, current);
            if (component != null) {
                available.put(provider, component);
            }
        }
        return available;
    }

    public boolean isInstalled(Provider provider) {
        String packageName = switch (provider) {
            case BITWARDEN -> "com.x8bit.bitwarden";
            case GOOGLE -> "com.google.android.gms";
            case XIAOMI -> "com.miui.passwords";
        };
        return isPackageInstalled(packageName) || (provider == Provider.GOOGLE
                && isPackageInstalled("com.google.android.apps.credentialmanager"));
    }

    private boolean isPackageInstalled(String packageName) {
        try {
            context.getPackageManager().getApplicationInfo(packageName, 0);
            return true;
        } catch (PackageManager.NameNotFoundException ignored) {
            return false;
        }
    }

    public synchronized void select(Role role, Provider provider) {
        if (!shizuku.canWrite()) {
            throw new IllegalStateException("请先通过 Shizuku 授权。");
        }
        String selected = availableComponent(role, provider, shizuku.get(role.key));
        if (selected == null) {
            throw new IllegalStateException(provider.label() + " 当前无法提供「" + role.label() + "」。");
        }

        EnabledSelection enabled = role == Role.PASSKEY
                ? ensurePasskeyEnabled(selected) : new EnabledSelection(selected, false);
        try {
            if (role == Role.PASSKEY
                    && findEnabledEntry(shizuku.get(ENABLED_KEY), enabled.component()) == null) {
                throw new IllegalStateException("系统未保留已启用的通行密钥服务，请刷新后重试。");
            }
            if (!sameComponent(shizuku.get(role.key), enabled.component())) {
                writeAndVerify(role.key, enabled.component(), role.label());
            }
            if (role == Role.PASSKEY
                    && findEnabledEntry(shizuku.get(ENABLED_KEY), enabled.component()) == null) {
                throw new IllegalStateException("系统未保留已启用的通行密钥服务，请刷新后重试。");
            }
        } catch (IllegalStateException exception) {
            if (enabled.added()) {
                throw new IllegalStateException("服务已加入启用列表，首选设置未能确认。请刷新后重试。",
                        exception);
            }
            throw exception;
        }
    }

    private String availableComponent(Role role, Provider provider, String current) {
        String preferred = null;
        for (String candidate : provider.components(role)) {
            ComponentName component = ComponentName.unflattenFromString(candidate);
            Intent intent = new Intent(role.action).setPackage(component.getPackageName());
            for (ResolveInfo match : context.getPackageManager().queryIntentServices(intent, 0)) {
                ServiceInfo service = match.serviceInfo;
                // The query applies the effective enabled state, including per-user overrides.
                if (service != null && service.exported
                        && role.bindingPermission.equals(service.permission)
                        && component.getPackageName().equals(service.packageName)
                        && component.getClassName().equals(service.name)) {
                    String resolved = component.flattenToString();
                    if (sameComponent(current, resolved)) {
                        return resolved;
                    }
                    if (preferred == null) {
                        preferred = resolved;
                    }
                }
            }
        }
        return preferred;
    }

    private record EnabledSelection(String component, boolean added) {}

    private EnabledSelection ensurePasskeyEnabled(String component) {
        String enabled = shizuku.get(ENABLED_KEY);
        String existingEntry = findEnabledEntry(enabled, component);
        if (existingEntry != null) {
            return new EnabledSelection(existingEntry, false);
        }

        String updated = enabledPrefix(enabled) + component;
        // The Shizuku service verifies that the existing entries still match before writing.
        writeAndVerify(ENABLED_KEY, updated, "已启用的通行密钥服务");
        return new EnabledSelection(component, true);
    }

    private String readSetting(String key, boolean remote) {
        try {
            return remote ? shizuku.get(key) : Settings.Secure.getString(resolver, key);
        } catch (SecurityException exception) {
            throw new IllegalStateException("当前系统限制了读取凭据配置。", exception);
        }
    }

    private void writeAndVerify(String key, String value, String label) {
        shizuku.put(key, value);
        String actual = shizuku.get(key);
        boolean matches = ENABLED_KEY.equals(key)
                ? enabledComponents(value).equals(enabledComponents(actual))
                : sameComponent(value, actual);
        if (!matches) {
            throw new IllegalStateException("系统未保留「" + label + "」的更改，请刷新后重试。");
        }
    }
}
