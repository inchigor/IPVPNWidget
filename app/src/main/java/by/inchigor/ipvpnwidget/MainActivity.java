package by.inchigor.ipvpnwidget;

import android.app.Activity;
import android.appwidget.AppWidgetManager;
import android.content.ComponentName;
import android.content.Intent;
import android.graphics.Color;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.os.Bundle;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.widget.Button;
import android.widget.CheckBox;
import android.widget.LinearLayout;
import android.widget.RadioButton;
import android.widget.RadioGroup;
import android.widget.ScrollView;
import android.widget.SeekBar;
import android.widget.TextView;

import java.text.SimpleDateFormat;
import java.util.Date;
import java.util.Locale;

public class MainActivity extends Activity {

    private static final float[] SCALES = {0.8f, 1.0f, 1.25f, 1.5f};

    private int widgetId = AppWidgetManager.INVALID_APPWIDGET_ID;
    private boolean configMode = false;
    private boolean loading = false;

    private IpInfo currentInfo;
    private WidgetSettings settings;

    private CheckBox cbStatus;
    private CheckBox cbIp;
    private CheckBox cbCountry;
    private CheckBox cbCity;
    private CheckBox cbFlag;
    private CheckBox cbLocal;
    private CheckBox cbBattery;
    private CheckBox cbUpdated;
    private RadioGroup rgFont;
    private RadioGroup rgBg;
    private RadioGroup rgTap;
    private RadioGroup rgTextColor;
    private SeekBar sbOpacity;
    private TextView tvOpacityValue;

    private LinearLayout previewBox;
    private TextView pvStatus;
    private TextView pvIp;
    private TextView pvCountry;
    private TextView pvLocal;
    private TextView pvBattery;
    private TextView pvUpdated;
    private TextView tvMeta;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);

        widgetId = getIntent().getIntExtra(
                AppWidgetManager.EXTRA_APPWIDGET_ID, AppWidgetManager.INVALID_APPWIDGET_ID);
        configMode = widgetId != AppWidgetManager.INVALID_APPWIDGET_ID;
        if (configMode) {
            Intent result = new Intent();
            result.putExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, widgetId);
            setResult(RESULT_CANCELED, result);
        }
        settings = WidgetSettings.load(this, widgetId);

        ScrollView scroll = new ScrollView(this);
        scroll.setBackgroundColor(Color.parseColor("#111111"));
        LinearLayout root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        int pad = dp(20);
        root.setPadding(pad, pad, pad, pad);
        scroll.addView(root, new ViewGroup.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));

        TextView title = text(
                configMode ? getString(R.string.widget_settings_title) : getString(R.string.app_name),
                24, Color.WHITE, true);
        root.addView(title, matchWrap());

        // Live preview, respects the same settings as the widget.
        previewBox = new LinearLayout(this);
        previewBox.setOrientation(LinearLayout.VERTICAL);
        previewBox.setGravity(Gravity.CENTER_HORIZONTAL);
        int pp = dp(14);
        previewBox.setPadding(pp, pp, pp, pp);
        pvStatus = text("-", 15, Color.WHITE, false);
        pvIp = text("-", 20, Color.WHITE, true);
        pvCountry = text("", 17, Color.WHITE, false);
        pvLocal = text("", 13, Color.parseColor("#E0E0E0"), false);
        pvBattery = text("", 13, Color.parseColor("#E0E0E0"), false);
        pvUpdated = text("", 11, Color.parseColor("#BDBDBD"), false);
        for (TextView child : new TextView[]{pvStatus, pvIp, pvCountry, pvLocal, pvBattery, pvUpdated}) {
            LinearLayout.LayoutParams lp = centerWrap();
            lp.topMargin = dp(3);
            child.setLayoutParams(lp);
            previewBox.addView(child);
        }
        LinearLayout.LayoutParams previewParams = matchWrap();
        previewParams.topMargin = dp(16);
        root.addView(previewBox, previewParams);

        tvMeta = text("", 13, Color.parseColor("#9E9E9E"), false);
        LinearLayout.LayoutParams metaParams = matchWrap();
        metaParams.topMargin = dp(10);
        root.addView(tvMeta, metaParams);

        addSectionLabel(root, R.string.section_show);

        cbStatus = check(R.string.show_status);
        cbIp = check(R.string.show_ip);
        cbCountry = check(R.string.show_country);
        cbCity = check(R.string.show_city);
        cbFlag = check(R.string.show_flag);
        cbLocal = check(R.string.show_local_ip);
        cbBattery = check(R.string.show_battery);
        cbUpdated = check(R.string.show_updated);
        for (CheckBox check : new CheckBox[]{
                cbStatus, cbIp, cbCountry, cbCity, cbFlag, cbLocal, cbBattery, cbUpdated}) {
            root.addView(check, matchWrap());
        }

        LinearLayout.LayoutParams bgLabelParams = matchWrap();
        bgLabelParams.topMargin = dp(16);
        root.addView(text(getString(R.string.bg_label), 18, Color.WHITE, true), bgLabelParams);

        rgBg = new RadioGroup(this);
        rgBg.addView(radio(200, getString(R.string.bg_none)));
        rgBg.addView(radio(201, getString(R.string.bg_plate)));
        rgBg.addView(radio(202, getString(R.string.bg_plate_frame)));
        root.addView(rgBg, matchWrap());

        tvOpacityValue = text(getString(R.string.opacity_label, settings.backgroundOpacity),
                15, Color.WHITE, false);
        LinearLayout.LayoutParams opacityLabelParams = matchWrap();
        opacityLabelParams.topMargin = dp(8);
        root.addView(tvOpacityValue, opacityLabelParams);

        sbOpacity = new SeekBar(this);
        sbOpacity.setMax(100);
        LinearLayout.LayoutParams sbParams = matchWrap();
        sbParams.topMargin = dp(4);
        root.addView(sbOpacity, sbParams);

        LinearLayout.LayoutParams fontLabelParams = matchWrap();
        fontLabelParams.topMargin = dp(16);
        root.addView(text(getString(R.string.font_label), 18, Color.WHITE, true), fontLabelParams);

        rgFont = new RadioGroup(this);
        rgFont.addView(radio(100, getString(R.string.font_small)));
        rgFont.addView(radio(101, getString(R.string.font_medium)));
        rgFont.addView(radio(102, getString(R.string.font_large)));
        rgFont.addView(radio(103, getString(R.string.font_huge)));
        root.addView(rgFont, matchWrap());

        LinearLayout.LayoutParams tapLabelParams = matchWrap();
        tapLabelParams.topMargin = dp(16);
        root.addView(text(getString(R.string.tap_label), 18, Color.WHITE, true), tapLabelParams);

        rgTap = new RadioGroup(this);
        rgTap.addView(radio(300, getString(R.string.tap_refresh)));
        rgTap.addView(radio(301, getString(R.string.tap_settings)));
        rgTap.addView(radio(302, getString(R.string.tap_wifi)));
        root.addView(rgTap, matchWrap());

        LinearLayout.LayoutParams colorLabelParams = matchWrap();
        colorLabelParams.topMargin = dp(16);
        root.addView(text(getString(R.string.text_color_label), 18, Color.WHITE, true), colorLabelParams);

        rgTextColor = new RadioGroup(this);
        rgTextColor.addView(radio(400, getString(R.string.text_white)));
        rgTextColor.addView(radio(401, getString(R.string.text_black)));
        root.addView(rgTextColor, matchWrap());

        Button refresh = new Button(this);
        refresh.setText(getString(R.string.refresh_ip));
        refresh.setOnClickListener(v -> refreshInfo(true));
        LinearLayout.LayoutParams refreshParams = matchWrap();
        refreshParams.topMargin = dp(20);
        root.addView(refresh, refreshParams);

        Button done = new Button(this);
        done.setText(getString(R.string.done));
        done.setOnClickListener(v -> {
            if (configMode) {
                Intent result = new Intent();
                result.putExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, widgetId);
                setResult(RESULT_OK, result);
            }
            finish();
        });
        LinearLayout.LayoutParams doneParams = matchWrap();
        doneParams.topMargin = dp(10);
        root.addView(done, doneParams);

        bindSettingsToUi();
        attachListeners();
        applyPreviewBackground(settings.backgroundOpacity);
        setContentView(scroll);
        IpRepository.registerNetworkCallback(this);
        refreshInfo(false);
    }

    private void addSectionLabel(LinearLayout root, int stringRes) {
        LinearLayout.LayoutParams params = matchWrap();
        params.topMargin = dp(20);
        root.addView(text(getString(stringRes), 18, Color.WHITE, true), params);
    }

    private RadioButton radio(int id, String label) {
        RadioButton radio = new RadioButton(this);
        radio.setId(id);
        radio.setText(label);
        radio.setTextSize(16);
        radio.setTextColor(Color.WHITE);
        return radio;
    }

    private int backgroundModeFromUi() {
        int checked = rgBg.getCheckedRadioButtonId();
        if (checked == 200) return WidgetSettings.BG_NONE;
        if (checked == 202) return WidgetSettings.BG_PLATE_FRAME;
        return WidgetSettings.BG_PLATE;
    }

    private void applyPreviewBackground(int opacityPercent) {
        int mode = backgroundModeFromUi();
        GradientDrawable drawable = new GradientDrawable();
        drawable.setShape(GradientDrawable.RECTANGLE);
        if (mode == WidgetSettings.BG_NONE) {
            drawable.setColor(Color.TRANSPARENT);
            drawable.setCornerRadius(0);
        } else {
            int alpha = Math.round(Math.max(0, Math.min(100, opacityPercent)) / 100f * 255);
            drawable.setColor(Color.argb(alpha, 0, 0, 0));
            drawable.setCornerRadius(dp(16));
            if (mode == WidgetSettings.BG_PLATE_FRAME) {
                drawable.setStroke(dp(1), Color.argb(89, 255, 255, 255));
            }
        }
        previewBox.setBackground(drawable);
        sbOpacity.setEnabled(mode != WidgetSettings.BG_NONE);
    }

    private void bindSettingsToUi() {
        loading = true;
        cbStatus.setChecked(settings.showStatus);
        cbIp.setChecked(settings.showPublicIp);
        cbCountry.setChecked(settings.showCountry);
        cbCity.setChecked(settings.showCity);
        cbFlag.setChecked(settings.showFlag);
        cbLocal.setChecked(settings.showLocalIp);
        cbBattery.setChecked(settings.showBattery);
        cbUpdated.setChecked(settings.showUpdated);
        int checkedRadio = 101;
        for (int i = 0; i < SCALES.length; i++) {
            if (Math.abs(SCALES[i] - settings.fontScale) < 0.01f) checkedRadio = 100 + i;
        }
        rgFont.check(checkedRadio);
        int checkedBg = settings.backgroundMode == WidgetSettings.BG_NONE ? 200
                : settings.backgroundMode == WidgetSettings.BG_PLATE_FRAME ? 202 : 201;
        rgBg.check(checkedBg);
        sbOpacity.setProgress(settings.backgroundOpacity);
        tvOpacityValue.setText(getString(R.string.opacity_label, settings.backgroundOpacity));
        rgTap.check(settings.tapAction == WidgetSettings.TAP_SETTINGS ? 301
                : settings.tapAction == WidgetSettings.TAP_WIFI_SETTINGS ? 302 : 300);
        rgTextColor.check(settings.textColorMode == WidgetSettings.TEXT_BLACK ? 401 : 400);
        loading = false;
    }

    private void attachListeners() {
        CheckBox.OnCheckedChangeListener listener = (button, checked) -> {
            if (!loading) applySettings();
        };
        cbStatus.setOnCheckedChangeListener(listener);
        cbIp.setOnCheckedChangeListener(listener);
        cbCountry.setOnCheckedChangeListener(listener);
        cbCity.setOnCheckedChangeListener(listener);
        cbFlag.setOnCheckedChangeListener(listener);
        cbLocal.setOnCheckedChangeListener(listener);
        cbBattery.setOnCheckedChangeListener(listener);
        cbUpdated.setOnCheckedChangeListener(listener);
        rgFont.setOnCheckedChangeListener((group, checkedId) -> {
            if (!loading) applySettings();
        });
        rgBg.setOnCheckedChangeListener((group, checkedId) -> {
            if (!loading) applySettings();
        });
        rgTap.setOnCheckedChangeListener((group, checkedId) -> {
            if (!loading) applySettings();
        });
        rgTextColor.setOnCheckedChangeListener((group, checkedId) -> {
            if (!loading) applySettings();
        });
        sbOpacity.setOnSeekBarChangeListener(new SeekBar.OnSeekBarChangeListener() {
            @Override
            public void onProgressChanged(SeekBar seekBar, int progress, boolean fromUser) {
                if (loading) return;
                tvOpacityValue.setText(getString(R.string.opacity_label, progress));
                applyPreviewBackground(progress);
            }

            @Override
            public void onStartTrackingTouch(SeekBar seekBar) {
            }

            @Override
            public void onStopTrackingTouch(SeekBar seekBar) {
                if (!loading) applySettings();
            }
        });
    }

    private void applySettings() {
        settings.showStatus = cbStatus.isChecked();
        settings.showPublicIp = cbIp.isChecked();
        settings.showCountry = cbCountry.isChecked();
        settings.showCity = cbCity.isChecked();
        settings.showFlag = cbFlag.isChecked();
        settings.showLocalIp = cbLocal.isChecked();
        settings.showBattery = cbBattery.isChecked();
        settings.showUpdated = cbUpdated.isChecked();
        int checkedRadio = rgFont.getCheckedRadioButtonId();
        if (checkedRadio >= 100 && checkedRadio < 100 + SCALES.length) {
            settings.fontScale = SCALES[checkedRadio - 100];
        }
        settings.backgroundMode = backgroundModeFromUi();
        settings.backgroundOpacity = sbOpacity.getProgress();
        int checkedTap = rgTap.getCheckedRadioButtonId();
        settings.tapAction = checkedTap == 301 ? WidgetSettings.TAP_SETTINGS
                : checkedTap == 302 ? WidgetSettings.TAP_WIFI_SETTINGS : WidgetSettings.TAP_REFRESH;
        settings.textColorMode = rgTextColor.getCheckedRadioButtonId() == 401
                ? WidgetSettings.TEXT_BLACK : WidgetSettings.TEXT_WHITE;

        if (configMode) {
            WidgetSettings.save(this, widgetId, settings);
        } else {
            // Launcher mode edits the defaults and every existing widget at once.
            WidgetSettings.save(this, AppWidgetManager.INVALID_APPWIDGET_ID, settings);
            AppWidgetManager manager = AppWidgetManager.getInstance(this);
            int[] ids = manager.getAppWidgetIds(new ComponentName(this, IpVpnWidgetProvider.class));
            for (int id : ids) WidgetSettings.save(this, id, settings);
        }
        showPreview();
        IpRepository.refreshAsync(this, false, null);
    }

    private void refreshInfo(boolean force) {
        IpRepository.refreshAsync(this, force, info -> runOnUiThread(() -> {
            currentInfo = info;
            showPreview();
        }));
    }

    private void showPreview() {
        if (currentInfo == null) return;
        IpInfo info = currentInfo;
        float scale = settings.fontScale;
        boolean darkText = settings.textColorMode == WidgetSettings.TEXT_BLACK;
        int mainColor = darkText ? Color.BLACK : Color.WHITE;
        int secondaryColor = darkText ? Color.parseColor("#333333") : Color.parseColor("#E0E0E0");
        int tertiaryColor = darkText ? Color.parseColor("#555555") : Color.parseColor("#BDBDBD");

        pvStatus.setText(info.statusLine(getString(R.string.no_network)));
        pvStatus.setTextSize(15 * scale);
        pvStatus.setTextColor(mainColor);
        pvStatus.setVisibility(settings.showStatus ? View.VISIBLE : View.GONE);

        pvIp.setText(info.ip);
        pvIp.setTextSize(20 * scale);
        pvIp.setTextColor(mainColor);
        pvIp.setVisibility(settings.showPublicIp ? View.VISIBLE : View.GONE);

        pvCountry.setText(info.countryLine(settings.showFlag, settings.showCity));
        pvCountry.setTextSize(17 * scale);
        pvCountry.setTextColor(mainColor);
        pvCountry.setVisibility(settings.showCountry ? View.VISIBLE : View.GONE);

        pvLocal.setText(info.localIp.isEmpty() ? ""
                : getString(R.string.local_ip_format, info.localIp));
        pvLocal.setTextSize(13 * scale);
        pvLocal.setTextColor(secondaryColor);
        pvLocal.setVisibility(settings.showLocalIp ? View.VISIBLE : View.GONE);

        pvBattery.setText(info.batteryLine(this));
        pvBattery.setTextSize(13 * scale);
        pvBattery.setTextColor(secondaryColor);
        pvBattery.setVisibility(settings.showBattery ? View.VISIBLE : View.GONE);

        pvUpdated.setText(info.updatedLine());
        pvUpdated.setTextSize(11 * scale);
        pvUpdated.setTextColor(tertiaryColor);
        pvUpdated.setVisibility(settings.showUpdated ? View.VISIBLE : View.GONE);

        applyPreviewBackground(settings.backgroundOpacity);

        String time = info.fetchedAt > 0
                ? new SimpleDateFormat("HH:mm:ss", Locale.getDefault()).format(new Date(info.fetchedAt))
                : "-";
        tvMeta.setText(getString(R.string.meta_source,
                        info.source.isEmpty() ? "-" : info.source,
                        info.stale ? getString(R.string.meta_cached) : "")
                + "\n" + getString(R.string.meta_updated, time)
                + "\n" + getString(R.string.meta_no_location));
    }

    private CheckBox check(int labelRes) {
        CheckBox box = new CheckBox(this);
        box.setText(getString(labelRes));
        box.setTextSize(16);
        box.setTextColor(Color.WHITE);
        return box;
    }

    private TextView text(String value, int sp, int color, boolean bold) {
        TextView view = new TextView(this);
        view.setText(value);
        view.setTextSize(sp);
        view.setTextColor(color);
        view.setGravity(Gravity.CENTER);
        if (bold) view.setTypeface(Typeface.DEFAULT, Typeface.BOLD);
        return view;
    }

    private LinearLayout.LayoutParams matchWrap() {
        return new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
    }

    private LinearLayout.LayoutParams centerWrap() {
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        lp.gravity = Gravity.CENTER_HORIZONTAL;
        return lp;
    }

    private int dp(int value) {
        return Math.round(value * getResources().getDisplayMetrics().density);
    }
}
