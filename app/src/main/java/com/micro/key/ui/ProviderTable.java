package com.micro.key.ui;

import android.view.Gravity;
import android.view.View;
import android.widget.LinearLayout;
import android.widget.TextView;
import com.micro.key.R;
import android.widget.FrameLayout;
import android.widget.ImageView;
import android.widget.RadioButton;
import java.util.EnumMap;
import com.micro.key.domain.ProviderRules.Provider;
import com.micro.key.domain.ProviderRules.Role;

final class ProviderTable {
    private final MainActivity host;
    ProviderTable(MainActivity host) { this.host = host; }

    void attach(LinearLayout screen) {
        host.summaryCard.setOrientation(host.stackedChoices ? LinearLayout.VERTICAL : LinearLayout.HORIZONTAL);
        host.summaryCard.setGravity(Gravity.CENTER_VERTICAL);
        host.summaryCard.setBackground(host.pixel(host.surface, host.divider, host.shadow, 6, 0));
        host.summaryCard.setPadding(host.dp(8), host.dp(8), host.dp(8), host.dp(8));
        host.summaryCard.setMinimumHeight(host.dp(50));
        for (Role role : Role.values()) {
            host.options.put(role, new EnumMap<>(Provider.class));
            if (role == Role.PASSKEY && !host.stackedChoices) {
                View split = new View(host);
                split.setBackgroundColor(host.divider);
                LinearLayout.LayoutParams gap = new LinearLayout.LayoutParams(host.dp(1), host.dp(26));
                gap.setMargins(host.dp(8), 0, host.dp(8), 0);
                host.summaryCard.addView(split, gap);
            }
            LinearLayout row = new LinearLayout(host);
            row.setGravity(Gravity.CENTER_VERTICAL);
            String name = role == Role.AUTOFILL ? "填充" : "密钥";
            row.addView(host.label(name, 15, host.muted, true), new LinearLayout.LayoutParams(-2, -2));
            TextView current = host.label("读取中…", 16, host.text, true);
            current.setGravity(Gravity.CENTER);
            current.setPadding(host.dp(4), 0, 0, 0);
            row.addView(current, new LinearLayout.LayoutParams(0, -2, 1));
            host.currentLabels.put(role, current);
            host.summaryCard.addView(row, host.stackedChoices ? new LinearLayout.LayoutParams(-1, -2)
                    : new LinearLayout.LayoutParams(0, -2, 1));
        }

        if (!host.stackedChoices) {
            LinearLayout tableHead = new LinearLayout(host);
            tableHead.setGravity(Gravity.CENTER_VERTICAL);
            tableHead.addView(host.label("服务提供方", 15, host.muted, true),
                    new LinearLayout.LayoutParams(0, -2, 2));
            for (Role role : Role.values()) {
                TextView column = host.label(MainActivity.roleTitle(role), 15, host.text, true);
                column.setGravity(Gravity.CENTER);
                tableHead.addView(column, new LinearLayout.LayoutParams(0, -2, 1));
            }
            host.add(screen, tableHead, 8);
        }
        for (Provider provider : Provider.values()) {
            host.line(screen, 7);
            LinearLayout row = new LinearLayout(host);
            row.setOrientation(host.stackedChoices ? LinearLayout.VERTICAL : LinearLayout.HORIZONTAL);
            row.setGravity(Gravity.CENTER_VERTICAL);
            row.setBaselineAligned(false);
            LinearLayout titleArea = new LinearLayout(host);
            titleArea.setGravity(Gravity.CENTER_VERTICAL);
            ImageView marker = new ImageView(host);
            marker.setImageResource(switch (provider) {
                case BITWARDEN -> R.drawable.bitwarden;
                case GOOGLE -> R.drawable.google;
                case XIAOMI -> R.drawable.xiaomi;
            });
            marker.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_NO);
            titleArea.addView(marker, new LinearLayout.LayoutParams(host.dp(26), host.dp(26)));
            LinearLayout info = host.vertical();
            TextView title = host.label(provider == Provider.GOOGLE ? "Google" : provider.label(),
                    provider == Provider.XIAOMI ? 16 : 18, host.text, true);
            title.setAccessibilityHeading(true);
            host.add(info, title, 0);
            if (provider == Provider.GOOGLE) host.add(info, host.label("密码管理工具", 14, host.muted, false), 0);
            TextView missing = host.label("未安装", 15, host.muted, false);
            missing.setGravity(Gravity.CENTER);
            missing.setVisibility(View.GONE);
            host.missingLabels.put(provider, missing);
            LinearLayout.LayoutParams namePosition = new LinearLayout.LayoutParams(0, -2, 1);
            namePosition.setMarginStart(host.dp(5));
            titleArea.addView(info, namePosition);
            row.addView(titleArea, host.stackedChoices ? new LinearLayout.LayoutParams(-1, -2)
                    : new LinearLayout.LayoutParams(0, -2, 2));

            LinearLayout cells = new LinearLayout(host);
            cells.setBaselineAligned(false);
            cells.setOrientation(host.stackedChoices ? LinearLayout.VERTICAL : LinearLayout.HORIZONTAL);
            host.providerChoices.put(provider, cells);
            for (Role role : Role.values()) {
                RadioButton choice = new RadioButton(host) {
                    @Override
                    public void toggle() {
                        // Only a verified system value changes the checked state.
                    }
                };
                choice.setEnabled(false);
                choice.setGravity(Gravity.CENTER_VERTICAL);
                choice.setTextSize(12);
                choice.setText(host.stackedChoices ? MainActivity.roleTitle(role) : "");
                host.styleChoice(choice, false, false);
                choice.setOnClickListener(view -> host.update(role, provider));
                host.options.get(role).put(provider, choice);
                LinearLayout.LayoutParams cell = host.stackedChoices ? new LinearLayout.LayoutParams(-1, -2)
                        : new LinearLayout.LayoutParams(0, -2, 1);
                if (host.stackedChoices) cell.topMargin = host.dp(5);
                FrameLayout choiceFrame = new FrameLayout(host);
                choiceFrame.addView(choice, new FrameLayout.LayoutParams(-1, -2));
                cells.addView(choiceFrame, cell);
            }
            row.addView(cells, host.stackedChoices ? new LinearLayout.LayoutParams(-1, -2)
                    : new LinearLayout.LayoutParams(0, -2, 2));
            row.addView(missing, host.stackedChoices ? new LinearLayout.LayoutParams(-1, -2)
                    : new LinearLayout.LayoutParams(0, -2, 2));
            row.setMinimumHeight(host.dp(49));
            host.add(screen, row, 4);
        }
        host.line(screen, 7);
    }

}
