package com.cybertitanium.myra;

import android.graphics.Rect;
import android.view.accessibility.AccessibilityNodeInfo;
import java.util.*;

/** Local-only visible-node target resolution. Never use guessed coordinates or an unknown target. */
final class TouchTargets {
    static String norm(String s){return TargetNames.norm(s);}
    static String label(String raw){return TargetNames.label(raw);}
    static boolean blocked(String raw){
        String s=norm(raw);
        if(TargetNames.navigationException(s))return false;
        return s.matches(".*(?:\\b(?:delete|erase|wipe|reset|uninstall|purchase|buy|pay|payment|transfer|withdraw|deposit|subscribe|checkout|order|confirm|allow|permission|grant|password|passcode|pin|otp|login|sign in|sign out|logout|send|submit|post|publish|share|install|report|block|remove account)\\b|ডিলিট|মুছে|আনইনস্টল|রিসেট|পেমেন্ট|পাঠান|পাঠাও|সেন্ড|টাকা|পাসওয়ার্ড|পাসওয়ার্ড|অনুমতি|অ্যালাউ|লগইন|লগ আউট|কিনুন|কনফার্ম|পাবলিশ|পোস্ট).*");
    }
    static final class Candidate {
        final AccessibilityNodeInfo node;final Rect bounds; final int score;
        Candidate(AccessibilityNodeInfo n,Rect b,int s){node=AccessibilityNodeInfo.obtain(n);bounds=new Rect(b);score=s;}
        void close(){node.recycle();}
    }
    static String text(AccessibilityNodeInfo n){return n.getText()==null?"":n.getText().toString();}
    static String desc(AccessibilityNodeInfo n){return n.getContentDescription()==null?"":n.getContentDescription().toString();}
    static String id(AccessibilityNodeInfo n){return n.getViewIdResourceName()==null?"":n.getViewIdResourceName();}
    static boolean visible(AccessibilityNodeInfo n){return n.isVisibleToUser()&&n.isEnabled()&&!n.isPassword()&&!n.isEditable();}
    static boolean sameCard(Rect a,Rect b){
        Rect z=new Rect(a);if(!z.intersect(b))return false;
        long intersection=(long)z.width()*z.height(),small=Math.min((long)a.width()*a.height(),(long)b.width()*b.height());
        return small>0&&intersection*100>=small*75;
    }
    static void offer(List<Candidate> all,AccessibilityNodeInfo n,Rect bounds,int score){
        for(int i=0;i<all.size();i++){Candidate old=all.get(i);if(sameCard(old.bounds,bounds)&&Math.abs(old.bounds.centerX()-bounds.centerX())<Math.max(12,Math.min(old.bounds.width(),bounds.width())*.4)&&Math.abs(old.bounds.centerY()-bounds.centerY())<Math.max(12,Math.min(old.bounds.height(),bounds.height())*.4)){
            if(score>old.score){old.close();all.set(i,new Candidate(n,bounds,score));}return;
        }}
        all.add(new Candidate(n,bounds,score));
    }
    static List<Candidate> find(AccessibilityNodeInfo root,String target,boolean videoTitle,boolean submit){
        String wanted=label(target);ArrayList<Candidate> all=new ArrayList<>();
        if(wanted.isEmpty()||(!submit&&blocked(wanted)))return all;
        Rect screen=new Rect();root.getBoundsInScreen(screen);
        ArrayDeque<AccessibilityNodeInfo> q=new ArrayDeque<>();q.add(AccessibilityNodeInfo.obtain(root));int count=0;long deadline=android.os.SystemClock.elapsedRealtime()+2100;
        try{while(!q.isEmpty()&&count++<1200&&android.os.SystemClock.elapsedRealtime()<deadline){AccessibilityNodeInfo n=q.removeFirst();try{
            if(n.isVisibleToUser()&&n.isEnabled()&&!n.isPassword()&&(!n.isEditable()||(!submit&&!videoTitle))){
                String tx=text(n),ds=desc(n),resource=id(n),a=label(tx),b=label(ds);
                String hint=n.getHintText()==null?"":n.getHintText().toString();
                int score=TargetNames.score(wanted,tx,resource,ds,hint,videoTitle);
                if(submit&&(wanted.equals("send")||wanted.equals("submit"))&&(a.matches("send|send message|submit|পাঠান")||b.matches("send|send message|submit|পাঠান")||resource.matches(".*:id/(?:send|send_button|send_message_button|submit_button)")))score=130;
                boolean sensitive=blocked(a)||blocked(b)||blocked(TargetNames.resource(resource));
                if(TargetNames.navigationException(wanted)&&score>=100)sensitive=false;
                if(score>0&&(submit||(videoTitle?!blocked(TargetNames.resource(resource))&&!resource.toLowerCase(Locale.ROOT).matches(".*(?:menu|overflow|share|like|comment|subscribe|ad_badge).*"):!sensitive))){
                    Rect r=new Rect();n.getBoundsInScreen(r);
                    if(!r.isEmpty()&&r.intersect(screen)&&r.width()>2&&r.height()>2&&!(r.width()>screen.width()*.95&&r.height()>screen.height()*.75)){
                        if(n.isClickable())score+=5;
                        offer(all,n,r,score);
                    }
                }
            }
            for(int i=0;i<n.getChildCount();i++){AccessibilityNodeInfo c=n.getChild(i);if(c!=null)q.add(c);}
        }finally{n.recycle();}}}finally{while(!q.isEmpty())q.removeFirst().recycle();}
        all.sort((a,b)->Integer.compare(b.score,a.score));return all;
    }
    static int tap(TouchService t,AccessibilityNodeInfo root,String target,boolean videoTitle,boolean submit){
        List<Candidate> list=find(root,target,videoTitle,submit);
        try{
            if(list.isEmpty())return 0;
            Candidate best=list.get(0);
            if(list.size()>1&&list.get(1).score>=best.score-8)return -1;
            return (submit?t.touchVisible(best.node):(videoTitle?t.tapBounded(best.node):t.touchVisible(best.node)))?1:0;
        }finally{for(Candidate c:list)c.close();}
    }
    static int exactTextTap(TouchService t,AccessibilityNodeInfo root,String name){
        String wanted=norm(name);if(wanted.isEmpty()||blocked(wanted))return 0;ArrayList<Candidate> matches=new ArrayList<>();
        Rect screen=new Rect();root.getBoundsInScreen(screen);ArrayDeque<AccessibilityNodeInfo> q=new ArrayDeque<>();q.add(AccessibilityNodeInfo.obtain(root));int seen=0;
        try{while(!q.isEmpty()&&seen++<850){AccessibilityNodeInfo n=q.removeFirst();try{
            if(visible(n)&&(norm(text(n)).equals(wanted)||norm(desc(n)).equals(wanted))){Rect r=new Rect();n.getBoundsInScreen(r);if(!r.isEmpty()&&r.intersect(screen))offer(matches,n,r,n.isClickable()?110:100);}
            for(int i=0;i<n.getChildCount();i++){AccessibilityNodeInfo c=n.getChild(i);if(c!=null)q.add(c);}
        }finally{n.recycle();}}if(matches.size()!=1)return matches.isEmpty()?0:-1;return t.touchVisible(matches.get(0).node)?1:0;
        }finally{while(!q.isEmpty())q.removeFirst().recycle();for(Candidate c:matches)c.close();}
    }
    static boolean exists(AccessibilityNodeInfo root,String target){List<Candidate> list=find(root,target,false,false);try{return !list.isEmpty();}finally{for(Candidate c:list)c.close();}}
    static int video(TouchService t,AccessibilityNodeInfo root,int number){
        Rect screen=new Rect();root.getBoundsInScreen(screen);
        ArrayList<Candidate> list=new ArrayList<>();ArrayDeque<AccessibilityNodeInfo> q=new ArrayDeque<>();q.add(AccessibilityNodeInfo.obtain(root));int count=0;long deadline=android.os.SystemClock.elapsedRealtime()+1600;
        try{while(!q.isEmpty()&&count++<800&&android.os.SystemClock.elapsedRealtime()<deadline){AccessibilityNodeInfo n=q.removeFirst();try{
            if(visible(n)){
                String meta=(id(n)+" "+desc(n)+" "+text(n)).toLowerCase(Locale.ROOT);
                boolean evidence=meta.matches(".*(?:thumbnail|video_card|video_tile|video_item|video_title|video_renderer|video_content|video_thumbnail|video preview|play video|watch video|video preview image|video thumb|video result|video_preview|video_result|compact_video|video_with_context|video_list_item|video_row|reel_item|reel_renderer|rich_item|shorts_thumbnail|media_thumbnail|watch_video|watch now|(?:ভিডিও|video).*(?:views|ভিউ|দেখা হয়েছে|দেখা হয়েছে|minutes|seconds)|[0-9.,]+[kKmM]? views|[0-9]+:[0-5][0-9]|[0-9০-৯]+ (?:minutes?|seconds?|মিনিট|সেকেন্ড)).*");
                boolean excluded=meta.matches(".*(?:ad_badge|sponsored|advertisement|menu_button|overflow|like_button|comment_button|share_button|player_control|channel_avatar|play_pause|search_result_container).*");
                Rect r=new Rect();n.getBoundsInScreen(r);
                if(evidence&&!excluded&&!blocked(id(n))&&!r.isEmpty()&&r.intersect(screen)&&r.width()>=screen.width()*.3&&r.height()>=screen.height()*.035&&r.height()<=screen.height()*.65){
                    int score=(n.isClickable()?20:0)+(meta.contains("thumbnail")?32:0)+(meta.contains("video_card")?15:0)+(desc(n).length()>15?8:0);
                    AccessibilityNodeInfo owner=null;AccessibilityNodeInfo parent=n.getParent();
                    for(int depth=0;parent!=null&&depth<4;depth++){
                        AccessibilityNodeInfo next=null;boolean selected=false;
                        try{
                            Rect bounds=new Rect();parent.getBoundsInScreen(bounds);
                            if(parent.isVisibleToUser()&&parent.isEnabled()&&parent.isClickable()&&!parent.isPassword()&&!parent.isEditable()&&bounds.intersect(screen)&&bounds.width()>=screen.width()*.3&&bounds.height()<=screen.height()*.65&&!blocked(desc(parent)+" "+text(parent)+" "+id(parent))){
                                owner=AccessibilityNodeInfo.obtain(parent);r=bounds;selected=true;
                            }else next=parent.getParent();
                        }finally{parent.recycle();}
                        parent=next;if(selected)break;
                    }
                    if(parent!=null)parent.recycle();
                    try{offer(list,owner==null?n:owner,r,score+(owner!=null?25:0));}finally{if(owner!=null)owner.recycle();}
                }
            }
            for(int i=0;i<n.getChildCount();i++){AccessibilityNodeInfo c=n.getChild(i);if(c!=null)q.add(c);}
        }finally{n.recycle();}}}finally{while(!q.isEmpty())q.removeFirst().recycle();}
        // Merge thumbnail/title nodes close to each other only when overlapping. Do not count unknown objects as videos.
        list.sort((a,b)->{int y=Integer.compare(a.bounds.top,b.bounds.top);return y!=0?y:Integer.compare(a.bounds.left,b.bounds.left);});
        try{
            if(number==0&&list.size()!=1)return list.isEmpty()?0:-1;
            int index=number==0?0:number-1;
            if(index<0||index>=list.size())return 0;
            return t.tapBounded(list.get(index).node)?1:0;
        }finally{for(Candidate c:list)c.close();}
    }
}
