package com.micro.key.ui;

import android.view.Gravity;
import android.view.View;
import android.widget.LinearLayout;
import android.widget.TextView;
import com.micro.key.R;

final class PermissionsPage {
    private final MainActivity host;
    PermissionsPage(MainActivity host) { this.host = host; }

    void attach() {
        LinearLayout headingRow = new LinearLayout(host);
        headingRow.setGravity(Gravity.CENTER_VERTICAL);
        headingRow.addView(settingsHeadingRule(), new LinearLayout.LayoutParams(0, host.dp(2), 1));
        TextView heading = host.label("权限设置", 23, host.text, true);
        heading.setAccessibilityHeading(true);
        heading.setGravity(Gravity.CENTER);
        LinearLayout.LayoutParams location = new LinearLayout.LayoutParams(-2, -2);
        location.setMarginStart(host.dp(12));
        location.setMarginEnd(host.dp(12));
        headingRow.addView(heading, location);
        headingRow.addView(settingsHeadingRule(), new LinearLayout.LayoutParams(0, host.dp(2), 1));
        host.add(host.settingsPage, headingRow, 4);
        host.line(host.settingsPage, 8);
        LinearLayout service = new LinearLayout(host);
        service.setOrientation(host.stackedChoices ? LinearLayout.VERTICAL : LinearLayout.HORIZONTAL);
        service.setGravity(Gravity.CENTER_VERTICAL);
        host.permissionIcon(service, R.drawable.pixel_shield);
        LinearLayout serviceText = host.vertical();
        host.add(serviceText, host.label("Shizuku 服务", 18, host.text, true), 0);
        host.add(serviceText, host.label("用于切换系统凭据服务", 15, host.muted, false), 3);
        service.addView(serviceText, host.stackedChoices ? new LinearLayout.LayoutParams(-1, -2)
                : new LinearLayout.LayoutParams(0, -2, 1));
        host.serviceState = host.label("", 13, host.muted, true);
        host.serviceState.setAccessibilityLiveRegion(View.ACCESSIBILITY_LIVE_REGION_POLITE);
        host.add(serviceText, host.serviceState, 2);
        host.startServiceButton = host.actionButton("去启动", true);
        host.startServiceButton.setOnClickListener(v -> host.requestShizuku());
        if (host.stackedChoices) host.add(service, host.startServiceButton, 6);
        else service.addView(host.startServiceButton, new LinearLayout.LayoutParams(-2, -2));
        host.add(host.settingsPage, service, 14);
        host.line(host.settingsPage, 14);

        LinearLayout authorization = new LinearLayout(host);
        authorization.setOrientation(host.stackedChoices ? LinearLayout.VERTICAL : LinearLayout.HORIZONTAL);
        authorization.setGravity(Gravity.CENTER_VERTICAL);
        host.permissionIcon(authorization, R.drawable.pixel_lock);
        LinearLayout authorizationText = host.vertical();
        host.add(authorizationText, host.label("应用授权", 18, host.text, true), 0);
        host.permissionBadge = host.label("", 15, host.error, true);
        host.permissionBadge.setAccessibilityLiveRegion(View.ACCESSIBILITY_LIVE_REGION_POLITE);
        host.add(authorizationText, host.permissionBadge, 4);
        authorization.addView(authorizationText, host.stackedChoices ? new LinearLayout.LayoutParams(-1, -2)
                : new LinearLayout.LayoutParams(0, -2, 1));
        host.shizukuButton = host.actionButton("去授权", true);
        host.shizukuButton.setOnClickListener(view -> host.requestShizuku());
        if (host.stackedChoices) host.add(authorization, host.shizukuButton, 6);
        else {
            LinearLayout.LayoutParams action = new LinearLayout.LayoutParams(-2, -2);
            action.setMarginStart(host.dp(8));
            authorization.addView(host.shizukuButton, action);
        }
        host.add(host.settingsPage, authorization, 16);
        host.line(host.settingsPage, 16);

        TextView note = host.label("切换说明", 18, host.text, true);
        host.leadingIcon(note, R.drawable.pixel_key);
        host.add(host.settingsPage, note, 16);
        host.add(host.settingsPage, host.label("只切换系统首选服务，不读取密码内容。", 15, host.muted, false), 10);
        host.add(host.settingsPage, host.label("已有密码和通行密钥仍保存在原管理器中。", 15, host.muted, false), 6);
    }

    private View settingsHeadingRule() {
        View rule = new View(host);
        rule.setBackgroundColor(host.divider);
        rule.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_NO);
        return rule;
    }

}
