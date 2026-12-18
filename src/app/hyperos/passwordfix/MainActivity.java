package app.hyperos.passwordfix;

import android.app.Activity;
import android.content.ActivityNotFoundException;
import android.content.Intent;
import android.content.res.ColorStateList;
import android.content.res.Configuration;
import android.graphics.Canvas;
import android.graphics.ColorFilter;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.PixelFormat;
import android.graphics.Rect;
import android.graphics.Typeface;
import android.graphics.drawable.Drawable;
import android.graphics.drawable.InsetDrawable;
import android.graphics.drawable.StateListDrawable;
import android.graphics.drawable.RippleDrawable;
import android.os.Bundle;
import android.view.Gravity;
import android.view.View;
import android.view.WindowInsets;
import android.view.WindowInsetsController;
import android.view.accessibility.AccessibilityManager;
import android.widget.Button;
import android.widget.FrameLayout;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.ProgressBar;
import android.widget.RadioButton;
import android.widget.ScrollView;
import android.widget.TextView;

import java.util.EnumMap;
import java.util.Map;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

import app.hyperos.passwordfix.ProviderSettings.Provider;
import app.hyperos.passwordfix.ProviderSettings.Role;
import app.hyperos.passwordfix.ProviderSettings.Snapshot;

public final class MainActivity extends Activity {
    private static final int CARD_GAP = 8;
    private static final int CARD_RADIUS = 5;
    private static final int CARD_PADDING = 12;
    private static final int CONTROL_RADIUS = 4;

    private static final ExecutorService WORKER = Executors.newSingleThreadExecutor();
    private final Map<Role, Map<Provider, RadioButton>> options = new EnumMap<>(Role.class);
    private final Map<Role, TextView> currentLabels = new EnumMap<>(Role.class);
    private final Map<Provider, View> providerChoices = new EnumMap<>(Provider.class);
    private final Map<Provider, TextView> missingLabels = new EnumMap<>(Provider.class);
    private ProviderSettings settings;
    private ShizukuAccess shizuku;
    private Button shizukuButton;
    private TextView status;
    private TextView permissionBadge;
    private LinearLayout summaryCard;
    private TextView feedback;
    private final Runnable hideFeedback = () -> feedback.setVisibility(View.GONE);
    private Button refresh;
    private ProgressBar switchProgress;
    private boolean busy;
    private boolean refreshPending;

    private int surface;
    private int text;
    private int muted;
    private int inactive;
    private int accent;
    private int selectedSurface;
    private int rowSurface;
    private int readOnlySurface;
    private int readOnlySelectedSurface;
    private int divider;
    private int shadow;
    private int softAccent;
    private int successSurface;
    private int successText;
    private int warningSurface;
    private int gold;
    private int error;
    private int ripple;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        shizuku = new ShizukuAccess(this, this::onPermissionChanged);
        settings = new ProviderSettings(this, shizuku);
        boolean dark = (getResources().getConfiguration().uiMode
                & Configuration.UI_MODE_NIGHT_MASK) == Configuration.UI_MODE_NIGHT_YES;
        surface = dark ? 0xff282337 : 0xfff7edde;
        text = dark ? 0xfffff0e6 : 0xff423640;
        muted = dark ? 0xffdac3d1 : 0xff655665;
        inactive = dark ? 0xffc3adc1 : 0xff655665;
        accent = dark ? 0xffe4b7db : 0xff6c4d70;
        selectedSurface = dark ? 0xff465445 : 0xffe6eacf;
        rowSurface = dark ? 0xff352d42 : 0xfffff9ed;
        readOnlySurface = surface;
        readOnlySelectedSurface = selectedSurface;
        divider = dark ? 0xff876a83 : 0xffa68283;
        shadow = dark ? 0xff201928 : 0xffe3ccd0;
        softAccent = dark ? 0xff483854 : 0xffeddfeb;
        successSurface = selectedSurface;
        successText = dark ? 0xffe8f0d2 : 0xff3d533c;
        warningSurface = dark ? 0xff593e51 : 0xfff7e2d9;
        error = dark ? 0xffffaaa0 : 0xff893d38;
        gold = dark ? 0xfff3cb83 : 0xfff1cf87;
        ripple = dark ? 0x33e4b7db : 0x226c4d70;
        createScreen(dark);
        shizuku.start();
    }

    @Override
    protected void onResume() {
        super.onResume();
        shizuku.refresh();
        renderPermissions();
        update(null, null);
    }

    @Override
    protected void onDestroy() {
        feedback.removeCallbacks(hideFeedback);
        shizuku.close();
        super.onDestroy();
    }

    private void createScreen(boolean dark) {
        getWindow().setDecorFitsSystemWindows(false);
        getWindow().setStatusBarContrastEnforced(false);
        getWindow().setNavigationBarContrastEnforced(false);

        FrameLayout root = new FrameLayout(this);
        ScrollView scroll = new ScrollView(this);
        scroll.setFillViewport(true);
        scroll.setBackgroundColor(surface);
        root.addView(scroll, new FrameLayout.LayoutParams(-1, -1));
        scroll.setOnApplyWindowInsetsListener((view, insets) -> {
            var bars = insets.getInsets(WindowInsets.Type.systemBars() | WindowInsets.Type.displayCutout());
            view.setPadding(bars.left, bars.top, bars.right, bars.bottom);
            return insets;
        });
        LinearLayout screen = new LinearLayout(this);
        screen.setOrientation(LinearLayout.VERTICAL);
        int width = getWindowManager().getCurrentWindowMetrics().getBounds().width();
        int horizontal = dp(22) + Math.max(0, (width - dp(620)) / 2);
        screen.setPadding(horizontal, dp(12), horizontal, dp(22));
        scroll.addView(screen, new FrameLayout.LayoutParams(-1, -2));
        addFeedbackOverlay(root);
        setContentView(root);
        int appearance = WindowInsetsController.APPEARANCE_LIGHT_STATUS_BARS
                | WindowInsetsController.APPEARANCE_LIGHT_NAVIGATION_BARS;
        getWindow().getInsetsController().setSystemBarsAppearance(dark ? 0 : appearance, appearance);

        LinearLayout heading = new LinearLayout(this);
        heading.setGravity(Gravity.CENTER_VERTICAL);
        ImageView icon = new ImageView(this);
        icon.setImageResource(R.drawable.ic_key_pixel);
        icon.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_NO);
        heading.addView(icon, new LinearLayout.LayoutParams(dp(44), dp(44)));
        LinearLayout titleBlock = vertical();
        LinearLayout.LayoutParams titlePosition = new LinearLayout.LayoutParams(0, -2, 1);
        titlePosition.setMarginStart(dp(12));
        heading.addView(titleBlock, titlePosition);
        TextView title = label(getString(R.string.app_name), 22, text, true);
        title.setAccessibilityHeading(true);
        add(titleBlock, title, 0);
        add(titleBlock, label("分别设置自动填充与通行密钥", 12, muted, false), 4);
        add(screen, heading, 0);

        if (dark) {
            LinearLayout about = panel();
            add(about, label("▣  凭据管理", 17, gold, true), 0);
            add(about, label("读取系统设置，不读取密码内容。", 12, muted, false), 4);
            add(screen, about, 14);
        } else {
            FrameLayout scene = new FrameLayout(this);
            scene.setBackground(pixel(rowSurface, divider, shadow, CARD_RADIUS, 2));
            scene.setPadding(dp(3), dp(3), dp(3), dp(5));
            ImageView keyShop = new ImageView(this);
            keyShop.setImageResource(R.drawable.key_shop_pixel);
            keyShop.setScaleType(ImageView.ScaleType.CENTER_CROP);
            keyShop.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_NO);
            scene.addView(keyShop, new FrameLayout.LayoutParams(-1, dp(88)));
            add(screen, scene, 14);
        }

        LinearLayout permissions = panel();
        LinearLayout permissionHeader = new LinearLayout(this);
        permissionHeader.setGravity(Gravity.CENTER_VERTICAL);
        TextView shizukuHeading = label("Shizuku", 17, text, true);
        shizukuHeading.setAccessibilityHeading(true);
        permissionHeader.addView(shizukuHeading, new LinearLayout.LayoutParams(0, -2, 1));
        permissionBadge = label("", 12, error, true);
        permissionBadge.setGravity(Gravity.CENTER);
        permissionBadge.setAccessibilityLiveRegion(View.ACCESSIBILITY_LIVE_REGION_POLITE);
        permissionHeader.addView(permissionBadge, new LinearLayout.LayoutParams(-2, -2));
        add(permissions, permissionHeader, 0);

        LinearLayout toolbar = new LinearLayout(this);
        toolbar.setBaselineAligned(false);
        boolean largeText = getResources().getConfiguration().fontScale >= 1.4f;
        toolbar.setOrientation(largeText ? LinearLayout.VERTICAL : LinearLayout.HORIZONTAL);
        shizukuButton = actionButton("Shizuku 授权", true);
        shizukuButton.setOnClickListener(view -> requestShizuku());
        toolbar.addView(shizukuButton, largeText ? new LinearLayout.LayoutParams(-1, -2)
                : new LinearLayout.LayoutParams(0, -2, 3));
        refresh = actionButton("刷新", false);
        refresh.setOnClickListener(view -> {
            shizuku.refresh();
            renderPermissions();
            update(null, null);
        });
        LinearLayout.LayoutParams refreshParams = largeText ? new LinearLayout.LayoutParams(-1, -2)
                : new LinearLayout.LayoutParams(0, -2, 2);
        if (largeText) refreshParams.topMargin = dp(6);
        else refreshParams.setMarginStart(dp(8));
        toolbar.addView(refresh, refreshParams);
        add(permissions, toolbar, 8);
        status = label("", 12, muted, false);
        status.setAccessibilityLiveRegion(View.ACCESSIBILITY_LIVE_REGION_POLITE);
        add(permissions, status, 5);
        add(screen, permissions, 12);

        add(screen, section("01", "当前系统设置"), 13);
        summaryCard = panel();
        add(screen, summaryCard, 6);
        addProviderCards(screen);
        renderPermissions();
    }

    private Button actionButton(String text, boolean primary) {
        Button button = new Button(this, null, android.R.attr.borderlessButtonStyle);
        button.setText(text);
        button.setAllCaps(false);
        button.setTextSize(13);
        button.setTypeface(Typeface.DEFAULT, Typeface.BOLD);
        int disabled = -android.R.attr.state_enabled;
        int primaryFill = getDark() ? 0xff7a4c7d : accent;
        button.setTextColor(new ColorStateList(new int[][] { { disabled }, {} },
                new int[] { inactive, primary ? 0xfffff8eb : this.text }));
        StateListDrawable states = new StateListDrawable();
        states.addState(new int[] { disabled }, pixel(readOnlySurface, divider, shadow, CONTROL_RADIUS, 0));
        states.addState(new int[] { android.R.attr.state_pressed },
                pixel(primary ? primaryFill : softAccent, gold, shadow, CONTROL_RADIUS, 0));
        states.addState(new int[] { android.R.attr.state_focused },
                pixel(primary ? primaryFill : softAccent, gold, shadow, CONTROL_RADIUS, 2));
        states.addState(new int[0],
                pixel(primary ? primaryFill : softAccent, divider, shadow, CONTROL_RADIUS, 3));
        button.setBackground(new RippleDrawable(ColorStateList.valueOf(ripple), states, null));
        button.setPadding(dp(8), dp(6), dp(8), dp(8));
        button.setMinHeight(dp(48));
        button.setMinimumHeight(dp(48));
        button.setMinWidth(dp(48));
        button.setMinimumWidth(dp(48));
        return button;
    }

    private boolean getDark() {
        return (getResources().getConfiguration().uiMode & Configuration.UI_MODE_NIGHT_MASK)
                == Configuration.UI_MODE_NIGHT_YES;
    }

    private LinearLayout vertical() {
        LinearLayout column = new LinearLayout(this);
        column.setOrientation(LinearLayout.VERTICAL);
        return column;
    }

    private LinearLayout panel() {
        LinearLayout panel = vertical();
        panel.setBackground(pixel(rowSurface, divider, shadow, CARD_RADIUS, 2));
        panel.setPadding(dp(CARD_PADDING), dp(8), dp(CARD_PADDING), dp(10));
        return panel;
    }

    private LinearLayout section(String number, String name) {
        LinearLayout section = new LinearLayout(this);
        section.setGravity(Gravity.CENTER_VERTICAL);
        TextView token = label(number, 11, text, true);
        token.setGravity(Gravity.CENTER);
        token.setBackground(pixel(softAccent, divider, shadow, CONTROL_RADIUS, 0));
        token.setPadding(dp(5), dp(2), dp(5), dp(2));
        section.addView(token, new LinearLayout.LayoutParams(-2, -2));
        TextView title = label(name, 18, text, true);
        title.setAccessibilityHeading(true);
        LinearLayout.LayoutParams position = new LinearLayout.LayoutParams(0, -2, 1);
        position.setMarginStart(dp(8));
        section.addView(title, position);
        return section;
    }

    private void requestShizuku() {
        if (shizuku.status() == ShizukuAccess.Status.NOT_RUNNING) {
            Intent manager = getPackageManager().getLaunchIntentForPackage("moe.shizuku.privileged.api");
            if (manager == null) {
                showFeedback("请先安装并启动 Shizuku。");
                return;
            }
            try {
                startActivity(manager);
            } catch (ActivityNotFoundException | SecurityException exception) {
                showFeedback("请在桌面打开并启动 Shizuku。");
            }
            return;
        }
        try {
            shizuku.requestPermission();
        } catch (IllegalStateException exception) {
            showFeedback(exception.getMessage());
        }
    }

    private void onPermissionChanged() {
        if (isDestroyed()) return;
        renderPermissions();
        update(null, null);
    }

    private void renderPermissions() {
        var state = shizuku.status();
        boolean ready = settings.hasWritePermission();
        shizukuButton.setText(ready ? "授权已就绪" : "Shizuku 授权");
        shizukuButton.setContentDescription(ready ? "Shizuku 已授权" : "Shizuku 授权");
        permissionBadge.setText(ready ? "已授权" : "未授权 · 只读");
        permissionBadge.setTextColor(ready ? successText : error);
        permissionBadge.setBackground(pixel(ready ? successSurface : warningSurface,
                divider, shadow, CONTROL_RADIUS, 0));
        permissionBadge.setPadding(dp(7), dp(4), dp(7), dp(4));
        shizukuButton.setEnabled(!ready && state != ShizukuAccess.Status.REQUESTING
                && state != ShizukuAccess.Status.CONNECTING);
    }

    private void finishPermissionRefresh() {
        renderPermissions();
        if (refreshPending) {
            refreshPending = false;
            update(null, null);
        }
    }

    private void addProviderCards(LinearLayout screen) {
        for (Role role : Role.values()) {
            options.put(role, new EnumMap<>(Provider.class));
            LinearLayout row = new LinearLayout(this);
            row.setGravity(Gravity.CENTER_VERTICAL);
            TextView roleLabel = label(roleTitle(role), 13, muted, false);
            row.addView(roleLabel, new LinearLayout.LayoutParams(-2, -2));
            TextView current = label("读取中…", 13, text, true);
            current.setGravity(Gravity.END | Gravity.CENTER_VERTICAL);
            LinearLayout.LayoutParams valuePosition = new LinearLayout.LayoutParams(0, -2, 1);
            valuePosition.setMarginStart(dp(10));
            row.addView(current, valuePosition);
            currentLabels.put(role, current);
            if (role == Role.PASSKEY) {
                View rule = new View(this);
                rule.setBackgroundColor(shadow);
                LinearLayout.LayoutParams rulePosition = new LinearLayout.LayoutParams(-1, dp(1));
                rulePosition.topMargin = dp(6);
                summaryCard.addView(rule, rulePosition);
            }
            add(summaryCard, row, role == Role.PASSKEY ? 6 : 0);
        }
        add(screen, section("02", "可选服务"), 13);
        for (Provider provider : Provider.values()) {
            LinearLayout card = panel();
            LinearLayout header = new LinearLayout(this);
            header.setGravity(Gravity.CENTER_VERTICAL);
            header.setMinimumHeight(dp(30));
            String initial = switch (provider) {
                case BITWARDEN -> "B";
                case GOOGLE -> "G";
                case XIAOMI -> "小";
            };
            TextView marker = label(initial, 13, text, true);
            marker.setGravity(Gravity.CENTER);
            marker.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_NO);
            marker.setBackground(pixel(softAccent, divider, shadow, CONTROL_RADIUS, 1));
            header.addView(marker, new LinearLayout.LayoutParams(dp(30), dp(30)));
            TextView title = label(provider.label(), 15, text, true);
            title.setAccessibilityHeading(true);
            LinearLayout.LayoutParams name = new LinearLayout.LayoutParams(0, -2, 1);
            name.setMarginStart(dp(8));
            header.addView(title, name);
            TextView missing = label("未安装", 12, muted, false);
            missing.setBackground(pixel(softAccent, divider, shadow, CONTROL_RADIUS, 0));
            missing.setPadding(dp(6), dp(3), dp(6), dp(3));
            missing.setVisibility(View.GONE);
            header.addView(missing, new LinearLayout.LayoutParams(-2, -2));
            missingLabels.put(provider, missing);
            add(card, header, 0);
            LinearLayout cells = new LinearLayout(this);
            cells.setBaselineAligned(false);
            boolean largeText = getResources().getConfiguration().fontScale >= 1.4f;
            cells.setOrientation(largeText ? LinearLayout.VERTICAL : LinearLayout.HORIZONTAL);
            providerChoices.put(provider, cells);
            for (Role role : Role.values()) {
                RadioButton choice = new RadioButton(this) {
                    @Override
                    public void toggle() {
                        // Only a verified system value changes the checked state.
                    }
                };
                choice.setEnabled(false);
                choice.setPadding(dp(7), dp(5), dp(6), dp(5));
                choice.setGravity(Gravity.CENTER_VERTICAL);
                choice.setTextSize(12);
                choice.setText(roleTitle(role));
                styleChoice(choice, false, false);
                choice.setOnClickListener(view -> update(role, provider));
                options.get(role).put(provider, choice);
                LinearLayout.LayoutParams cell = largeText ? new LinearLayout.LayoutParams(-1, -2)
                        : new LinearLayout.LayoutParams(0, -1, 1);
                if (role == Role.PASSKEY) {
                    if (largeText) cell.topMargin = dp(6);
                    else cell.setMarginStart(dp(8));
                }
                FrameLayout choiceFrame = new FrameLayout(this);
                choiceFrame.addView(choice, new FrameLayout.LayoutParams(-1, -2));
                cells.addView(choiceFrame, cell);
            }
            add(card, cells, 4);
            add(screen, card, CARD_GAP);
        }
    }

    private static String roleTitle(Role role) {
        return role == Role.AUTOFILL ? "自动填充" : "通行密钥";
    }

    private void update(Role role, Provider provider) {
        if (busy) {
            if (role == null) refreshPending = true;
            return;
        }
        busy = true;
        setStatus(role == null ? "正在读取系统设置…" : "正在保存…", false);
        refresh.setEnabled(false);
        for (Map<Provider, RadioButton> rows : options.values()) {
            for (RadioButton button : rows.values()) {
                button.setEnabled(false);
            }
        }
        if (role != null) showSwitchProgress(options.get(role).get(provider));
        WORKER.execute(() -> {
            String message = null;
            boolean failed = false;
            if (role != null) {
                try {
                    settings.select(role, provider);
                } catch (RuntimeException exception) {
                    failed = true;
                    message = "保存失败。 " + exception.getMessage();
                }
            }
            final String result = message;
            final boolean saveFailed = failed;
            try {
                Snapshot state = settings.read();
                Map<Provider, String> autofill = settings.available(Role.AUTOFILL, state.autofill());
                Map<Provider, String> passkeys = settings.available(Role.PASSKEY, state.primary());
                Map<Provider, Boolean> installed = new EnumMap<>(Provider.class);
                for (Provider manager : Provider.values()) {
                    installed.put(manager, autofill.containsKey(manager)
                            || passkeys.containsKey(manager) || settings.isInstalled(manager));
                }
                runOnUiThread(() -> {
                    if (isDestroyed()) return;
                    clearSwitchProgress();
                    busy = false;
                    refresh.setEnabled(true);
                    boolean canWrite = settings.hasWritePermission();
                    renderRole(Role.AUTOFILL, state, autofill, installed, canWrite);
                    renderRole(Role.PASSKEY, state, passkeys, installed, canWrite);
                    renderProviderAvailability(installed);
                    setStatus(canWrite ? "点选即保存" : "通过 Shizuku 授权后可切换服务", false);
                    if (role != null) {
                        String selected = (role == Role.AUTOFILL ? autofill : passkeys).get(provider);
                        if (saveFailed) {
                            showFeedback(result);
                        } else if (isActive(role, state, selected)) {
                            showFeedback(role.label() + "已保存为 " + provider.label(), true);
                        } else {
                            showFeedback("系统未保留这次切换，请重试。");
                        }
                    }
                    finishPermissionRefresh();
                });
            } catch (RuntimeException exception) {
                runOnUiThread(() -> {
                    if (isDestroyed()) return;
                    clearSwitchProgress();
                    busy = false;
                    refresh.setEnabled(true);
                    for (Role item : Role.values()) {
                        renderRole(item, null, Map.of(), Map.of(), false);
                    }
                    setStatus("无法读取系统设置。 " + exception.getMessage(), true);
                    if (role != null) {
                        showFeedback(saveFailed ? result : "本次切换结果未能确认，请刷新后查看。");
                    }
                    finishPermissionRefresh();
                });
            }
        });
    }

    private void renderProviderAvailability(Map<Provider, Boolean> installed) {
        for (Provider provider : Provider.values()) {
            boolean missing = Boolean.FALSE.equals(installed.get(provider));
            missingLabels.get(provider).setVisibility(missing ? View.VISIBLE : View.GONE);
            providerChoices.get(provider).setVisibility(missing ? View.GONE : View.VISIBLE);
        }
    }

    private void renderRole(Role role, Snapshot state, Map<Provider, String> available,
                            Map<Provider, Boolean> installed, boolean canWrite) {
        String current = state == null ? null : state.current(role);
        boolean anyChecked = false;
        boolean needsEnable = false;
        for (var entry : options.get(role).entrySet()) {
            Provider provider = entry.getKey();
            RadioButton button = entry.getValue();
            String component = available.get(provider);
            boolean checked = ProviderSettings.sameComponent(current, component);
            boolean ready = checked && isActive(role, state, component);
            anyChecked |= ready;
            needsEnable |= checked && !ready;
            boolean enabled = state != null && component != null && canWrite;
            String note = component == null && Boolean.TRUE.equals(installed.get(provider))
                    ? "服务不可用" : "";
            button.setText(roleTitle(role) + (note.isEmpty() ? "" : "\n" + note));
            button.setContentDescription(provider.label() + "，" + role.label()
                    + (note.isEmpty() ? "" : "，" + note));
            button.setChecked(ready);
            button.setEnabled(enabled);
            styleChoice(button, enabled, false);
        }
        TextView extra = currentLabels.get(role);
        String currentName = state == null ? "未能读取" : friendlyCurrent(current);
        if (!anyChecked && needsEnable) currentName += "（尚未启用）";
        extra.setText(currentName);
    }

    private void styleChoice(RadioButton button, boolean enabled, boolean pending) {
        boolean checked = button.isChecked();
        int fill = pending ? softAccent : checked ? selectedSurface : enabled ? softAccent : readOnlySurface;
        int color = pending ? accent : checked ? successText : enabled ? text : inactive;
        button.setTextColor(color);
        int icon = checked ? R.drawable.radio_selected : R.drawable.radio_unselected;
        button.setButtonDrawable(new InsetDrawable(getDrawable(icon), dp(6), 0, dp(5), 0));
        button.setButtonTintList(ColorStateList.valueOf(color));
        Drawable shape = pixel(fill, divider, shadow, CONTROL_RADIUS, 0);
        if (enabled) {
            StateListDrawable states = new StateListDrawable();
            states.addState(new int[] { android.R.attr.state_focused },
                    pixel(fill, accent, shadow, CONTROL_RADIUS, 2));
            states.addState(new int[0], shape);
            shape = new RippleDrawable(ColorStateList.valueOf(ripple), states, null);
        }
        button.setBackground(shape);
        button.setPadding(dp(7), dp(5), dp(pending ? 30 : 6), dp(5));
        button.setMinHeight(dp(48));
        button.setMinimumHeight(dp(48));
        button.setStateDescription(pending ? "切换中" : null);
    }

    private void showSwitchProgress(RadioButton button) {
        feedback.removeCallbacks(hideFeedback);
        feedback.setVisibility(View.GONE);
        button.setText("切换中…");
        styleChoice(button, false, true);
        switchProgress = new ProgressBar(this, null, android.R.attr.progressBarStyleSmall);
        switchProgress.setIndeterminateTintList(ColorStateList.valueOf(accent));
        switchProgress.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_NO);
        FrameLayout.LayoutParams position = new FrameLayout.LayoutParams(dp(16), dp(16),
                Gravity.END | Gravity.CENTER_VERTICAL);
        position.setMarginEnd(dp(10));
        ((FrameLayout) button.getParent()).addView(switchProgress, position);
    }

    private void clearSwitchProgress() {
        if (switchProgress == null) return;
        ((FrameLayout) switchProgress.getParent()).removeView(switchProgress);
        switchProgress = null;
    }

    private static boolean isActive(Role role, Snapshot state, String component) {
        if (!ProviderSettings.sameComponent(state.current(role), component)) return false;
        if (role == Role.AUTOFILL) return true;
        if (state.enabled() == null) return false;
        for (String entry : state.enabled().split(":")) {
            if (ProviderSettings.sameComponent(entry, component)) return true;
        }
        return false;
    }

    private static String friendlyCurrent(String value) {
        return value != null && value.contains(":") ? "系统设置了多个首选服务"
                : ProviderSettings.providerLabel(value);
    }

    private void setStatus(String message, boolean isError) {
        status.setTextColor(isError ? error : muted);
        status.setText(message);
        status.setVisibility(message.isEmpty() ? View.GONE : View.VISIBLE);
    }

    private void addFeedbackOverlay(FrameLayout root) {
        feedback = label("", 13, text, true);
        feedback.setGravity(Gravity.CENTER);
        feedback.setPadding(dp(16), dp(10), dp(16), dp(10));
        int windowWidth = getWindowManager().getCurrentWindowMetrics().getBounds().width();
        feedback.setMaxWidth(Math.min(dp(440), Math.max(dp(120), windowWidth - dp(44))));
        feedback.setAccessibilityLiveRegion(View.ACCESSIBILITY_LIVE_REGION_POLITE);
        feedback.setVisibility(View.GONE);
        FrameLayout.LayoutParams placement = new FrameLayout.LayoutParams(-2, -2,
                Gravity.BOTTOM | Gravity.CENTER_HORIZONTAL);
        root.addView(feedback, placement);
        root.addOnLayoutChangeListener((view, left, top, right, bottom, oldLeft, oldTop, oldRight, oldBottom) -> {
            if (bottom - top == oldBottom - oldTop) return;
            placement.bottomMargin = Math.max(dp(64), Math.round((bottom - top) * 0.21f));
            feedback.setLayoutParams(placement);
        });
    }

    private void showFeedback(String message) {
        showFeedback(message, false);
    }

    private void showFeedback(String message, boolean verified) {
        if (message == null || message.isBlank()) message = "操作未完成，请重试。";
        feedback.removeCallbacks(hideFeedback);
        feedback.setTextColor(verified ? successText : error);
        feedback.setBackground(pixel(verified ? successSurface : warningSurface,
                divider, shadow, CARD_RADIUS, 3));
        feedback.setPadding(dp(16), dp(10), dp(16), dp(12));
        feedback.setText(verified ? "✓  " + message : message);
        feedback.setVisibility(View.VISIBLE);
        AccessibilityManager accessibility = getSystemService(AccessibilityManager.class);
        int duration = accessibility.getRecommendedTimeoutMillis(2400, AccessibilityManager.FLAG_CONTENT_TEXT);
        feedback.postDelayed(hideFeedback, duration);
    }

    private TextView label(String value, int size, int color, boolean emphasis) {
        TextView label = new TextView(this);
        label.setText(value);
        label.setTextSize(size);
        label.setTextColor(color);
        if (emphasis) {
            label.setTypeface(Typeface.create("sans-serif-medium", Typeface.NORMAL));
        }
        return label;
    }

    private void add(LinearLayout parent, View child, int top) {
        LinearLayout.LayoutParams params = new LinearLayout.LayoutParams(-1, -2);
        params.topMargin = dp(top);
        parent.addView(child, params);
    }

    private Drawable pixel(int fill, int edge, int low, int step, int depth) {
        return new PixelSurface(fill, edge, low, dp(step), dp(depth), Math.max(1, dp(1)));
    }

    /** Stair-cut silhouette drawn at the device density; no scaled or blurred corners. */
    private static final class PixelSurface extends Drawable {
        private final Paint paint = new Paint();
        private final Path outline = new Path();
        private final int fill, edge, low, corner, depth, stroke;

        PixelSurface(int fill, int edge, int low, int corner, int depth, int stroke) {
            this.fill = fill;
            this.edge = edge;
            this.low = low;
            this.corner = corner;
            this.depth = depth;
            this.stroke = stroke;
        }

        private void slab(Canvas canvas, int l, int t, int r, int b, int step, int color) {
            if (l >= r || t >= b) return;
            int c = Math.min(step, Math.min(r - l, b - t) / 2);
            int a = c / 2;
            outline.reset();
            outline.moveTo(l+c,t); outline.lineTo(r-c,t);
            outline.lineTo(r-c,t+a); outline.lineTo(r-a,t+a); outline.lineTo(r-a,t+c);
            outline.lineTo(r,t+c); outline.lineTo(r,b-c); outline.lineTo(r-a,b-c);
            outline.lineTo(r-a,b-a); outline.lineTo(r-c,b-a); outline.lineTo(r-c,b);
            outline.lineTo(l+c,b); outline.lineTo(l+c,b-a); outline.lineTo(l+a,b-a);
            outline.lineTo(l+a,b-c); outline.lineTo(l,b-c); outline.lineTo(l,t+c);
            outline.lineTo(l+a,t+c); outline.lineTo(l+a,t+a); outline.lineTo(l+c,t+a);
            outline.close();
            int old = paint.getAlpha();
            paint.setColor(color);
            paint.setAlpha(old);
            canvas.drawPath(outline, paint);
        }

        @Override public void draw(Canvas canvas) {
            Rect b = getBounds();
            if (depth != 0) slab(canvas, b.left, b.top, b.right, b.bottom, corner, low);
            slab(canvas, b.left, b.top, b.right, b.bottom-depth, corner, edge);
            slab(canvas, b.left+stroke, b.top+stroke, b.right-stroke, b.bottom-depth-stroke,
                    Math.max(0, corner-stroke), fill);
        }

        @Override public void setAlpha(int alpha) { paint.setAlpha(alpha); invalidateSelf(); }
        @Override public void setColorFilter(ColorFilter filter) {
            paint.setColorFilter(filter); invalidateSelf();
        }
        @Override public int getOpacity() { return PixelFormat.TRANSLUCENT; }
    }

    private int dp(int size) {
        return Math.round(size * getResources().getDisplayMetrics().density);
    }
}
