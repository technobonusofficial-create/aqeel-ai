package com.cybertitanium.myra;
import android.app.KeyguardManager;
import android.inputmethodservice.InputMethodService;
import android.text.InputType;
import android.view.*;
import android.view.inputmethod.*;
import android.widget.*;
import java.util.Locale;

/** Optional user-selected input method. No text-reading API, network transmission or logging. */
public final class MyraKeyboard extends InputMethodService {
    static volatile MyraKeyboard instance;
    private boolean caps=false,symbols=false;private LinearLayout keyboard;
    @Override public void onCreate(){super.onCreate();instance=this;}
    @Override public void onDestroy(){if(instance==this)instance=null;super.onDestroy();}
    @Override public View onCreateInputView(){keyboard=new LinearLayout(this);keyboard.setOrientation(LinearLayout.VERTICAL);keyboard.setBackgroundColor(0xFF091425);keyboard.setPadding(4,6,4,8);buildKeys();return keyboard;}
    private void buildKeys(){
        if(keyboard==null)return;keyboard.removeAllViews();
        for(String line:symbols?new String[]{"1234567890","@#$%&-+()","!?.,:;/'\""}:new String[]{"qwertyuiop","asdfghjkl","zxcvbnm"}){
            LinearLayout row=new LinearLayout(this);row.setOrientation(LinearLayout.HORIZONTAL);
            for(int i=0;i<line.length();i++){String key=String.valueOf(line.charAt(i));if(caps)key=key.toUpperCase(Locale.ROOT);final String value=key;add(row,value,1,()->manualText(value));}keyboard.addView(row);
        }
        LinearLayout row=new LinearLayout(this);add(row,"⇧",1,()->{caps=!caps;buildKeys();});add(row,symbols?"ABC":"123",1,()->{symbols=!symbols;buildKeys();});
        add(row,"Space",3,()->manualText(" "));add(row,"⌫",1,()->{InputConnection c=getCurrentInputConnection();if(c!=null)c.deleteSurroundingText(1,0);});
        add(row,"↵",1,this::manualEnter);add(row,"⌨",1,()->getSystemService(InputMethodManager.class).showInputMethodPicker());keyboard.addView(row);
    }
    private void add(LinearLayout row,String label,int weight,Runnable action){
        Button b=new Button(this);b.setAllCaps(false);b.setText(label);b.setTextSize(14);b.setTextColor(0xFFE1F3FF);b.setPadding(0,0,0,0);b.setMinWidth(0);b.setMinimumWidth(0);
        android.graphics.drawable.GradientDrawable bg=new android.graphics.drawable.GradientDrawable();bg.setColor(0xFF22354E);bg.setCornerRadius(8);b.setBackground(bg);
        int h=(int)(42*getResources().getDisplayMetrics().density);LinearLayout.LayoutParams p=new LinearLayout.LayoutParams(0,h,weight);p.setMargins(2,2,2,2);row.addView(b,p);b.setOnClickListener(v->action.run());
    }
    private void manualText(String value){InputConnection c=getCurrentInputConnection();if(c!=null)c.commitText(value,1);}
    private void manualEnter(){InputConnection c=getCurrentInputConnection();EditorInfo e=getCurrentInputEditorInfo();if(c==null||e==null)return;int a=e.imeOptions&EditorInfo.IME_MASK_ACTION;if(a==EditorInfo.IME_ACTION_NONE||a==EditorInfo.IME_ACTION_UNSPECIFIED){c.commitText("\n",1);}else c.performEditorAction(a);}
    static boolean safeEditor(String pkg,EditorInfo e){
        if(e==null||e.packageName==null||!e.packageName.equals(pkg)||(pkg.equals("com.cybertitanium.myra")&&!AutomationTestActivity.visible)||pkg.equals("android")||pkg.contains("permissioncontroller")||pkg.contains("packageinstaller")||pkg.startsWith("com.android.settings")||pkg.matches(".*(?:bank|wallet|payment|authenticator|password|security|bkash|nagad|rocket|upay|paypal|crypto|binance).*"))return false;
        int type=e.inputType,cls=type&InputType.TYPE_MASK_CLASS,v=type&InputType.TYPE_MASK_VARIATION;
        if(cls!=InputType.TYPE_CLASS_TEXT||v==InputType.TYPE_TEXT_VARIATION_PASSWORD||v==InputType.TYPE_TEXT_VARIATION_VISIBLE_PASSWORD||v==InputType.TYPE_TEXT_VARIATION_WEB_PASSWORD)return false;
        String hint=(String.valueOf(e.hintText)+" "+String.valueOf(e.fieldName)).toLowerCase(Locale.ROOT);
        return !hint.matches(".*(?:password|passcode|otp|pin_code|credit_card|cvv|verification_code|পাসওয়ার্ড|পাসওয়ার্ড).*");
    }
    private boolean allowed(String pkg){KeyguardManager k=getSystemService(KeyguardManager.class);return new Prefs(this).flag("direct_touch")&&(k==null||!k.isDeviceLocked())&&isInputViewShown()&&safeEditor(pkg,getCurrentInputEditorInfo());}
    boolean searchFocused(String pkg){return onUi(()->searchFocusedUi(pkg));}
    boolean searchFocusedUi(String pkg){EditorInfo e=getCurrentInputEditorInfo();return allowed(pkg)&&e!=null&&(e.imeOptions&EditorInfo.IME_MASK_ACTION)==EditorInfo.IME_ACTION_SEARCH;}
    boolean type(String pkg,String text,boolean replaceSearch){return onUi(()->typeUi(pkg,text,replaceSearch));}
    boolean typeUi(String pkg,String text,boolean replaceSearch){
        if(!allowed(pkg)||text.isEmpty()||text.length()>500)return false;InputConnection c=getCurrentInputConnection();if(c==null)return false;
        if(replaceSearch&&!c.performContextMenuAction(android.R.id.selectAll))return false;
        return c.commitText(text,1);
    }
    boolean submitSearch(String pkg){return onUi(()->submitSearchUi(pkg));}
    boolean submitSearchUi(String pkg){
        if(!allowed(pkg))return false;EditorInfo e=getCurrentInputEditorInfo();InputConnection c=getCurrentInputConnection();if(e==null||c==null)return false;
        int a=e.imeOptions&EditorInfo.IME_MASK_ACTION;
        // Never use SEND/DONE as a search action; only explicit Search or Go.
        return (a==EditorInfo.IME_ACTION_SEARCH||a==EditorInfo.IME_ACTION_GO)&&c.performEditorAction(a);
    }
    boolean onUi(java.util.concurrent.Callable<Boolean> work){
        if(android.os.Looper.myLooper()==android.os.Looper.getMainLooper())try{return work.call();}catch(Exception e){return false;}
        java.util.concurrent.FutureTask<Boolean> f=new java.util.concurrent.FutureTask<>(work);ControlLane.ui.post(f);
        try{return f.get(1200,java.util.concurrent.TimeUnit.MILLISECONDS);}catch(Exception e){f.cancel(false);return false;}
    }
}
