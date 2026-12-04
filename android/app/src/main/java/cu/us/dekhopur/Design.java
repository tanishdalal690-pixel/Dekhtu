package cu.us.dekhopur;

import android.animation.ValueAnimator;
import android.content.Context;
import android.content.res.ColorStateList;
import android.graphics.Color;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.graphics.drawable.RippleDrawable;
import android.os.Build;
import android.provider.Settings;
import android.text.InputFilter;
import android.text.InputType;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.widget.ArrayAdapter;
import android.widget.EditText;
import android.widget.FrameLayout;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.Spinner;
import android.widget.TextView;

import com.bumptech.glide.Glide;
import com.bumptech.glide.load.engine.DiskCacheStrategy;
import com.bumptech.glide.load.resource.drawable.DrawableTransitionOptions;

import java.util.List;

final class Design {
    static final int MATCH = ViewGroup.LayoutParams.MATCH_PARENT;
    static final int WRAP = ViewGroup.LayoutParams.WRAP_CONTENT;
    static final int WHITE = 0xfff7f4f7;
    static final int MUTED = 0xffbcbac5;
    static final int STROKE = 0x2bffffff;
    static final int BLACK = 0xff09090d;
    final Context context;
    boolean doom;

    Design(Context context) {
        this.context = context;
    }

    int accent() { return doom ? 0xff9deab9 : 0xffff728b; }
    int primary() { return doom ? 0xff34573e : 0xffe50935; }
    int background() { return doom ? 0xff050605 : BLACK; }
    int panel() { return doom ? 0xff15241a : 0xff1b1a21; }

    int dp(float value) {
        return Math.round(context.getResources().getDisplayMetrics().density * value);
    }

    boolean motion() {
        if (Build.VERSION.SDK_INT >= 26) return ValueAnimator.areAnimatorsEnabled();
        return Settings.Global.getFloat(context.getContentResolver(),
                Settings.Global.ANIMATOR_DURATION_SCALE, 1) != 0;
    }

    GradientDrawable fill(int color, int radius) {
        return gradient(color, color, radius, 0);
    }

    GradientDrawable gradient(int top, int bottom, int radius, int stroke) {
        GradientDrawable result = new GradientDrawable(GradientDrawable.Orientation.TL_BR, new int[]{top, bottom});
        result.setCornerRadius(dp(radius));
        if (stroke != 0) result.setStroke(dp(1), stroke);
        return result;
    }

    GradientDrawable vertical(int top, int bottom, int radius) {
        GradientDrawable result = new GradientDrawable(GradientDrawable.Orientation.TOP_BOTTOM, new int[]{top, bottom});
        result.setCornerRadius(dp(radius));
        return result;
    }

    GradientDrawable radial(int center, int edge, float centerX, float centerY, int radius) {
        GradientDrawable result = gradient(center, edge, 0, 0);
        result.setGradientType(GradientDrawable.RADIAL_GRADIENT);
        result.setGradientRadius(dp(radius));
        result.setGradientCenter(centerX, centerY);
        return result;
    }

    TextView text(String value, int size, int color, boolean bold) {
        TextView result = new TextView(context);
        result.setIncludeFontPadding(false);
        result.setText(value);
        result.setTextColor(color);
        result.setTextSize(size);
        result.setTypeface(Typeface.create("sans-serif", bold ? Typeface.BOLD : Typeface.NORMAL));
        result.setLineSpacing(dp(3), 1);
        return result;
    }

    TextView heading(String value, int size) {
        TextView result = text(value, size, WHITE, true);
        result.setLetterSpacing(-.035f);
        return result;
    }

    TextView eyebrow(String value) {
        TextView result = text(value, 11, accent(), true);
        result.setLetterSpacing(.18f);
        return result;
    }

    TextView paragraph(String value) { return text(value, 14, MUTED, false); }

    LinearLayout column() {
        LinearLayout result = new LinearLayout(context);
        result.setOrientation(LinearLayout.VERTICAL);
        return result;
    }

    LinearLayout row() {
        LinearLayout result = new LinearLayout(context);
        result.setOrientation(LinearLayout.HORIZONTAL);
        result.setGravity(Gravity.CENTER_VERTICAL);
        return result;
    }

    ScrollView scroll(View child) {
        ScrollView result = new ScrollView(context);
        result.setClipToPadding(false);
        result.setFillViewport(true);
        result.setVerticalScrollBarEnabled(false);
        result.addView(child, new ScrollView.LayoutParams(MATCH, WRAP));
        return result;
    }

    void pad(View view, int left, int top, int right, int bottom) {
        view.setPadding(dp(left), dp(top), dp(right), dp(bottom));
    }

    void add(LinearLayout parent, View child, int gap) {
        LinearLayout.LayoutParams params = new LinearLayout.LayoutParams(MATCH, WRAP);
        params.topMargin = dp(gap);
        parent.addView(child, params);
    }

    void centered(LinearLayout parent, View child, int width, int height, int gap) {
        LinearLayout.LayoutParams params = new LinearLayout.LayoutParams(
                width < 0 ? width : dp(width), height < 0 ? height : dp(height));
        params.gravity = Gravity.CENTER_HORIZONTAL;
        params.topMargin = dp(gap);
        parent.addView(child, params);
    }

    TextView button(String title, Runnable action) {
        return action(title, WHITE, 0x12ffffff, 12, action);
    }

    TextView primary(String title, Runnable action) {
        TextView result = action(title, Color.WHITE, primary(), 12, action);
        result.setBackground(new RippleDrawable(ColorStateList.valueOf(0x35ffffff),
                gradient(primary(), doom ? 0xff294433 : 0xffb90b30, 12, 0), fill(Color.WHITE, 12)));
        return result;
    }

    TextView action(String label, int color, int background, int radius, Runnable handler) {
        TextView result = text(label, 14, color, true);
        result.setGravity(Gravity.CENTER);
        result.setMinHeight(dp(48));
        pad(result, 13, 10, 13, 10);
        result.setBackground(new RippleDrawable(ColorStateList.valueOf(0x25ffffff),
                gradient(background, background, radius, background == 0 ? 0 : STROKE), fill(Color.WHITE, radius)));
        result.setOnClickListener(view -> handler.run());
        result.setFocusable(true);
        result.setAccessibilityDelegate(new View.AccessibilityDelegate() {
            @Override public void onInitializeAccessibilityNodeInfo(View host, android.view.accessibility.AccessibilityNodeInfo info) {
                super.onInitializeAccessibilityNodeInfo(host, info);
                info.setClassName(android.widget.Button.class.getName());
            }
        });
        return result;
    }

    EditText field(String hint, String value, int maxLength, boolean multiline) {
        EditText field = new EditText(context);
        field.setTextColor(WHITE);
        field.setHintTextColor(0xff9c97a4);
        field.setTextSize(16);
        field.setHint(hint);
        field.setText(value);
        field.setSingleLine(!multiline);
        if (multiline) {
            field.setInputType(InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_FLAG_MULTI_LINE
                    | InputType.TYPE_TEXT_FLAG_CAP_SENTENCES);
            field.setMinLines(3);
            field.setGravity(Gravity.TOP);
        }
        if (maxLength > 0) field.setFilters(new InputFilter[]{new InputFilter.LengthFilter(maxLength)});
        field.setBackground(gradient(0x09ffffff, 0x09ffffff, 12, STROKE));
        field.setOnFocusChangeListener((view, focus) -> field.setBackground(
                gradient(0x09ffffff, 0x09ffffff, 12, focus ? accent() : STROKE)));
        pad(field, 14, 14, 14, 14);
        return field;
    }

    EditText field(LinearLayout layout, String label, String hint, String value, int max, boolean multiline) {
        TextView caption = text(label, 13, WHITE, true);
        EditText input = field(hint, value, max, multiline);
        input.setId(View.generateViewId());
        caption.setLabelFor(input.getId());
        add(layout, caption, 16);
        add(layout, input, 7);
        return input;
    }

    Spinner selector(List<String> labels) {
        Spinner view = new Spinner(context, Spinner.MODE_DROPDOWN);
        ArrayAdapter<String> adapter = new ArrayAdapter<>(context, android.R.layout.simple_spinner_item, labels);
        adapter.setDropDownViewResource(android.R.layout.simple_spinner_dropdown_item);
        view.setAdapter(adapter);
        view.setBackground(gradient(panel(), panel(), 10, STROKE));
        view.setPopupBackgroundDrawable(fill(panel(), 8));
        view.setMinimumHeight(dp(48));
        pad(view, 12, 5, 10, 5);
        return view;
    }

    Spinner seasonSelector(List<String> labels) {
        Spinner view = selector(labels);
        android.graphics.drawable.Drawable chevron = context.getDrawable(R.drawable.ic_chevron);
        if (chevron != null) {
            chevron.setTint(accent());
            android.graphics.drawable.LayerDrawable background = new android.graphics.drawable.LayerDrawable(
                    new android.graphics.drawable.Drawable[]{gradient(0xff242427, 0xff17171b, 11, STROKE), chevron});
            background.setLayerSize(1, dp(18), dp(18));
            background.setLayerGravity(1, Gravity.END | Gravity.CENTER_VERTICAL);
            background.setLayerInsetEnd(1, dp(13));
            view.setBackground(background);
        }
        view.setMinimumHeight(dp(42));
        pad(view, 12, 4, 34, 4);
        return view;
    }

    ImageView icon(int resource, int tint) {
        ImageView result = new ImageView(context);
        result.setImageResource(resource);
        if (tint != 0) result.setColorFilter(tint);
        return result;
    }

    ImageView image(int radius) {
        ImageView result = new ImageView(context);
        result.setScaleType(ImageView.ScaleType.CENTER_CROP);
        result.setBackground(fill(panel(), radius));
        result.setClipToOutline(radius > 0);
        result.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_NO);
        return result;
    }

    void image(ImageView view, String source, String fallback, int width, int height) {
        Object model = source.isEmpty() ? null : source;
        var glide = Glide.with(view);
        var request = glide.load(model).diskCacheStrategy(DiskCacheStrategy.ALL)
                .override(dp(width), dp(height)).centerCrop();
        if (!fallback.isEmpty() && !fallback.equals(source)) {
            request.error(glide.load(fallback).diskCacheStrategy(DiskCacheStrategy.ALL)
                    .override(dp(width), dp(height)).centerCrop());
        }
        if (width >= 300 && motion()) request = request.transition(DrawableTransitionOptions.withCrossFade(175));
        request.into(view);
    }

    void enter(View view, int delay) {
        if (!motion()) return;
        view.setAlpha(0);
        view.setTranslationY(dp(12));
        view.animate().alpha(1).translationY(0).setStartDelay(delay).setDuration(400).start();
    }

    FrameLayout.LayoutParams frame(int width, int height, int gravity) {
        return new FrameLayout.LayoutParams(width < 0 ? width : dp(width),
                height < 0 ? height : dp(height), gravity);
    }
}
