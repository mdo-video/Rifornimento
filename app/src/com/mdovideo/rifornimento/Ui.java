package com.mdovideo.rifornimento;

import android.app.Activity;
import android.app.Dialog;
import android.content.Context;
import android.content.res.ColorStateList;
import android.graphics.Color;
import android.graphics.Typeface;
import android.graphics.drawable.ColorDrawable;
import android.graphics.drawable.Drawable;
import android.graphics.drawable.GradientDrawable;
import android.graphics.drawable.RippleDrawable;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.view.Window;
import android.view.WindowManager;
import android.widget.Button;
import android.widget.EditText;
import android.widget.FrameLayout;
import android.widget.ImageButton;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.Switch;
import android.app.AlertDialog;
import android.content.DialogInterface;
import android.text.InputType;
import android.widget.Toast;
import android.widget.TextView;

import java.util.Locale;

/**
 * Componenti in stile Material 3 (tema scuro) costruiti sui soli widget di Android.
 * Da Android 12 i colori principali seguono lo sfondo del telefono (Material You).
 */
final class Ui {

    static final int FILLED = 0;
    static final int TONAL = 1;
    static final int OUTLINED = 2;
    static final int TEXT_ONLY = 3;

    static final int SURFACE = Color.parseColor("#111318");
    static final int CONTAINER = Color.parseColor("#1D2024");
    static final int CONTAINER_HIGH = Color.parseColor("#282A2F");
    static final int CONTAINER_HIGHEST = Color.parseColor("#33353A");
    static final int TEXT = Color.parseColor("#E2E2E9");
    static final int MUTED = Color.parseColor("#C4C6D0");
    static final int OUTLINE = Color.parseColor("#8E9099");
    static final int OUTLINE_VARIANT = Color.parseColor("#44474E");
    static final int DANGER = Color.parseColor("#FFB4AB");

    static int ACCENT = Color.parseColor("#A8C7FA");
    static int ON_ACCENT = Color.parseColor("#062E6F");
    static int PRIMARY_CONTAINER = Color.parseColor("#0842A0");
    static int ON_PRIMARY_CONTAINER = Color.parseColor("#D3E3FD");
    static int SECONDARY_CONTAINER = Color.parseColor("#3E4759");
    static int ON_SECONDARY_CONTAINER = Color.parseColor("#DAE2F9");

    private Ui() { }

    static void init(Context c) {
        ACCENT = dynamic(c, "system_accent1_200", ACCENT);
        ON_ACCENT = dynamic(c, "system_accent1_800", ON_ACCENT);
        PRIMARY_CONTAINER = dynamic(c, "system_accent1_700", PRIMARY_CONTAINER);
        ON_PRIMARY_CONTAINER = dynamic(c, "system_accent1_100", ON_PRIMARY_CONTAINER);
        SECONDARY_CONTAINER = dynamic(c, "system_accent2_700", SECONDARY_CONTAINER);
        ON_SECONDARY_CONTAINER = dynamic(c, "system_accent2_100", ON_SECONDARY_CONTAINER);
    }

    private static int dynamic(Context c, String name, int fallback) {
        int id = c.getResources().getIdentifier(name, "color", "android");
        return id == 0 ? fallback : c.getResources().getColor(id, null);
    }

    static int dp(Context c, int v) {
        return Math.round(v * c.getResources().getDisplayMetrics().density);
    }

    // ---------- Struttura di pagina ----------

    static final class Page {
        FrameLayout root;
        LinearLayout bar;
        TextView title;
        LinearLayout content;
        LinearLayout bottom;

        ImageButton action(int icon, String description, View.OnClickListener l) {
            ImageButton b = iconButton(bar.getContext(), icon, description, MUTED);
            b.setOnClickListener(l);
            bar.addView(b);
            return b;
        }
    }

    /** Barra in alto, contenuto scorrevole e barra in basso. Se back è true c'è la freccia. */
    static Page page(final Activity a, String title, boolean back) {
        init(a);
        Page p = new Page();
        p.root = new FrameLayout(a);
        p.root.setBackgroundColor(SURFACE);
        LinearLayout column = column(a);
        p.root.addView(column, new FrameLayout.LayoutParams(-1, -1));

        p.bar = row(a);
        p.bar.setPadding(dp(a, 4), dp(a, 2), dp(a, 4), dp(a, 2));
        p.bar.setMinimumHeight(dp(a, 56));
        if (back) {
            ImageButton b = iconButton(a, R.drawable.i_back, "Indietro", TEXT);
            b.setOnClickListener(new View.OnClickListener() {
                public void onClick(View v) {
                    a.onBackPressed();
                }
            });
            p.bar.addView(b);
        }
        p.title = text(a, title, back ? 21 : 24, TEXT);
        p.title.setTypeface(medium());
        p.title.setSingleLine(true);
        p.title.setEllipsize(android.text.TextUtils.TruncateAt.END);
        p.title.setPadding(dp(a, back ? 4 : 12), 0, dp(a, 8), 0);
        p.bar.addView(p.title, new LinearLayout.LayoutParams(0, -2, 1));
        column.addView(p.bar, new LinearLayout.LayoutParams(-1, -2));

        ScrollView scroll = new ScrollView(a);
        p.content = column(a);
        p.content.setPadding(dp(a, 12), dp(a, 4), dp(a, 12), dp(a, 20));
        scroll.setClipToPadding(false);
        scroll.setFillViewport(true);
        scroll.addView(p.content);
        column.addView(scroll, new LinearLayout.LayoutParams(-1, 0, 1));

        p.bottom = row(a);
        p.bottom.setBackgroundColor(CONTAINER);
        p.bottom.setPadding(dp(a, 12), dp(a, 8), dp(a, 12), dp(a, 8));
        p.bottom.setVisibility(View.GONE);
        column.addView(p.bottom, new LinearLayout.LayoutParams(-1, -2));

        a.setContentView(p.root);
        return p;
    }

    static void navigation(final Activity a, LinearLayout parent, int selected) {
        LinearLayout nav=row(a);
        nav.setGravity(Gravity.CENTER);
        String[] names={"Home","Storico","Impostazioni"};
        int[] icons={R.drawable.i_home,R.drawable.i_history,R.drawable.i_settings};
        for(int i=0;i<names.length;i++){
            final int dest=i;
            LinearLayout item=column(a);
            item.setGravity(Gravity.CENTER);
            item.setMinimumHeight(dp(a,60));
            item.setPadding(0,dp(a,3),0,dp(a,3));
            ImageView image=new ImageView(a);
            image.setImageResource(icons[i]);
            image.setColorFilter(i==selected?ON_SECONDARY_CONTAINER:MUTED);
            image.setScaleType(ImageView.ScaleType.CENTER);
            if(i==selected)image.setBackground(shape(a,SECONDARY_CONTAINER,20));
            item.addView(image,new LinearLayout.LayoutParams(dp(a,64),dp(a,32)));
            TextView label=text(a,names[i],12,i==selected?TEXT:MUTED);
            if(i==selected)label.setTypeface(medium());
            label.setGravity(Gravity.CENTER);
            item.addView(label,new LinearLayout.LayoutParams(-1,-2));
            item.setContentDescription(names[i]+(i==selected?", selezionato":""));
            item.setFocusable(true);
            item.setBackground(ripple(null,shape(a,Color.WHITE,16)));
            item.setOnClickListener(new View.OnClickListener(){public void onClick(View view){
                if(dest==selected)return;
                Class<?> target=dest==0?MainActivity.class:dest==1?HistoryActivity.class:SettingsActivity.class;
                android.content.Intent intent=new android.content.Intent(a,target);
                if(dest==0)intent.addFlags(android.content.Intent.FLAG_ACTIVITY_CLEAR_TOP|android.content.Intent.FLAG_ACTIVITY_SINGLE_TOP);
                a.startActivity(intent);
                if(!(a instanceof MainActivity))a.finish();
            }});
            nav.addView(item,new LinearLayout.LayoutParams(0,-2,1));
        }
        parent.addView(nav,new LinearLayout.LayoutParams(-1,-2));
    }

    static LinearLayout column(Context c) {
        LinearLayout l = new LinearLayout(c);
        l.setOrientation(LinearLayout.VERTICAL);
        return l;
    }

    static LinearLayout row(Context c) {
        LinearLayout l = new LinearLayout(c);
        l.setOrientation(LinearLayout.HORIZONTAL);
        l.setGravity(Gravity.CENTER_VERTICAL);
        return l;
    }

    static LinearLayout.LayoutParams wide(Context c, int topDp) {
        LinearLayout.LayoutParams p = new LinearLayout.LayoutParams(-1, -2);
        p.topMargin = dp(c, topDp);
        return p;
    }

    // ---------- Testi, schede, forme ----------

    static TextView text(Context c, String s, int sp, int color) {
        TextView t = new TextView(c);
        t.setText(s);
        t.setTextSize(sp);
        t.setTextColor(color);
        t.setIncludeFontPadding(false);
        return t;
    }

    static Typeface medium() {
        return Typeface.create("sans-serif-medium", Typeface.NORMAL);
    }

    /** Titolo di sezione. */
    static TextView label(Context c, String s) {
        TextView t = text(c, s, 14, ACCENT);
        t.setTypeface(medium());
        t.setPadding(dp(c, 4), dp(c, 10), 0, dp(c, 6));
        return t;
    }

    static GradientDrawable shape(Context c, int color, int radiusDp) {
        GradientDrawable g = new GradientDrawable();
        g.setColor(color);
        g.setCornerRadius(dp(c, radiusDp));
        return g;
    }

    static Drawable ripple(Drawable content, Drawable mask) {
        return new RippleDrawable(ColorStateList.valueOf(0x33FFFFFF), content, mask);
    }

    static LinearLayout card(Context c) {
        LinearLayout l = column(c);
        int p = dp(c, 16);
        l.setPadding(p, p, p, p);
        l.setBackground(shape(c, CONTAINER, 16));
        return l;
    }

    static void clickable(View v) {
        Context c = v.getContext();
        v.setClickable(true);
        v.setBackground(ripple(shape(c, CONTAINER, 16), shape(c, Color.WHITE, 16)));
    }

    // ---------- Pulsanti, chip, icone ----------

    static Button button(Context c, String s, int style) {
        Button b = new Button(c);
        b.setText(s);
        b.setAllCaps(false);
        b.setTextSize(14);
        b.setTypeface(medium());
        b.setStateListAnimator(null);
        int fill = style == FILLED ? ACCENT : style == TONAL ? SECONDARY_CONTAINER : Color.TRANSPARENT;
        GradientDrawable bg = shape(c, fill, 24);
        if (style == OUTLINED) bg.setStroke(dp(c, 1), OUTLINE);
        b.setBackground(ripple(bg, shape(c, Color.WHITE, 24)));
        b.setTextColor(style == FILLED ? ON_ACCENT : style == TONAL ? ON_SECONDARY_CONTAINER : ACCENT);
        b.setMinHeight(dp(c, 48));
        b.setMinimumHeight(dp(c, 48));
        b.setPadding(dp(c, 24), dp(c, 8), dp(c, 24), dp(c, 8));
        return b;
    }

    static void icon(Button b, int icon) {
        Context c = b.getContext();
        Drawable d = c.getDrawable(icon).mutate();
        d.setTint(b.getCurrentTextColor());
        d.setBounds(0, 0, dp(c, 18), dp(c, 18));
        b.setCompoundDrawables(d, null, null, null);
        b.setCompoundDrawablePadding(dp(c, 8));
    }

    static ImageButton iconButton(Context c, int icon, String description, int tint) {
        ImageButton b = new ImageButton(c);
        b.setImageResource(icon);
        b.setColorFilter(tint);
        b.setContentDescription(description);
        b.setBackground(ripple(null, shape(c, Color.WHITE, 24)));
        b.setScaleType(ImageView.ScaleType.CENTER);
        b.setLayoutParams(new LinearLayout.LayoutParams(dp(c, 48), dp(c, 48)));
        return b;
    }

    static TextView chip(Context c, String s, boolean selected) {
        TextView t = text(c, s, 14, selected ? ON_SECONDARY_CONTAINER : MUTED);
        t.setTypeface(medium());
        t.setGravity(Gravity.CENTER);
        t.setMinHeight(dp(c, 44));
        t.setPadding(dp(c, 16), dp(c, 4), dp(c, 16), dp(c, 4));
        GradientDrawable bg = shape(c, selected ? SECONDARY_CONTAINER : Color.TRANSPARENT, 8);
        if (!selected) bg.setStroke(dp(c, 1), OUTLINE_VARIANT);
        t.setBackground(ripple(bg, shape(c, Color.WHITE, 8)));
        t.setClickable(true);
        t.setFocusable(true);
        return t;
    }

    /** Targa disegnata come una targa. */
    static TextView plate(Context c, String s) {
        TextView t = text(c, s, 18, Color.parseColor("#111111"));
        t.setTypeface(Typeface.create(Typeface.MONOSPACE, Typeface.BOLD));
        t.setPadding(dp(c, 10), dp(c, 2), dp(c, 10), dp(c, 2));
        GradientDrawable bg = shape(c, Color.parseColor("#F4F4F4"), 6);
        bg.setStroke(dp(c, 2), Color.parseColor("#2C5AA0"));
        t.setBackground(bg);
        return t;
    }

    /** Immagine con angoli arrotondati; se bitmap è null mostra l'icona. */
    static ImageView picture(Context c, android.graphics.Bitmap bitmap, int icon, int radiusDp) {
        ImageView v = new ImageView(c);
        v.setBackground(shape(c, CONTAINER_HIGHEST, radiusDp));
        v.setClipToOutline(true);
        if (bitmap != null) {
            v.setImageBitmap(bitmap);
            v.setScaleType(ImageView.ScaleType.CENTER_CROP);
        } else {
            v.setImageResource(icon);
            v.setColorFilter(OUTLINE);
            v.setScaleType(ImageView.ScaleType.CENTER);
        }
        return v;
    }

    // ---------- Campo di testo ----------

    /** Campo "filled" con etichetta; trailing (facoltativo) sta a destra. */
    static LinearLayout field(Context c, String label, EditText input, View trailing) {
        LinearLayout box = row(c);
        box.setBackground(shape(c, CONTAINER_HIGHEST, 12));
        box.setPadding(dp(c, 16), dp(c, 8), dp(c, 8), dp(c, 4));
        LinearLayout inner = column(c);
        final TextView name = text(c, label, 12, MUTED);
        inner.addView(name);
        input.setBackground(null);
        input.setPadding(0, dp(c, 4), 0, dp(c, 6));
        input.setTextColor(TEXT);
        input.setHintTextColor(OUTLINE);
        input.setSingleLine(true);
        input.setOnFocusChangeListener(new View.OnFocusChangeListener() {
            public void onFocusChange(View v, boolean focus) {
                name.setTextColor(focus ? ACCENT : MUTED);
            }
        });
        inner.addView(input, new LinearLayout.LayoutParams(-1, -2));
        box.addView(inner, new LinearLayout.LayoutParams(0, -2, 1));
        if (trailing != null) box.addView(trailing);
        return box;
    }


    // ---------- Impostazioni (liste Material 3) ----------

    /** Titolo di sezione delle impostazioni. */
    static void section(LinearLayout parent, String title) {
        TextView t = label(parent.getContext(), title);
        t.setPadding(dp(parent.getContext(), 16), dp(parent.getContext(), 20), 0, dp(parent.getContext(), 8));
        parent.addView(t);
    }

    /** Riga con icona in un cerchio, titolo, descrizione e (facoltativo) un elemento a destra. */
    static LinearLayout settingRow(Context c, int icon, String headline, String supporting, int tint,
                                   View trailing, View.OnClickListener l) {
        LinearLayout r = row(c);
        r.setMinimumHeight(dp(c, 64));
        r.setPadding(dp(c, 16), dp(c, 10), dp(c, 16), dp(c, 10));
        r.setBackground(ripple(shape(c,CONTAINER,16), shape(c, Color.WHITE, 16)));
        if (l != null) {
            r.setClickable(true);
            r.setOnClickListener(l);
        }
        ImageView i = new ImageView(c);
        i.setImageResource(icon);
        i.setColorFilter(tint == DANGER ? DANGER : ON_SECONDARY_CONTAINER);
        i.setScaleType(ImageView.ScaleType.CENTER);
        i.setBackground(shape(c, tint == DANGER ? Color.parseColor("#5C2B27") : SECONDARY_CONTAINER, 20));
        r.addView(i, new LinearLayout.LayoutParams(dp(c, 40), dp(c, 40)));
        LinearLayout mid = column(c);
        mid.setPadding(dp(c, 16), 0, dp(c, 8), 0);
        TextView h = text(c, headline, 16, tint == DANGER ? DANGER : TEXT);
        mid.addView(h);
        if (supporting != null && supporting.length() > 0) {
            TextView sp = text(c, supporting, 13, MUTED);
            sp.setPadding(0, dp(c, 2), 0, 0);
            mid.addView(sp);
        }
        r.addView(mid, new LinearLayout.LayoutParams(0, -2, 1));
        if (trailing != null) r.addView(trailing);
        return r;
    }

    /** Interruttore in stile Material 3. */
    static Switch toggle(Context c, boolean on) {
        Switch sw = new Switch(c);
        sw.setChecked(on);
        sw.setClickable(false);
        sw.setFocusable(false);
        int[][] states = {{android.R.attr.state_checked}, {}};
        sw.setThumbTintList(new ColorStateList(states, new int[]{ON_ACCENT, OUTLINE}));
        sw.setTrackTintList(new ColorStateList(states, new int[]{ACCENT, CONTAINER_HIGHEST}));
        return sw;
    }

    interface NumberCallback {
        void onNumber(double value);
    }

    /** Dialogo con un campo numerico. Accetta virgola e punto. */
    static void askNumber(final Activity a, String title, String message, String label, String current,
                          final double max, final NumberCallback cb) {
        final EditText input = new EditText(a);
        input.setInputType(InputType.TYPE_CLASS_NUMBER | InputType.TYPE_NUMBER_FLAG_DECIMAL);
        input.setText(current);
        input.setSelection(0, input.getText().length());
        LinearLayout box = column(a);
        box.setPadding(dp(a, 24), dp(a, 8), dp(a, 24), 0);
        if (message != null) {
            TextView m = text(a, message, 14, MUTED);
            m.setPadding(0, 0, 0, dp(a, 16));
            box.addView(m);
        }
        box.addView(field(a, label, input, null), new LinearLayout.LayoutParams(-1, -2));
        final AlertDialog dlg = new AlertDialog.Builder(a)
                .setTitle(title)
                .setView(box)
                .setNegativeButton("Annulla", null)
                .setPositiveButton("Salva", new DialogInterface.OnClickListener() {
                    public void onClick(DialogInterface d, int w) {
                        double v;
                        try {
                            v = Double.parseDouble(input.getText().toString().trim().replace(',', '.'));
                        } catch (NumberFormatException e) {
                            Toast.makeText(a, "Numero non valido", Toast.LENGTH_SHORT).show();
                            return;
                        }
                        if (v <= 0 || v > max) {
                            Toast.makeText(a, "Numero non valido", Toast.LENGTH_SHORT).show();
                            return;
                        }
                        cb.onNumber(v);
                    }
                })
                .create();
        // La tastiera numerica si apre da sola, senza toccare il campo.
        input.requestFocus();
        dlg.show();
        if(dlg.getWindow()!=null)dlg.getWindow().setSoftInputMode(android.view.WindowManager.LayoutParams.SOFT_INPUT_STATE_VISIBLE);
    }

    static void askRefuel(final Activity a, final NumberCallback cb) {
        final StringBuilder amount = new StringBuilder();
        final LinearLayout box = column(a);
        box.setPadding(dp(a,20),dp(a,12),dp(a,20),dp(a,20));
        TextView heading = text(a,"Ho fatto rifornimento",22,TEXT);
        heading.setGravity(android.view.Gravity.CENTER);
        box.addView(heading);
        TextView hint = text(a,"Quanto hai speso?",14,MUTED);
        hint.setGravity(android.view.Gravity.CENTER);
        box.addView(hint,wide(a,6));
        final TextView display = text(a,"0 €",38,TEXT);
        display.setGravity(android.view.Gravity.CENTER);
        display.setPadding(0,dp(a,14),0,dp(a,14));
        display.setBackground(shape(a,CONTAINER_HIGHEST,20));
        box.addView(display,wide(a,16));
        final android.widget.ScrollView scroll=new android.widget.ScrollView(a);
        scroll.addView(box);
        final AlertDialog dialog = new AlertDialog.Builder(a).setView(scroll).create();
        final Button save = button(a,"Registra rifornimento",FILLED);
        save.setEnabled(false);
        String[] keys={"1","2","3","4","5","6","7","8","9",",","0","⌫"};
        for(int i=0;i<4;i++){
            LinearLayout line=row(a);
            for(int j=0;j<3;j++){
                final String key=keys[i*3+j];
                Button b=button(a,key,TONAL);
                b.setTextSize(24);
                if(key.equals("⌫"))b.setContentDescription("Cancella ultima cifra");
                LinearLayout.LayoutParams lp=new LinearLayout.LayoutParams(0,dp(a,52),1);
                lp.setMargins(dp(a,3),0,dp(a,3),0);
                line.addView(b,lp);
                b.setOnClickListener(new View.OnClickListener(){public void onClick(View view){
                    if(key.equals("⌫")){if(amount.length()>0)amount.deleteCharAt(amount.length()-1);}
                    else if(key.equals(",")){if(amount.indexOf(",")<0){if(amount.length()==0)amount.append("0");amount.append(",");}}
                    else if(amount.length()<7 && (amount.indexOf(",")<0 || amount.length()-amount.indexOf(",")<=2)){
                        if(amount.toString().equals("0"))amount.setLength(0);
                        amount.append(key);
                    }
                    display.setText((amount.length()==0?"0":amount.toString())+" €");
                    double n=0;try{n=Double.parseDouble(amount.toString().replace(',','.'));}catch(Exception ignored){}
                    save.setEnabled(n>0&&n<=500);
                }});
            }
            box.addView(line,wide(a,6));
        }
        box.addView(save,wide(a,16));
        save.setOnClickListener(new View.OnClickListener(){public void onClick(View view){
            double n;try{n=Double.parseDouble(amount.toString().replace(',','.'));}catch(Exception e){return;}
            if(n>0&&n<=500){dialog.dismiss();cb.onNumber(n);}
        }});
        Button cancel=button(a,"Annulla",TEXT_ONLY);
        box.addView(cancel,wide(a,4));
        cancel.setOnClickListener(new View.OnClickListener(){public void onClick(View view){dialog.dismiss();}});
        dialog.show();
    }

    static String initialCaps(String s) {
        return s.length() == 0 ? s : s.substring(0, 1).toUpperCase(Locale.ITALIAN) + s.substring(1);
    }
}
