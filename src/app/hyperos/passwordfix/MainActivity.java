package app.hyperos.passwordfix;

import android.animation.ValueAnimator;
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
import android.graphics.drawable.ColorDrawable;
import android.graphics.drawable.Drawable;
import android.graphics.drawable.StateListDrawable;
import android.graphics.drawable.RippleDrawable;
import android.os.Bundle;
import android.view.Gravity;
import android.view.View;
import android.view.WindowInsets;
import android.view.WindowInsetsController;
import android.view.accessibility.AccessibilityManager;
import android.view.animation.AccelerateDecelerateInterpolator;
import android.widget.Button;
import android.widget.FrameLayout;
import android.widget.ImageButton;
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
    private static final int CARD_RADIUS = 5;
    private static final int CARD_PADDING = 25;
    private static final int PAGE_PUSH_MS = 220;
    private static final int CONTROL_RADIUS = 4;

    private static final ExecutorService WORKER = Executors.newSingleThreadExecutor();
    private final Map<Role, Map<Provider, RadioButton>> options = new EnumMap<>(Role.class);
    private final Map<Role, TextView> currentLabels = new EnumMap<>(Role.class);
    private final Map<Provider, View> providerChoices = new EnumMap<>(Provider.class);
    private final Map<Provider, TextView> missingLabels = new EnumMap<>(Provider.class);
    private ProviderSettings settings;
    private ShizukuAccess shizuku;
    private Button shizukuButton, startServiceButton;
    private TextView status;
    private TextView permissionBadge;
    private TextView serviceState;
    private LinearLayout homePage, settingsPage;
    private FrameLayout pageHost, homeLayer, settingsLayer;
    private ScrollView homeScroll, settingsScroll;
    private boolean showingSettings, stackedChoices;
    private int pageGeneration;
    private int restoredHomePosition = -1;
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
        surface = dark ? 0xff302440 : 0xfffff4d7;
        text = dark ? 0xffffeabe : 0xff4f200f;
        muted = dark ? 0xffd7bfa8 : 0xff795033;
        inactive = dark ? 0xffc9af9c : 0xff795c43;
        accent = dark ? 0xfff4b459 : 0xffa44d19;
        selectedSurface = dark ? 0xff25371f : 0xffe7edbd;
        rowSurface = dark ? 0xff201731 : 0xffffebbb;
        readOnlySurface = surface;
        divider = dark ? 0xff906045 : 0xffd7954c;
        shadow = dark ? 0xff632611 : 0xff8c3d19;
        softAccent = dark ? 0xff3a2530 : 0xffffcf86;
        successSurface = selectedSurface;
        successText = dark ? 0xffb8ed67 : 0xff226411;
        warningSurface = dark ? 0xff593e51 : 0xfff7e2d9;
        error = dark ? 0xffffaaa0 : 0xff893d38;
        gold = dark ? 0xfff3cb83 : 0xfff1cf87;
        ripple = dark ? 0x33e4b7db : 0x226c4d70;
        createScreen(dark);
        if (savedInstanceState != null) {
            if (savedInstanceState.getBoolean("settings_page")) {
                restoredHomePosition = savedInstanceState.getInt("home_scroll");
                showPage(true, false);
                settingsScroll.post(() -> settingsScroll.scrollTo(0, savedInstanceState.getInt("settings_scroll")));
            } else {
                homeScroll.post(() -> homeScroll.scrollTo(0, savedInstanceState.getInt("home_scroll")));
            }
        }
        shizuku.start();
    }

    @Override
    protected void onSaveInstanceState(Bundle state) {
        super.onSaveInstanceState(state);
        state.putBoolean("settings_page", showingSettings);
        state.putInt("home_scroll", restoredHomePosition >= 0 ? restoredHomePosition : homeScroll.getScrollY());
        state.putInt("settings_scroll", settingsScroll.getScrollY());
    }

    @Override
    public void onBackPressed() {
        if (showingSettings) showPage(false, true);
        else super.onBackPressed();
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
        root.setBackgroundColor(dark ? 0xff171a3c : 0xff1677b4);
        pageHost = new FrameLayout(this);
        pageHost.setClipChildren(true);
        root.addView(pageHost, new FrameLayout.LayoutParams(-1, -1));

        var bounds = getWindowManager().getCurrentWindowMetrics().getBounds();
        int width = bounds.width();
        int horizontal = dp(12) + Math.max(0, (width - dp(676)) / 2);
        boolean shortWindow = bounds.height() < dp(600) || width > bounds.height();
        stackedChoices = (width - 2 * horizontal) < dp(340)
                || getResources().getConfiguration().fontScale >= 1.30f;
        int heroHeight = shortWindow ? 144 : Math.min(284, Math.round(bounds.height()
                / getResources().getDisplayMetrics().density * .345f));
        LinearLayout homeScreen = screenColumn(horizontal, shortWindow);
        LinearLayout settingsScreen = screenColumn(horizontal, shortWindow);
        homeLayer = addPage(homeScreen, dark, false, "首选服务");
        settingsLayer = addPage(settingsScreen, dark, true, "权限设置");
        settingsLayer.setVisibility(View.GONE);
        pageHost.setOnApplyWindowInsetsListener((view, insets) -> {
            var bars = insets.getInsets(WindowInsets.Type.systemBars() | WindowInsets.Type.displayCutout());
            homeScroll.setPadding(bars.left, bars.top, bars.right, bars.bottom);
            settingsScroll.setPadding(bars.left, bars.top, bars.right, bars.bottom);
            return insets;
        });

        addHeader(homeScreen, dark, false, shortWindow, heroHeight);
        addHeader(settingsScreen, dark, true, shortWindow, heroHeight);
        homePage = panel();
        settingsPage = panel();
        add(homeScreen, homePage, 0);
        add(settingsScreen, settingsPage, 0);

        LinearLayout homeHeader = new LinearLayout(this);
        homeHeader.setGravity(Gravity.CENTER_VERTICAL);
        TextView homeTitle = label("首选服务", 23, text, true);
        leadingIcon(homeTitle, R.drawable.pixel_key);
        homeTitle.setAccessibilityHeading(true);
        homeHeader.addView(homeTitle, new LinearLayout.LayoutParams(0, -2, 1));
        refresh = actionButton("刷新", true);
        leadingIcon(refresh, R.drawable.pixel_refresh);
        refresh.setOnClickListener(view -> {
            shizuku.refresh();
            renderPermissions();
            update(null, null);
        });
        homeHeader.addView(refresh, new LinearLayout.LayoutParams(-2, -2));
        add(homePage, homeHeader, 0);
        summaryCard = vertical();
        addProviderCards(homePage);
        add(homePage, summaryCard, 15);
        status = label("", 15, muted, false);
        status.setGravity(Gravity.CENTER);
        status.setAccessibilityLiveRegion(View.ACCESSIBILITY_LIVE_REGION_POLITE);
        add(homePage, status, 14);
        buildSettingsPage();

        addFeedbackOverlay(root);
        setContentView(root);
        getWindow().getInsetsController().setSystemBarsAppearance(0,
                WindowInsetsController.APPEARANCE_LIGHT_STATUS_BARS
                        | WindowInsetsController.APPEARANCE_LIGHT_NAVIGATION_BARS);
        renderPermissions();
    }

    private LinearLayout screenColumn(int horizontal, boolean shortWindow) {
        LinearLayout screen = vertical();
        screen.setPadding(horizontal, dp(4), horizontal, dp(shortWindow ? 24 : 120));
        return screen;
    }

    private FrameLayout addPage(LinearLayout content, boolean dark, boolean isSettings, String paneTitle) {
        FrameLayout layer = new FrameLayout(this);
        ImageView backdrop = new ImageView(this);
        backdrop.setImageResource(dark ? R.drawable.mine_night : R.drawable.mine_day);
        var window = getWindowManager().getCurrentWindowMetrics().getBounds();
        backdrop.setScaleType(window.height() > window.width() * 1.5f
                ? ImageView.ScaleType.FIT_XY : ImageView.ScaleType.CENTER_CROP);
        if (isSettings) {
            backdrop.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_NO);
        } else {
            backdrop.setContentDescription(getString(R.string.app_name));
            backdrop.setAccessibilityHeading(true);
        }
        layer.addView(backdrop, new FrameLayout.LayoutParams(-1, -1));
        ScrollView scroll = new ScrollView(this);
        scroll.setVerticalScrollBarEnabled(false);
        scroll.setFillViewport(true);
        layer.setAccessibilityPaneTitle(paneTitle);
        scroll.addView(content, new FrameLayout.LayoutParams(-1, -2));
        layer.addView(scroll, new FrameLayout.LayoutParams(-1, -1));
        pageHost.addView(layer, new FrameLayout.LayoutParams(-1, -1));
        if (isSettings) settingsScroll = scroll;
        else homeScroll = scroll;
        return layer;
    }

    private void addHeader(LinearLayout screen, boolean dark, boolean isSettings,
                            boolean shortWindow, int heroHeight) {
        FrameLayout header = new FrameLayout(this);
        screen.addView(header, new LinearLayout.LayoutParams(-1, dp(heroHeight)));
        if (shortWindow) {
            TextView title = label(getString(R.string.app_name), 24, text, true);
            title.setAccessibilityHeading(true);
            title.setGravity(Gravity.CENTER);
            title.setTextColor(dark ? 0xffffedc1 : 0xff51260c);
            title.setBackground(pixel(dark ? 0xff703b26 : 0xffffbd69, gold, shadow, 8, 4));
            title.setPadding(dp(20), dp(4), dp(20), dp(8));
            FrameLayout.LayoutParams titlePosition = new FrameLayout.LayoutParams(-2, -2,
                    Gravity.TOP | Gravity.CENTER_HORIZONTAL);
            titlePosition.topMargin = dp(52);
            header.addView(title, titlePosition);
        }

        ImageButton nav = new ImageButton(this);
        int sprite = isSettings ? (dark ? R.drawable.nav_back_night : R.drawable.nav_back_day)
                : (dark ? R.drawable.nav_gear_night : R.drawable.nav_gear_day);
        nav.setImageResource(sprite);
        nav.setScaleType(ImageView.ScaleType.FIT_CENTER);
        nav.setPadding(0, 0, 0, 0);
        nav.setMinimumWidth(dp(48));
        nav.setMinimumHeight(dp(48));
        nav.setContentDescription(isSettings ? "返回首选服务" : "权限设置");
        nav.setBackground(new RippleDrawable(ColorStateList.valueOf(ripple), null,
                new ColorDrawable(0xffffffff)));
        nav.setOnClickListener(v -> showPage(!isSettings, true));
        header.addView(nav, new FrameLayout.LayoutParams(dp(52), dp(52),
                Gravity.TOP | (isSettings ? Gravity.START : Gravity.END)));
    }

    /** Both pages share one activity and one Shizuku client. A push changes only the visible view. */
    private void showPage(boolean settingsVisible, boolean animate) {
        if (settingsVisible == showingSettings) return;
        final int sequence = ++pageGeneration;
        showingSettings = settingsVisible;

        FrameLayout from = settingsVisible ? homeLayer : settingsLayer;
        FrameLayout to = settingsVisible ? settingsLayer : homeLayer;
        from.animate().cancel();
        to.animate().cancel();
        from.setTranslationX(0);
        to.setTranslationX(0);
        from.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_NO_HIDE_DESCENDANTS);
        to.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_AUTO);
        to.setVisibility(View.VISIBLE);
        // Home retains its independent scroll position and provider state when settings is opened.
        to.bringToFront();
        if (settingsVisible && animate) settingsScroll.scrollTo(0, 0);
        if (!settingsVisible && restoredHomePosition >= 0) {
            final int y = restoredHomePosition;
            restoredHomePosition = -1;
            homeScroll.post(() -> homeScroll.scrollTo(0, y));
        }

        int available = pageHost.getWidth();
        if (!animate || available <= 0 || !ValueAnimator.areAnimatorsEnabled()) {
            from.setVisibility(View.GONE);
            return;
        }
        float offset = settingsVisible ? available : -available;
        to.setTranslationX(offset);
        var ease = new AccelerateDecelerateInterpolator();
        from.animate().translationX(-offset).setDuration(PAGE_PUSH_MS).setInterpolator(ease).start();
        to.animate().translationX(0).setDuration(PAGE_PUSH_MS).setInterpolator(ease).withEndAction(() -> {
            if (sequence != pageGeneration || isDestroyed()) return;
            from.setVisibility(View.GONE);
            from.setTranslationX(0);
        }).start();
    }

    private void line(LinearLayout parent, int top) {
        View rule = new View(this);
        rule.setBackgroundColor(divider);
        LinearLayout.LayoutParams params = new LinearLayout.LayoutParams(-1, dp(2));
        params.topMargin = dp(top);
        parent.addView(rule, params);
    }

    private void leadingIcon(TextView view, int resource) {
        Drawable icon = getDrawable(resource).mutate();
        icon.setTint(view.getCurrentTextColor());
        view.setCompoundDrawablesRelativeWithIntrinsicBounds(icon, null, null, null);
        view.setCompoundDrawablePadding(dp(9));
    }

    private void permissionIcon(LinearLayout row, int resource) {
        if (stackedChoices) return;
        ImageView image = new ImageView(this);
        image.setImageResource(resource);
        image.setColorFilter(text);
        image.setBackground(pixel(softAccent, divider, shadow, 6, 1));
        image.setPadding(dp(9), dp(9), dp(9), dp(9));
        image.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_NO);
        LinearLayout.LayoutParams position = new LinearLayout.LayoutParams(dp(42), dp(42));
        position.setMarginEnd(dp(12));
        row.addView(image, position);
    }

    private void buildSettingsPage() {
        LinearLayout headingRow = new LinearLayout(this);
        headingRow.setGravity(Gravity.CENTER_VERTICAL);
        headingRow.addView(settingsHeadingRule(), new LinearLayout.LayoutParams(0, dp(2), 1));
        TextView heading = label("权限设置", 23, text, true);
        heading.setAccessibilityHeading(true);
        heading.setGravity(Gravity.CENTER);
        LinearLayout.LayoutParams location = new LinearLayout.LayoutParams(-2, -2);
        location.setMarginStart(dp(12));
        location.setMarginEnd(dp(12));
        headingRow.addView(heading, location);
        headingRow.addView(settingsHeadingRule(), new LinearLayout.LayoutParams(0, dp(2), 1));
        add(settingsPage, headingRow, 4);
        line(settingsPage, 8);
        LinearLayout service = new LinearLayout(this);
        service.setOrientation(stackedChoices ? LinearLayout.VERTICAL : LinearLayout.HORIZONTAL);
        service.setGravity(Gravity.CENTER_VERTICAL);
        permissionIcon(service, R.drawable.pixel_shield);
        LinearLayout serviceText = vertical();
        add(serviceText, label("Shizuku 服务", 18, text, true), 0);
        add(serviceText, label("用于切换系统凭据服务", 15, muted, false), 3);
        service.addView(serviceText, stackedChoices ? new LinearLayout.LayoutParams(-1, -2)
                : new LinearLayout.LayoutParams(0, -2, 1));
        serviceState = label("", 13, muted, true);
        serviceState.setAccessibilityLiveRegion(View.ACCESSIBILITY_LIVE_REGION_POLITE);
        add(serviceText, serviceState, 2);
        startServiceButton = actionButton("去启动", true);
        startServiceButton.setOnClickListener(v -> requestShizuku());
        if (stackedChoices) add(service, startServiceButton, 6);
        else service.addView(startServiceButton, new LinearLayout.LayoutParams(-2, -2));
        add(settingsPage, service, 14);
        line(settingsPage, 14);

        LinearLayout authorization = new LinearLayout(this);
        authorization.setOrientation(stackedChoices ? LinearLayout.VERTICAL : LinearLayout.HORIZONTAL);
        authorization.setGravity(Gravity.CENTER_VERTICAL);
        permissionIcon(authorization, R.drawable.pixel_lock);
        LinearLayout authorizationText = vertical();
        add(authorizationText, label("应用授权", 18, text, true), 0);
        permissionBadge = label("", 15, error, true);
        permissionBadge.setAccessibilityLiveRegion(View.ACCESSIBILITY_LIVE_REGION_POLITE);
        add(authorizationText, permissionBadge, 4);
        authorization.addView(authorizationText, stackedChoices ? new LinearLayout.LayoutParams(-1, -2)
                : new LinearLayout.LayoutParams(0, -2, 1));
        shizukuButton = actionButton("去授权", true);
        shizukuButton.setOnClickListener(view -> requestShizuku());
        if (stackedChoices) add(authorization, shizukuButton, 6);
        else {
            LinearLayout.LayoutParams action = new LinearLayout.LayoutParams(-2, -2);
            action.setMarginStart(dp(8));
            authorization.addView(shizukuButton, action);
        }
        add(settingsPage, authorization, 16);
        line(settingsPage, 16);

        TextView note = label("切换说明", 18, text, true);
        leadingIcon(note, R.drawable.pixel_key);
        add(settingsPage, note, 16);
        add(settingsPage, label("只切换系统首选服务，不读取密码内容。", 15, muted, false), 10);
        add(settingsPage, label("已有密码和通行密钥仍保存在原管理器中。", 15, muted, false), 6);
    }

    private View settingsHeadingRule() {
        View rule = new View(this);
        rule.setBackgroundColor(divider);
        rule.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_NO);
        return rule;
    }

    private Button actionButton(String text, boolean primary) {
        Button button = new Button(this, null, android.R.attr.borderlessButtonStyle);
        button.setText(text);
        button.setAllCaps(false);
        button.setTextSize(16);
        button.setTypeface(Typeface.DEFAULT, Typeface.BOLD);
        int disabled = -android.R.attr.state_enabled;
        int primaryFill = getDark() ? 0xff9c441b : 0xfff18e2f;
        button.setTextColor(new ColorStateList(new int[][] { { disabled }, {} },
                new int[] { inactive, primary && !getDark() ? 0xff532509 : this.text }));
        StateListDrawable states = new StateListDrawable();
        states.addState(new int[] { disabled }, pixel(readOnlySurface, divider, shadow, CONTROL_RADIUS, 0));
        states.addState(new int[] { android.R.attr.state_pressed },
                pixel(primary ? primaryFill : softAccent, gold, shadow, CONTROL_RADIUS, 0));
        states.addState(new int[] { android.R.attr.state_focused },
                pixel(primary ? primaryFill : softAccent, gold, shadow, CONTROL_RADIUS, 2));
        states.addState(new int[0],
                pixel(primary ? primaryFill : softAccent, shadow, getDark() ? 0xff230f11 : 0xff4c1b0c, 6, 4));
        button.setBackground(new RippleDrawable(ColorStateList.valueOf(ripple), states, null));
        button.setPadding(dp(8), dp(6), dp(8), dp(8));
        button.setMinHeight(dp(48));
        button.setMinimumHeight(dp(48));
        button.setMinWidth(dp(88));
        button.setMinimumWidth(dp(88));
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
        panel.setBackground(new CopperPanel(getDark()));
        panel.setPadding(dp(CARD_PADDING), dp(16), dp(CARD_PADDING), dp(20));
        return panel;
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
        serviceState.setText(switch (state) {
            case NOT_RUNNING -> "未运行";
            case UNSUPPORTED -> "当前版本不支持";
            case REQUESTING -> "正在等待授权";
            case CONNECTING -> "正在连接";
            case UNAVAILABLE -> "服务暂不可用";
            default -> "运行中";
        });
        serviceState.setTextColor(ready ? successText : muted);
        boolean stopped = state == ShizukuAccess.Status.NOT_RUNNING;
        startServiceButton.setVisibility(stopped ? View.VISIBLE : View.GONE);
        shizukuButton.setVisibility(ready ? View.GONE : View.VISIBLE);
        permissionBadge.setText(ready ? "✓ 已授权，可切换首选服务" : "未授权 · 只读");
        permissionBadge.setTextColor(ready ? successText : error);
        shizukuButton.setEnabled(!ready && !stopped && state != ShizukuAccess.Status.REQUESTING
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
        summaryCard.setOrientation(stackedChoices ? LinearLayout.VERTICAL : LinearLayout.HORIZONTAL);
        summaryCard.setGravity(Gravity.CENTER_VERTICAL);
        summaryCard.setBackground(pixel(surface, divider, shadow, 6, 0));
        summaryCard.setPadding(dp(8), dp(8), dp(8), dp(8));
        summaryCard.setMinimumHeight(dp(50));
        for (Role role : Role.values()) {
            options.put(role, new EnumMap<>(Provider.class));
            if (role == Role.PASSKEY && !stackedChoices) {
                View split = new View(this);
                split.setBackgroundColor(divider);
                LinearLayout.LayoutParams gap = new LinearLayout.LayoutParams(dp(1), dp(26));
                gap.setMargins(dp(8), 0, dp(8), 0);
                summaryCard.addView(split, gap);
            }
            LinearLayout row = new LinearLayout(this);
            row.setGravity(Gravity.CENTER_VERTICAL);
            String name = role == Role.AUTOFILL ? "填充" : "密钥";
            row.addView(label(name, 15, muted, true), new LinearLayout.LayoutParams(-2, -2));
            TextView current = label("读取中…", 16, text, true);
            current.setGravity(Gravity.CENTER);
            current.setPadding(dp(4), 0, 0, 0);
            row.addView(current, new LinearLayout.LayoutParams(0, -2, 1));
            currentLabels.put(role, current);
            summaryCard.addView(row, stackedChoices ? new LinearLayout.LayoutParams(-1, -2)
                    : new LinearLayout.LayoutParams(0, -2, 1));
        }

        if (!stackedChoices) {
            LinearLayout tableHead = new LinearLayout(this);
            tableHead.setGravity(Gravity.CENTER_VERTICAL);
            tableHead.addView(label("服务提供方", 15, muted, true),
                    new LinearLayout.LayoutParams(0, -2, 2));
            for (Role role : Role.values()) {
                TextView column = label(roleTitle(role), 15, text, true);
                column.setGravity(Gravity.CENTER);
                tableHead.addView(column, new LinearLayout.LayoutParams(0, -2, 1));
            }
            add(screen, tableHead, 8);
        }
        for (Provider provider : Provider.values()) {
            line(screen, 7);
            LinearLayout row = new LinearLayout(this);
            row.setOrientation(stackedChoices ? LinearLayout.VERTICAL : LinearLayout.HORIZONTAL);
            row.setGravity(Gravity.CENTER_VERTICAL);
            row.setBaselineAligned(false);
            LinearLayout titleArea = new LinearLayout(this);
            titleArea.setGravity(Gravity.CENTER_VERTICAL);
            ImageView marker = new ImageView(this);
            marker.setImageResource(switch (provider) {
                case BITWARDEN -> R.drawable.bitwarden;
                case GOOGLE -> R.drawable.google;
                case XIAOMI -> R.drawable.xiaomi;
            });
            marker.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_NO);
            titleArea.addView(marker, new LinearLayout.LayoutParams(dp(26), dp(26)));
            LinearLayout info = vertical();
            TextView title = label(provider == Provider.GOOGLE ? "Google" : provider.label(),
                    provider == Provider.XIAOMI ? 16 : 18, text, true);
            title.setAccessibilityHeading(true);
            add(info, title, 0);
            if (provider == Provider.GOOGLE) add(info, label("密码管理工具", 14, muted, false), 0);
            TextView missing = label("未安装", 15, muted, false);
            missing.setGravity(Gravity.CENTER);
            missing.setVisibility(View.GONE);
            missingLabels.put(provider, missing);
            LinearLayout.LayoutParams namePosition = new LinearLayout.LayoutParams(0, -2, 1);
            namePosition.setMarginStart(dp(5));
            titleArea.addView(info, namePosition);
            row.addView(titleArea, stackedChoices ? new LinearLayout.LayoutParams(-1, -2)
                    : new LinearLayout.LayoutParams(0, -2, 2));

            LinearLayout cells = new LinearLayout(this);
            cells.setBaselineAligned(false);
            cells.setOrientation(stackedChoices ? LinearLayout.VERTICAL : LinearLayout.HORIZONTAL);
            providerChoices.put(provider, cells);
            for (Role role : Role.values()) {
                RadioButton choice = new RadioButton(this) {
                    @Override
                    public void toggle() {
                        // Only a verified system value changes the checked state.
                    }
                };
                choice.setEnabled(false);
                choice.setGravity(Gravity.CENTER_VERTICAL);
                choice.setTextSize(12);
                choice.setText(stackedChoices ? roleTitle(role) : "");
                styleChoice(choice, false, false);
                choice.setOnClickListener(view -> update(role, provider));
                options.get(role).put(provider, choice);
                LinearLayout.LayoutParams cell = stackedChoices ? new LinearLayout.LayoutParams(-1, -2)
                        : new LinearLayout.LayoutParams(0, -2, 1);
                if (stackedChoices) cell.topMargin = dp(5);
                FrameLayout choiceFrame = new FrameLayout(this);
                choiceFrame.addView(choice, new FrameLayout.LayoutParams(-1, -2));
                cells.addView(choiceFrame, cell);
            }
            row.addView(cells, stackedChoices ? new LinearLayout.LayoutParams(-1, -2)
                    : new LinearLayout.LayoutParams(0, -2, 2));
            row.addView(missing, stackedChoices ? new LinearLayout.LayoutParams(-1, -2)
                    : new LinearLayout.LayoutParams(0, -2, 2));
            row.setMinimumHeight(dp(49));
            add(screen, row, 4);
        }
        line(screen, 7);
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
                    setStatus(canWrite ? "每列单选，点选即保存" : "只读 · 请在右上角设置中授权", !canWrite);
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
                    setStatus(settings.hasWritePermission() ? "未能读取系统设置，请刷新后重试"
                            : "系统限制读取，请在右上角设置中授权", true);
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
            button.setText(stackedChoices ? roleTitle(role) + (note.isEmpty() ? "" : "\n" + note) : note);
            button.setContentDescription(provider.label() + "，" + role.label()
                    + (note.isEmpty() ? "" : "，" + note));
            button.setChecked(ready);
            button.setEnabled(enabled);
            styleChoice(button, enabled, false);
        }
        TextView extra = currentLabels.get(role);
        String currentName = state == null ? "未能读取" : friendlyCurrent(current);
        if (!anyChecked && needsEnable) currentName += "（尚未启用）";
        extra.setTextColor(anyChecked ? successText : muted);
        extra.setContentDescription(roleTitle(role) + "，" + currentName);
        extra.setText(switch (currentName) {
            case "Google 密码管理工具" -> "Google";
            case "小米密码管理器" -> "小米";
            default -> currentName;
        });
    }

    private void styleChoice(RadioButton button, boolean enabled, boolean pending) {
        boolean checked = button.isChecked();
        int fill = pending ? softAccent : stackedChoices ? (checked ? selectedSurface : softAccent) : rowSurface;
        int color = pending ? accent : checked ? successText : enabled ? text : inactive;
        button.setTextColor(color);
        int icon = checked ? R.drawable.radio_selected : R.drawable.radio_unselected;
        boolean centered = !stackedChoices && button.getText().length() == 0;
        button.setButtonDrawable((Drawable) null);
        Drawable mark = getDrawable(icon).mutate();
        mark.setAlpha(enabled ? 255 : 150);
        // Center standalone marks in the touch target. In stacked rows keep them next to the label.
        button.setGravity(centered ? Gravity.CENTER : Gravity.CENTER_VERTICAL | Gravity.START);
        button.setCompoundDrawablesRelativeWithIntrinsicBounds(centered ? null : mark, null, null, null);
        button.setCompoundDrawablePadding(dp(6));
        Drawable shape = stackedChoices || pending ? pixel(fill, divider, shadow, CONTROL_RADIUS, 0)
                : new android.graphics.drawable.ColorDrawable(fill);
        if (enabled) {
            StateListDrawable states = new StateListDrawable();
            states.addState(new int[] { android.R.attr.state_focused },
                    pixel(fill, accent, shadow, CONTROL_RADIUS, 2));
            states.addState(new int[0], shape);
            shape = new RippleDrawable(ColorStateList.valueOf(ripple), states, null);
        }
        if (centered) {
            var layers = new android.graphics.drawable.LayerDrawable(new Drawable[]{shape, mark});
            layers.setLayerGravity(1, Gravity.CENTER);
            layers.setLayerSize(1, mark.getIntrinsicWidth(), mark.getIntrinsicHeight());
            shape = layers;
        }
        button.setBackground(shape);
        int inset = 4;
        button.setPadding(dp(inset), dp(5), dp(pending ? 24 : 4), dp(5));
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
        status.setTextColor(isError ? error : successText);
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

    /** Four-pixel grid, stepped bevel and copper corner rivets used by the shared paper panel. */
    private final class CopperPanel extends Drawable {
        private final PixelSurface outer, bevel, sheet;
        private final Paint paint = new Paint();
        private final boolean dark;

        CopperPanel(boolean dark) {
            this.dark = dark;
            outer = (PixelSurface) pixel(dark ? 0xff7b381b : 0xffd77e2f,
                    dark ? 0xff291315 : 0xff59260e, dark ? 0xff180e16 : 0xff68320f, 10, 4);
            bevel = (PixelSurface) pixel(dark ? 0xffa55124 : 0xffffc255,
                    dark ? 0xffd87434 : 0xffffedac, shadow, 8, 0);
            sheet = (PixelSurface) pixel(rowSurface, dark ? 0xff582c25 : 0xffa45423, shadow, 6, 0);
        }

        @Override public void draw(Canvas canvas) {
            Rect b = getBounds();
            if (b.width() < dp(24) || b.height() < dp(24)) return;
            outer.setBounds(b);
            outer.draw(canvas);
            bevel.setBounds(b.left + dp(3), b.top + dp(3), b.right - dp(3), b.bottom - dp(7));
            bevel.draw(canvas);
            sheet.setBounds(b.left + dp(8), b.top + dp(8), b.right - dp(8), b.bottom - dp(12));
            sheet.draw(canvas);
            rivet(canvas, b.left + dp(5), b.top + dp(5));
            rivet(canvas, b.right - dp(15), b.top + dp(5));
            rivet(canvas, b.left + dp(5), b.bottom - dp(19));
            rivet(canvas, b.right - dp(15), b.bottom - dp(19));
        }

        private void rivet(Canvas canvas, int x, int y) {
            paint.setColor(dark ? 0xff562417 : 0xff8c3d19);
            canvas.drawRect(x + dp(2), y, x + dp(8), y + dp(10), paint);
            canvas.drawRect(x, y + dp(2), x + dp(10), y + dp(8), paint);
            paint.setColor(dark ? 0xffdc8031 : 0xffe99b32);
            canvas.drawRect(x + dp(2), y + dp(2), x + dp(8), y + dp(8), paint);
            paint.setColor(dark ? 0xfff9b95b : 0xfffff0af);
            canvas.drawRect(x + dp(2), y + dp(2), x + dp(5), y + dp(5), paint);
        }

        @Override public void setAlpha(int alpha) {
            outer.setAlpha(alpha);
            bevel.setAlpha(alpha);
            sheet.setAlpha(alpha);
            invalidateSelf();
        }

        @Override public void setColorFilter(ColorFilter filter) {
            outer.setColorFilter(filter);
            bevel.setColorFilter(filter);
            sheet.setColorFilter(filter);
            paint.setColorFilter(filter);
            invalidateSelf();
        }

        @Override public int getOpacity() { return PixelFormat.TRANSLUCENT; }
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
