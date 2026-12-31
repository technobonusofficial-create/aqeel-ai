package com.cybertitanium.myra;

import android.app.Activity;
import android.os.*;
import android.graphics.Typeface;
import android.view.Gravity;
import android.view.inputmethod.EditorInfo;
import android.widget.*;
import android.content.Intent;

/** Isolated, local-only safe test area. Measures actual scrollY and search submission. */
public final class AutomationTestActivity extends Activity {
    static volatile boolean visible;
    static volatile AutomationTestActivity current;
    Ui ui; TextView connection,result,measurement,voiceRoute,foregroundInfo; EditText field; ScrollView list;
    final Handler main=new Handler(Looper.getMainLooper());
    int startY=0; boolean submitted=false,scrollTest=false,scrollUp=false,searchTest=false,videoTest=false;int selectedVideo=0;
    final Runnable refresh=new Runnable(){public void run(){
        if(!visible||current!=AutomationTestActivity.this)return;
        connection.setText(AutomationState.status(AutomationTestActivity.this));connection.setTextColor(AutomationState.ready(AutomationTestActivity.this)?0xFF87EDBD:Ui.BLUE);
        MyraService sv=MyraService.instance;
        TouchService touch=TouchService.instance;foregroundInfo.setText(touch==null?"Native worker disconnected":"Native worker connected · last window: "+touch.latestWindowPackage+(touch.pendingLaunchPackage.isEmpty()?"":" · opening "+touch.pendingLaunchPackage));
        voiceRoute.setText(sv==null?"Voice: not armed · return to home to activate":"Voice: "+sv.state+" · "+sv.lastRoute);
        if(scrollTest&&(scrollUp?list.getScrollY()<startY:list.getScrollY()>startY)){scrollTest=false;measurement.setText("✓ Scroll "+(scrollUp?"up":"down")+" verified · moved "+Math.abs(list.getScrollY()-startY)+" px");}
        if(videoTest&&selectedVideo==1){videoTest=false;measurement.setText("✓ Video tap verified · test card opened");}
        if(searchTest&&submitted&&"AQEEL test".equals(field.getText().toString())){searchTest=false;measurement.setText("✓ Search verified · text entered and submitted");}
        main.postDelayed(this,150);
    }};
    @Override public void onCreate(Bundle b){super.onCreate(b);ui=new Ui(this);AutomationState.initialize(this);
        LinearLayout page=ui.vertical();page.setPadding(ui.dp(20),ui.dp(24),ui.dp(20),ui.dp(20));page.setBackground(ui.gradient(new int[]{0xFF06101C,0xFF132945},0,0));setContentView(page);
        if(android.os.Build.VERSION.SDK_INT>=35)page.setOnApplyWindowInsetsListener((v,i)->{android.graphics.Insets inset=i.getInsets(android.view.WindowInsets.Type.systemBars()|android.view.WindowInsets.Type.displayCutout());v.setPadding(ui.dp(20)+inset.left,ui.dp(20)+inset.top,ui.dp(20)+inset.right,ui.dp(20)+inset.bottom);return i;});
        TextView title=ui.text("Control check",25,Ui.WHITE);title.setTypeface(Typeface.create("sans-serif-medium",0));page.addView(title);
        ui.gap(page,8);connection=ui.text("",13,Ui.BLUE);page.addView(connection);voiceRoute=ui.text("",11,Ui.MUTED);page.addView(voiceRoute);foregroundInfo=ui.text("",11,Ui.MUTED);page.addView(foregroundInfo);
        ui.gap(page,8);page.addView(ui.text("No Gemini key required. Test the same Android touch engine used by other apps.",12,Ui.MUTED));
        ui.gap(page,10);page.addView(ui.pill("Enable Android Accessibility",()->AutomationState.open(this)));
        LinearLayout buttons=ui.row();buttons.addView(ui.pill("Scroll down",()->testScroll(false)),new LinearLayout.LayoutParams(0,ui.dp(45),1));buttons.addView(ui.pill("Test search",this::testSearch),new LinearLayout.LayoutParams(0,ui.dp(45),1));page.addView(buttons);page.addView(ui.pill("Scroll up",()->testScroll(true)));page.addView(ui.pill("Test video tap",this::testVideo));page.addView(ui.pill("Test app launch · Settings",this::testLaunch));
        result=ui.text("Waiting for a test",12,Ui.BLUE);page.addView(result);measurement=ui.text("",13,0xFF9CEBC4);page.addView(measurement);ui.gap(page,10);
        LinearLayout bar=ui.row();field=new EditText(this);field.setSingleLine();field.setTextSize(14);field.setTextColor(Ui.WHITE);field.setHintTextColor(Ui.MUTED);field.setHint("Search test");field.setImeOptions(EditorInfo.IME_ACTION_SEARCH);field.setContentDescription("Search test field");bar.addView(field,new LinearLayout.LayoutParams(0,ui.dp(48),1));
        Button search=new Button(this);search.setText("Search");search.setContentDescription("Search");search.setOnClickListener(v->submitSearch());bar.addView(search);page.addView(bar);
        field.setOnEditorActionListener((v,id,event)->{if(id==EditorInfo.IME_ACTION_SEARCH){submitSearch();return true;}return false;});
        list=new ScrollView(this);LinearLayout items=ui.vertical();list.addView(items);for(int n=1;n<=55;n++){TextView row=ui.text(n<=3?"Video thumbnail "+n:"Test item "+n,16,Ui.WHITE);if(n<=3){final int index=n;row.setContentDescription("Video thumbnail "+n);row.setOnClickListener(v->{selectedVideo=index;measurement.setText("✓ Test video "+index+" selected");});row.setClickable(true);}row.setGravity(Gravity.CENTER_VERTICAL);row.setPadding(ui.dp(16),0,0,0);row.setBackground(ui.shape(0xFF172B42,12,0xFF243F59));items.addView(row,new LinearLayout.LayoutParams(-1,ui.dp(58)));ui.gap(items,5);}
        page.addView(list,new LinearLayout.LayoutParams(-1,0,1));page.addView(ui.pill("Back to AQEEL AI",this::finish));page.setFocusableInTouchMode(true);page.requestFocus();
    }
    void submitSearch(){submitted=true;((android.view.inputmethod.InputMethodManager)getSystemService(INPUT_METHOD_SERVICE)).hideSoftInputFromWindow(field.getWindowToken(),0);field.clearFocus();}
    void testScroll(boolean up){if(!AutomationState.ready(this)){report(AutomationState.problem(this));return;}scrollTest=true;scrollUp=up;searchTest=false;videoTest=false;startY=list.getScrollY();
        if(up){list.scrollTo(0,ui.dp(250));startY=list.getScrollY();}else if(startY>0){list.scrollTo(0,0);startY=0;}measurement.setText("Checking actual list movement…");
        main.postDelayed(()->{TouchService t=TouchService.instance;if(t!=null&&visible)ControlLane.submit(this,new DirectCommand(up?"up":"down",""),this::report);},250);
        main.postDelayed(()->{if(scrollTest){scrollTest=false;measurement.setText("Not verified · list position did not change");}},2500);
    }
    void testSearch(){if(!AutomationState.ready(this)){report(AutomationState.problem(this));return;}scrollTest=false;searchTest=true;videoTest=false;submitted=false;field.setText("");measurement.setText("Checking field and Search action…");
        main.postDelayed(()->{TouchService t=TouchService.instance;if(t!=null&&visible)ControlLane.submit(this,new DirectCommand("search","AQEEL test"),this::report);},250);
        main.postDelayed(()->{if(searchTest){searchTest=false;measurement.setText("Not verified · search text or submission missing");}},6500);
    }
    void testVideo(){
        if(!AutomationState.ready(this)){report(AutomationState.problem(this));return;}
        scrollTest=false;searchTest=false;videoTest=true;selectedVideo=0;
        ((android.view.inputmethod.InputMethodManager)getSystemService(INPUT_METHOD_SERVICE)).hideSoftInputFromWindow(field.getWindowToken(),0);field.clearFocus();list.scrollTo(0,0);
        measurement.setText("Checking actual video card tap…");
        main.postDelayed(()->{TouchService t=TouchService.instance;if(t!=null&&visible)ControlLane.submit(this,new DirectCommand("video_index","1"),this::report);},450);
        main.postDelayed(()->{if(videoTest){videoTest=false;measurement.setText("Not verified · test video card not opened");}},3000);
    }
    void testLaunch(){
        if(!AutomationState.ready(this)){report(AutomationState.problem(this));return;}
        measurement.setText("Opening Android Settings through the same app launcher…");
        ControlLane.submit(this,new DirectCommand("open_app","Settings"),this::report);
    }
    void report(String text){if(result!=null)result.setText(text);}
    @Override protected void onResume(){super.onResume();current=this;visible=true;main.post(refresh);if(!TouchService.lastResult.isEmpty())report(TouchService.lastResult);}
    @Override protected void onPause(){visible=false;if(current==this)current=null;main.removeCallbacksAndMessages(null);super.onPause();}
}
