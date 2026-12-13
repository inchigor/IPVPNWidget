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
    private CheckBox cbFlag;
    private CheckBox cbLocal;
    private CheckBox cbBattery;
    private RadioGroup rgFont;
    private RadioGroup rgBg;
    private SeekBar sbOpacity;
    private TextView tvOpacityValue;

    private LinearLayout previewBox;
    private TextView pvStatus;
    private TextView pvIp;
    private TextView pvCountry;
    private TextView pvLocal;
    private TextView pvBattery;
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

        TextView title = text(configMode ? "Настройки виджета" : "IP и VPN", 24, Color.WHITE, true);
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
        for (TextView child : new TextView[]{pvStatus, pvIp, pvCountry, pvLocal, pvBattery}) {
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

        TextView displayLabel = text("Показывать:", 18, Color.WHITE, true);
        LinearLayout.LayoutParams labelParams = matchWrap();
        labelParams.topMargin = dp(20);
        root.addView(displayLabel, labelParams);

        cbStatus = check("Статус VPN / сети");
        cbIp = check("Публичный IP");
        cbCountry = check("Страну");
        cbFlag = check("Флаг страны");
        cbLocal = check("Локальный IP");
        cbBattery = check("Батарею");
        for (CheckBox check : new CheckBox[]{cbStatus, cbIp, cbCountry, cbFlag, cbLocal, cbBattery}) {
            root.addView(check, matchWrap());
        }

        TextView bgLabel = text("Фон виджета:", 18, Color.WHITE, true);
        LinearLayout.LayoutParams bgLabelParams = matchWrap();
        bgLabelParams.topMargin = dp(16);
        root.addView(bgLabel, bgLabelParams);

        rgBg = new RadioGroup(this);
        rgBg.addView(radio(200, "Прозрачный (без подложки)"));
        rgBg.addView(radio(201, "Плашка"));
        rgBg.addView(radio(202, "Плашка с рамкой"));
        root.addView(rgBg, matchWrap());

        tvOpacityValue = text("Прозрачность подложки: 60%", 15, Color.WHITE, false);
        LinearLayout.LayoutParams opacityLabelParams = matchWrap();
        opacityLabelParams.topMargin = dp(8);
        root.addView(tvOpacityValue, opacityLabelParams);

        sbOpacity = new SeekBar(this);
        sbOpacity.setMax(100);
        LinearLayout.LayoutParams sbParams = matchWrap();
        sbParams.topMargin = dp(4);
        root.addView(sbOpacity, sbParams);

        TextView fontLabel = text("Размер шрифта:", 18, Color.WHITE, true);
        LinearLayout.LayoutParams fontLabelParams = matchWrap();
        fontLabelParams.topMargin = dp(16);
        root.addView(fontLabel, fontLabelParams);

        rgFont = new RadioGroup(this);
        String[] names = {"Маленький", "Средний", "Большой", "Огромный"};
        for (int i = 0; i < SCALES.length; i++) {
            rgFont.addView(radio(100 + i, names[i]));
        }
        root.addView(rgFont, matchWrap());

        Button refresh = new Button(this);
        refresh.setText("Обновить IP");
        refresh.setOnClickListener(v -> refreshInfo(true));
        LinearLayout.LayoutParams refreshParams = matchWrap();
        refreshParams.topMargin = dp(20);
        root.addView(refresh, refreshParams);

        Button done = new Button(this);
        done.setText("Готово");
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
        refreshInfo(false);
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
        cbFlag.setChecked(settings.showFlag);
        cbLocal.setChecked(settings.showLocalIp);
        cbBattery.setChecked(settings.showBattery);
        int checkedRadio = 101;
        for (int i = 0; i < SCALES.length; i++) {
            if (Math.abs(SCALES[i] - settings.fontScale) < 0.01f) checkedRadio = 100 + i;
        }
        rgFont.check(checkedRadio);
        int checkedBg = settings.backgroundMode == WidgetSettings.BG_NONE ? 200
                : settings.backgroundMode == WidgetSettings.BG_PLATE_FRAME ? 202 : 201;
        rgBg.check(checkedBg);
        sbOpacity.setProgress(settings.backgroundOpacity);
        tvOpacityValue.setText("Прозрачность подложки: " + settings.backgroundOpacity + "%");
        loading = false;
    }

    private void attachListeners() {
        CheckBox.OnCheckedChangeListener listener = (button, checked) -> {
            if (!loading) applySettings();
        };
        cbStatus.setOnCheckedChangeListener(listener);
        cbIp.setOnCheckedChangeListener(listener);
        cbCountry.setOnCheckedChangeListener(listener);
        cbFlag.setOnCheckedChangeListener(listener);
        cbLocal.setOnCheckedChangeListener(listener);
        cbBattery.setOnCheckedChangeListener(listener);
        rgFont.setOnCheckedChangeListener((group, checkedId) -> {
            if (!loading) applySettings();
        });
        rgBg.setOnCheckedChangeListener((group, checkedId) -> {
            if (!loading) applySettings();
        });
        sbOpacity.setOnSeekBarChangeListener(new SeekBar.OnSeekBarChangeListener() {
            @Override
            public void onProgressChanged(SeekBar seekBar, int progress, boolean fromUser) {
                if (loading) return;
                tvOpacityValue.setText("Прозрачность подложки: " + progress + "%");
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
        settings.showFlag = cbFlag.isChecked();
        settings.showLocalIp = cbLocal.isChecked();
        settings.showBattery = cbBattery.isChecked();
        int checkedRadio = rgFont.getCheckedRadioButtonId();
        if (checkedRadio >= 100 && checkedRadio < 100 + SCALES.length) {
            settings.fontScale = SCALES[checkedRadio - 100];
        }
        settings.backgroundMode = backgroundModeFromUi();
        settings.backgroundOpacity = sbOpacity.getProgress();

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

        pvStatus.setText(info.statusLine());
        pvStatus.setTextSize(15 * scale);
        pvStatus.setVisibility(settings.showStatus ? View.VISIBLE : View.GONE);

        pvIp.setText(info.ip);
        pvIp.setTextSize(20 * scale);
        pvIp.setVisibility(settings.showPublicIp ? View.VISIBLE : View.GONE);

        pvCountry.setText(countryText(info, settings));
        pvCountry.setTextSize(17 * scale);
        pvCountry.setVisibility(settings.showCountry ? View.VISIBLE : View.GONE);

        pvLocal.setText(info.localIp.isEmpty() ? "" : "Локальный IP: " + info.localIp);
        pvLocal.setTextSize(13 * scale);
        pvLocal.setVisibility(settings.showLocalIp ? View.VISIBLE : View.GONE);

        pvBattery.setText(info.batteryLine());
        pvBattery.setTextSize(13 * scale);
        pvBattery.setVisibility(settings.showBattery ? View.VISIBLE : View.GONE);

        applyPreviewBackground(settings.backgroundOpacity);

        tvMeta.setText("Источник: " + (info.source.isEmpty() ? "-" : info.source)
                + (info.stale ? " (кэш)" : "")
                + "\nГеолокация не используется: ACCESS_FINE_LOCATION в манифесте нет.");
    }

    static String countryText(IpInfo info, WidgetSettings s) {
        String name = info.localizedCountryName();
        String flag = s.showFlag ? IpInfo.flagEmoji(info.countryCode) : "";
        if (!flag.isEmpty() && !name.isEmpty()) return flag + " " + name;
        if (!flag.isEmpty()) return flag;
        return name == null ? "" : name;
    }

    private CheckBox check(String label) {
        CheckBox box = new CheckBox(this);
        box.setText(label);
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
