package com.cybertitanium.myra;
import android.app.KeyguardManager;
import android.content.*;
import android.os.*;
import android.view.accessibility.AccessibilityNodeInfo;
import java.util.*;
/** Bounded user-stated workflows. Never acts in a hidden app, guesses a recipient, or retries a Send tap. */
final class ForegroundTasks {
    final TouchService t;
    ForegroundTasks(TouchService service){t=service;}
    boolean active(String pkg,int token,int id){
        ProjectJobs.Job j=ProjectJobs.get(t,id);
        if(j==null||ProjectJobs.terminal(j.status))return false;
        KeyguardManager k=t.getSystemService(KeyguardManager.class);
        if(token!=t.searchGeneration||TouchService.instance!=t||!AutomationState.ready(t)||(k!=null&&k.isDeviceLocked())){
            end(id,ProjectJobs.INTERRUPTED,"Command stopped or replaced");return false;}
        return true;
    }
    void end(int id,String state,String note){ProjectJobs.update(t,id,state,note,true);t.report(note);}
    boolean set(AccessibilityNodeInfo field,String text,String pkg){
        if(field==null||field.isPassword())return false;
        if(field.getText()!=null&&!field.isShowingHintText()&&field.getText().length()>0&&!text.contentEquals(field.getText()))return false;
        Bundle args=new Bundle();args.putCharSequence(AccessibilityNodeInfo.ACTION_ARGUMENT_SET_TEXT_CHARSEQUENCE,text);
        field.performAction(AccessibilityNodeInfo.ACTION_CLICK);field.performAction(AccessibilityNodeInfo.ACTION_FOCUS);
        return field.performAction(AccessibilityNodeInfo.ACTION_SET_TEXT,args)||(MyraKeyboard.instance!=null&&MyraKeyboard.instance.type(pkg,text,false));
    }
    void plan(String pkg,String[] steps,int id){int token=++t.searchGeneration;t.handler.postDelayed(()->step(pkg,steps,id,token,0,0,null),650);}
    void step(String pkg,String[] steps,int id,int token,int index,int attempt,String verify){
        if(!active(pkg,token,id))return;
        AccessibilityNodeInfo root=t.actionRoot();boolean inApp=false;
        try{if(root!=null&&t.safeActive(root,pkg)){inApp=true;
            if(verify!=null){
                AccessibilityNodeInfo f=root.findFocus(AccessibilityNodeInfo.FOCUS_INPUT);
                boolean ok=false;if(f!=null)try{ok=f.getText()!=null&&verify.contentEquals(f.getText())&&!f.isShowingHintText()&&!f.isPassword();}finally{f.recycle();}
                if(!ok){if(attempt<5){t.handler.postDelayed(()->step(pkg,steps,id,token,index,attempt+1,verify),350);return;}end(id,ProjectJobs.FAILED,"Typed text could not be verified");return;}
            }
            if(index>=steps.length){end(id,ProjectJobs.UI_COMPLETE,"ধাপগুলোর click/scroll action গ্রহণ করেছে; লেখা যাচাই করা হয়েছে। ফলাফল স্ক্রিনে দেখুন।");return;}
            DirectCommand c=DirectCommand.parse(steps[index]);
            if(c==null){end(id,ProjectJobs.FAILED,"Unsupported step");return;}
            ProjectJobs.update(t,id,"Foreground step "+(index+1)+"/"+steps.length,"Executing explicit "+c.action,false);
            boolean ok=false;String nextVerify=null;
            if(c.action.equals("tap")){
                if(TouchTargets.blocked(c.label)){end(id,ProjectJobs.FAILED,"Sensitive or irreversible control; use manually");return;}
                int r=TouchTargets.tap(t,root,c.label,false,false);if(r<0){end(id,ProjectJobs.FAILED,"Multiple matching targets; choose exact one");return;}ok=r==1;
            }else if(c.action.equals("type")){
                AccessibilityNodeInfo f=root.findFocus(AccessibilityNodeInfo.FOCUS_INPUT);if(f!=null)try{if(t.isSafeField(f))ok=set(f,c.label,pkg);}finally{f.recycle();}nextVerify=c.label;
            }else if(c.action.equals("up")||c.action.equals("down")){
                int action=c.action.equals("down")?AccessibilityNodeInfo.ACTION_SCROLL_FORWARD:AccessibilityNodeInfo.ACTION_SCROLL_BACKWARD;
                ok=t.scrollNode(root,action)||t.gestureSequence(pkg,root.getWindowId(),c.action,token,1);
            }
            if(ok){final String check=nextVerify;t.handler.postDelayed(()->step(pkg,steps,id,token,index+1,0,check),850);return;}
        }}finally{if(root!=null)root.recycle();}
        if(attempt<15&&(inApp||index==0))t.handler.postDelayed(()->step(pkg,steps,id,token,index,attempt+1,verify),400);
        else end(id,ProjectJobs.FAILED,inApp?"নির্দিষ্ট ধাপটি শনাক্ত করা যায়নি।":"Target app no longer foreground");
    }
    void chat(String pkg,String recipient,String message,boolean post,int id,boolean current){int token=++t.searchGeneration;t.handler.postDelayed(()->chatStep(pkg,recipient,message,post,id,token,current?3:0,0),700);}
    void chatStep(String pkg,String recipient,String message,boolean post,int id,int token,int stage,int attempt){
        if(!active(pkg,token,id)||!new Prefs(t).flag("voice_send")){if(!ProjectJobs.terminal(ProjectJobs.get(t,id)==null?ProjectJobs.FAILED:ProjectJobs.get(t,id).status))end(id,ProjectJobs.INTERRUPTED,"Explicit chat voice send disabled");return;}
        AccessibilityNodeInfo root=t.actionRoot();
        try{if(root!=null&&t.safeActive(root,pkg)){
            if(stage==0){
                ProjectJobs.update(t,id,"Finding recipient","Search exact name",false);
                // Opening search only; no fuzzy contact matches.
                if(t.fillSearch(root,recipient,false)){later(pkg,recipient,message,post,id,token,2,0);return;}
                if(t.clickSearch(root)){later(pkg,recipient,message,post,id,token,1,0);return;}
            }
            if(stage==1&&t.fillSearch(root,recipient,true)){later(pkg,recipient,message,post,id,token,2,0);return;}
            if(stage==2){
                int r=TouchTargets.exactTextTap(t,root,recipient);
                if(r<0){end(id,ProjectJobs.FAILED,"একই নামে একাধিক ফলাফল; কোনো মেসেজ পাঠাইনি।");return;}
                if(r==1){later(pkg,recipient,message,post,id,token,3,0);return;}
            }
            if(stage==3||stage==4){
                boolean checked=recipient.isEmpty()?post&&t.channelComposer(root):t.recipientVisible(root,recipient,"",true);
                if(checked){
                    AccessibilityNodeInfo f=t.messageField(root);
                    if(f!=null)try{
                        if(post&&!t.channelComposer(root)){end(id,ProjectJobs.FAILED,"Telegram channel broadcast editor not confirmed");return;}
                        if(stage==3){if(set(f,message,pkg)){ProjectJobs.update(t,id,"Message entered","Exact text, verifying again",false);later(pkg,recipient,message,post,id,token,4,0);return;}
                            if(f.getText()!=null&&!f.isShowingHintText()&&f.getText().length()>0){end(id,ProjectJobs.FAILED,"Existing draft preserved; nothing sent");return;}}
                        else if(f.getText()!=null&&message.contentEquals(f.getText())&&!f.isShowingHintText()){
                            boolean sent=post?t.clickPost(root):t.clickSend(root);
                            if(sent){end(id,ProjectJobs.UI_SEND_TAPPED,"প্রাপক/চ্যানেল এবং লেখাটি যাচাই করা হয়েছে; Send/Post action গ্রহণ করেছে। ডেলিভারি আলাদাভাবে যাচাই করুন।");return;}
                        }
                    }finally{f.recycle();}
                }
            }
        }else if(stage>=3){end(id,ProjectJobs.INTERRUPTED,"App changed before sending; nothing sent");return;}
        }finally{if(root!=null)root.recycle();}
        if(attempt<16)later(pkg,recipient,message,post,id,token,stage,attempt+1);
        else end(id,ProjectJobs.FAILED,"প্রাপক, চ্যানেল বা মেসেজ ফিল্ড নিশ্চিত নয়। কিছু পাঠানো হয়নি।");
    }
    void later(String pkg,String name,String msg,boolean post,int id,int token,int stage,int attempt){t.handler.postDelayed(()->chatStep(pkg,name,msg,post,id,token,stage,attempt),450);}
}
