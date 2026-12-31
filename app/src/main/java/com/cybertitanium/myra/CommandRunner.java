package com.cybertitanium.myra;

import android.content.Context;
import android.content.Intent;
import java.util.Arrays;

/** Single native executor used for voice and typed commands. */
final class CommandRunner {
    static String run(Context context, DirectCommand c){
        AutomationState.initialize(context);
        if(!ControlLane.valid())return "কমান্ড বাতিল হয়েছে।";
        AppCatalog.refresh(context);
        Prefs p=new Prefs(context);
        TouchService t=TouchService.instance;
        if(BackgroundCommands.privateAction(c)){
            if(c.action.equals("all_updates"))return NoticeHub.allSummary(context);
            if(c.action.equals("mail_summary"))return NoticeHub.summary(context,NoticeHub.GMAIL,true);
            if(c.action.equals("job_status"))return ProjectJobs.summary(context);
            AppCatalog.Entry app=AppCatalog.match(context,c.label,true,true);
            if(app==null)return "বস, অ্যাপের নাম নিশ্চিত করতে পারিনি।";
            String prefix=t!=null&&app.pkg.equals(t.foregroundPackage())?"অ্যাপটি বর্তমানে সামনে খোলা আছে। ":"অ্যাপটির ভেতরের ব্যাকগ্রাউন্ড স্ক্রিন Android প্রকাশ করে না। ";
            String v="";try{android.content.pm.PackageInfo info=context.getPackageManager().getPackageInfo(app.pkg,0);v=" ইনস্টল সংস্করণ "+info.versionName+"। ";}catch(Exception ignored){}
            return prefix+v+(t!=null&&app.pkg.equals(t.foregroundPackage())?t.visibleControls(app.pkg):"")+NoticeHub.summary(context,app.pkg,false);
        }
        if(c.action.equals("api_job"))return ProjectJobs.schedule(context,c.label);
        if(t!=null)t.cancelPending();
        if(!p.flag("phone_actions"))return "বস, Phone control বন্ধ। AQEEL AI-এর হোম থেকে চালু করুন।";
        try{
            if(c.action.equals("unsupported_explicit"))return "বস, সঠিক অ্যাপ, প্রাপক এবং স্পষ্ট ধাপ বলুন। অনুমান করে কিছু পাঠাব না।";
            if(Arrays.asList("app_flow","messenger_send","telegram_post","current_channel_post").contains(c.action)){
                if(!AutomationState.ready(context)||t==null)return AutomationState.problem(context);
                boolean flow=c.action.equals("app_flow"),current=c.action.equals("current_channel_post"),post=c.action.contains("post");
                if(!flow&&!p.flag("voice_send"))return "Settings → Explicit chat voice send চালু করুন।";
                String app=flow?c.label:post?"Telegram":"Messenger";
                Intent launch=current?null:PhoneActions.appIntent(context,app);
                String pkg=current?t.foregroundPackage():launch==null?null:launch.getComponent()!=null?launch.getComponent().getPackageName():launch.getPackage();
                if(pkg==null||!AppAccessPolicy.control(context,pkg))return "অ্যাপ ইনস্টল করা নেই, access বন্ধ, অথবা সুরক্ষিত।";
                if(!flow&&post&&!pkg.contains("telegram"))return "Telegram channel খুলুন।";
                if(!flow&&!post&&!pkg.startsWith("com.facebook.orca")&&!pkg.equals("com.facebook.mlite"))return "Messenger app নিশ্চিত নয়।";
                ProjectJobs.Job job=ProjectJobs.create(context,flow?app+" · explicit workflow":app+" · explicit "+(post?"post":"message"),"Phone control");
                if(job==null)return "Task queue পূর্ণ।";
                if(!current)t.launch(launch);
                ForegroundTasks tasks=new ForegroundTasks(t);
                if(flow)tasks.plan(pkg,ExplicitActions.parts(c.message),job.id);
                else tasks.chat(pkg,c.label,c.message,post,job.id,current);
                return "বস, #"+job.id+" কাজ শুরু করেছি। সামনে অ্যাপ খুলে নির্দিষ্ট ধাপ যাচাই করব।";
            }
            if(c.action.equals("chatgpt_job")||c.action.equals("gemini_job")){
                if(!AutomationState.ready(context)||t==null)return AutomationState.problem(context);
                String ai=c.action.equals("gemini_job")?"Gemini":"ChatGPT";
                Intent launch=PhoneActions.appIntent(context,ai);
                if(launch==null)return "বস, "+ai+" অ্যাপ ইনস্টল করা নেই।";
                ProjectJobs.Job job=ProjectJobs.create(context,c.label,ai+" app");if(job==null)return "Project queue পূর্ণ।";
                ProjectJobs.update(context,job.id,ProjectJobs.OPEN,"Waiting for foreground app",false);
                String target=c.action.equals("gemini_job")?"com.google.android.apps.bard":"com.openai.chatgpt";
                if(!target.equals(t.foregroundPackage()))t.launch(launch);t.actionAfterLaunch(target,new DirectCommand("job_prompt",ProjectJobs.prompt(c.label),String.valueOf(job.id)));
                return "বস, "+ai+"-তে প্রজেক্ট #"+job.id+" পাঠানোর জন্য অ্যাপ খুলছি।";
            }
            // A spoken label referring to an installed app is launchable from MYRA or launcher.
            if(c.action.equals("tap")&&(MainActivity.visible||(t!=null&&t.onLauncher()))){
                String candidate=c.label.replaceFirst("(?i) (?:অ্যাপ(?:স|টা|টি)?|অ্যাপে|app)$","");
                AppCatalog.Entry entry=AppCatalog.match(context,candidate,true,true);
                if(entry!=null)return PhoneActions.run(context,Json.obj("action","open_app","value",candidate));
            }
            if(c.action.equals("app_tap")||c.action.equals("app_prompt")||c.action.equals("app_action")){
                if(!AutomationState.ready(context)||t==null)return AutomationState.problem(context);
                if(c.action.equals("app_tap")&&TouchTargets.blocked(c.message))return "বস, এই সংবেদনশীল বাটনটি নিজে ব্যবহার করুন।";
                Intent launch=PhoneActions.appIntent(context,c.label);
                if(launch==null)return "বস, এই অ্যাপ ইনস্টল করা নেই বা নামটি নিশ্চিত নয়।";
                String pkg=launch.getComponent()!=null?launch.getComponent().getPackageName():launch.getPackage();
                if(pkg==null)return "অ্যাপ শনাক্ত করা যায়নি।";
                if(c.action.equals("app_prompt")&&!t.promptPackage(pkg))return "এই অ্যাপে prompt পাঠানোর নির্দিষ্ট ব্যবস্থা নেই।";
                DirectCommand next=c.action.equals("app_action")?DirectCommand.parse(c.message):new DirectCommand(c.action.equals("app_tap")?"tap":"prompt",c.message);
                if(next==null)return "পরের কাজটি স্পষ্ট করে বলুন।";
                if(!pkg.equals(t.foregroundPackage()))t.launch(launch);t.actionAfterLaunch(pkg,next);
                return "বস, "+c.label+" খুলছি; সামনে এলেই নির্দিষ্ট কাজটি করব।";
            }
            if(c.action.equals("busy_on"))return BusyMode.enable(context,Integer.parseInt(c.label));
            if(c.action.equals("busy_off"))return BusyMode.disable(context);
            if(c.action.equals("busy_status"))return BusyMode.summary(context);
            if(c.action.equals("app_search")||(c.action.equals("youtube_search")&&AutomationState.ready(context))){
                if(!AutomationState.ready(context)||t==null)return AutomationState.problem(context);
                String app=c.action.equals("youtube_search")?"YouTube":c.label;
                String query=c.action.equals("youtube_search")?c.label:c.message;
                Intent launch=PhoneActions.appIntent(context,app);
                if(launch==null)return c.action.equals("youtube_search")?PhoneActions.run(context,Json.obj("action","youtube_search","value",query)):"বস, ইনস্টল করা অ্যাপের সঠিক নাম বলুন।";
                String pkg=launch.getComponent()!=null?launch.getComponent().getPackageName():launch.getPackage();
                if(pkg==null)return "অ্যাপ শনাক্ত করা যায়নি।";
                if(!pkg.equals(t.foregroundPackage()))t.launch(launch);t.searchAfterLaunch(pkg,query);
                return "বস, "+app+" খুলছি; সার্চ বক্স খুঁজছি।";
            }
            if(Arrays.asList("open_app","youtube_search","web_search","call","answer_call","sms_send","whatsapp_send","telegram_send","telegram_draft","whatsapp_draft","message_draft","timer","brightness","volume","flashlight").contains(c.action))
                return PhoneActions.run(context,Json.obj("action",c.action,"value",c.label,"message",c.message));
            if(!AutomationState.ready(context)||t==null)return AutomationState.problem(context);
            return t.execute(c);
        }catch(Exception e){return "বস, Android কাজটি গ্রহণ করেনি। Phone control check-এ সংযোগ পরীক্ষা করুন।";}
    }
}
