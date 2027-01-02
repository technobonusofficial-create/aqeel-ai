package com.aqeel.ai;
import java.util.Locale;
import java.util.regex.*;

final class DirectCommand {
    final String action,label,message;
    DirectCommand(String a,String l){this(a,l,"");}
    DirectCommand(String a,String l,String m){action=a;label=l;message=m;}
    private static final String END="(?:করো|কর|করে দাও|করে দেও|করে দিন|দাও|দেও|দিন|দিয়ে দাও|দিয়ে দাও|দিবে|করুন|করবা|করবে|করে দিবা|করে দিবে|করে দেবে|করে দিও|করে দে|করিয়া দাও|করে দেন)";
    private static final String SEARCH="(?:সার্চ|সার্চিং|সাচ|সার্শ|অনুসন্ধান|খুঁজে|খুজে|search)";
    static DirectCommand parse(String raw){
        DirectCommand c=ExplicitActions.parse(raw);if(c==null)c=parseCore(raw);
        if(c==null)return null;
        if(c.action.equals("search")||c.action.equals("youtube_search")||c.action.equals("web_search")){
            String q=QueryText.clean(c.label);return q.isEmpty()?null:new DirectCommand(c.action,q);
        }
        if(c.action.equals("app_search")){
            String q=QueryText.clean(c.message);return q.isEmpty()?null:new DirectCommand(c.action,c.label,q);
        }
        return c;
    }
    private static DirectCommand parseCore(String raw){
        if(raw==null)return null;
        String s=java.text.Normalizer.normalize(raw,java.text.Normalizer.Form.NFC).trim()
            .replaceAll("[।.!?]+$","").replaceFirst("(?i)^(?:(?:hey|hello|হ্যালো|হেলো)\\s+)?(?:aqeel|akil|আকিল|আকীল|aqeel|aqeel|আকিল|আকিল|আকিল|আকিল|আকিল|আকিল)[,،: ]+","").trim();
        s=s.replaceFirst("^(?:(?:আচ্ছা|এখন|এইবার|এবার|তুমি|একটু|প্লিজ|please|আকিল|আকিল)[, ]+)+","").trim()
            .replaceFirst("(?i)[, ]+(?:তো|প্লিজ|please|একটু)$","").trim()
            .replaceAll("\\s+"," ");
        s=QueryText.commandPrefix(s);
        // Common ASR wrappers, without changing the actual query or title.
        s=s.replaceFirst("(?i)^(?:সার্চ|সাচ|ষাট)(?: আইকনে| আইকনটা| আইকন| বাটনে| বাটনটা| বাটন| অপশনে) (?:ক্লিক|ট্যাপ|চাপ) (?:করে|দিয়ে|দিয়ে) +","সার্চ বারে ")
            .replaceFirst("(?i)^(?:সার্চ|সাচ|ষাট)(?: আইকনে| আইকনটা| আইকন| বাটনে| বাটনটা| বাটন| অপশনে) (?:ক্লিক করো|ট্যাপ করো|চাপ দাও|ক্লিক করে দাও|ট্যাপ করে দাও|চাপো)$","সার্চ বাটন চাপো");
        String n=s.toLowerCase(Locale.ROOT).replace("স্ক্রোল","স্ক্রল").replace("স্ক্রলিং","স্ক্রল")
            .replace("scroll ডাউন","স্ক্রল ডাউন").replace("scroll আপ","স্ক্রল আপ")
            .replaceAll("^(?:স্কুল|স্কোল|স্কোল্ল) (ডাউন|আপ)","স্ক্রল $1");
        if(n.matches("আর স্ক্রল করো না|স্ক্রল করা বন্ধ করো"))return new DirectCommand("feed_stop","");
        // An explicit send command is distinct from a draft. Only the literal message is passed on.
        Matcher sendCommand=Pattern.compile("(?i)^(?:(এসএমএস|sms|whatsapp|হোয়াটসঅ্যাপে?|হোয়াটসঅ্যাপে?|telegram|টেলিগ্রামে?) )?(.{1,90}?)(?:কে| কে| এর কাছে)? (?:মেসেজ|ম্যাসেজ|এসএমএস|sms|message) (?:পাঠাও|পাঠিয়ে দাও|পাঠিয়ে দাও|সেন্ড করো|send)\\s*[:：,]\\s*(.{1,500})$").matcher(s);
        if(sendCommand.matches()){
            String via=sendCommand.group(1),recipient=sendCommand.group(2).trim(),message=sendCommand.group(3);
            if(via!=null&&via.matches("(?i)(?:whatsapp|হোয়াটসঅ্যাপে?|হোয়াটসঅ্যাপে?)"))return new DirectCommand("whatsapp_send",recipient,message);
            if(via!=null&&via.matches("(?i)(?:telegram|টেলিগ্রামে?)")&&recipient.matches("@[A-Za-z0-9_]{5,32}"))return new DirectCommand("telegram_send",recipient.substring(1),message);
            if(via!=null&&via.matches("(?i)(?:telegram|টেলিগ্রামে?)"))return null;
            return new DirectCommand("sms_send",recipient,message);
        }
        Matcher spokenSend=Pattern.compile("(?i)^(?:(এসএমএস|sms|whatsapp|হোয়াটসঅ্যাপে?|হোয়াটসঅ্যাপে?|telegram|টেলিগ্রামে?) )?(.{1,90}?)(?:কে| কে| এর কাছে) (?:মেসেজ|ম্যাসেজ|এসএমএস|sms|message) (?:পাঠাও|পাঠিয়ে দাও|পাঠিয়ে দাও|সেন্ড করো|send) (?:যে |লিখে |বল যে )?(.{1,500})$").matcher(s);
        if(spokenSend.matches()){
            String via=spokenSend.group(1),recipient=spokenSend.group(2).trim(),message=spokenSend.group(3);
            if(via!=null&&via.matches("(?i)(?:whatsapp|হোয়াটসঅ্যাপে?|হোয়াটসঅ্যাপে?)"))return new DirectCommand("whatsapp_send",recipient,message);
            if(via!=null&&via.matches("(?i)(?:telegram|টেলিগ্রামে?)")&&recipient.matches("@[A-Za-z0-9_]{5,32}"))return new DirectCommand("telegram_send",recipient.substring(1),message);
            if(via!=null&&via.matches("(?i)(?:telegram|টেলিগ্রামে?)"))return null;
            return new DirectCommand("sms_send",recipient,message);
        }
        if(n.matches("(?i)(?:কল(?:টা|টি)?|ফোন(?:টা|টি)?|incoming call) (?:রিসিভ করো|রিসিভ করে দাও|ধরো|ধরে দাও|answer|receive)|answer(?: the)? call|receive(?: the)? call"))return new DirectCommand("answer_call","now");
        if(nonCommand(n))return null;
        DirectCommand background=BackgroundCommands.parse(s);if(background!=null)return background;
        // Explicit app-icon taps are launches, not taps on AQEEL AI's own page.
        Matcher appIcon=Pattern.compile("(?i)^(.{1,80}?) (?:অ্যাপ(?:স|টা|টি|সটা|টাতে|টিতে|ে|ের আইকনে| আইকনে)?|অ্যাপ্লিকেশন(?:টা|টি|ে|টাতে|টিতে)?|app(?: icon)?) (?:ট্যাপ করো|ট্যাপ করে দাও|ক্লিক করো|ক্লিক করে দাও|ক্লিক করে ওপেন করো|চাপো|চাপ দাও|খুলে দাও|ওপেন করো|open|tap|click)$").matcher(s);
        if(appIcon.matches())return new DirectCommand("open_app",appIcon.group(1));
        Matcher explicitPosition=Pattern.compile("(?i)^(?:স্ক্রিনের |স্ক্রিনে |স্ক্রিনটা |screen )?(মাঝখানে|মাঝে|মধ্যেখানে|মধ্যখানে|উপরে বামে|উপরের বামে|উপরে ডানে|উপরের ডানে|নিচে বামে|নিচের বামে|নিচে ডানে|নিচের ডানে|বাম পাশে|ডান পাশে|ওপরের মাঝখানে|উপরের মাঝখানে|নিচের মাঝখানে|center|centre|top left|top right|bottom left|bottom right|middle left|middle right|top center|bottom center) (?:ট্যাপ করো|ক্লিক করো|চাপো|চাপ দাও|ট্যাপ করে দাও|ক্লিক করে দাও|tap|click)$").matcher(n);
        if(explicitPosition.matches())return new DirectCommand("tap_relative",explicitPosition.group(1));
        Matcher englishPosition=Pattern.compile("(?i)^(?:tap|click) (?:the )?(center|centre|top left|top right|bottom left|bottom right|middle left|middle right|top center|bottom center)$").matcher(n);
        if(englishPosition.matches())return new DirectCommand("tap_relative",englishPosition.group(1));
        Matcher appSearch=Pattern.compile("(?i)^(.{1,80}?)(?: অ্যাপ(?:টা|টি|স)?)? (?:ওপেন করে|খুলে|চালু করে|এ ঢুকে|অ্যাপে ঢুকে) (?:সার্চ বারে |সার্চ বক্সে |সার্চ অপশনে )?(.{1,350}?) (?:লিখে )?"+SEARCH+"(?: "+END+")?$").matcher(s);
        if(appSearch.matches())return new DirectCommand("app_search",appSearch.group(1),appSearch.group(2));
        Matcher appMove=Pattern.compile("(?i)^(.{1,80}?)(?: অ্যাপ(?:টা|টি|স)?)? (?:ওপেন করে|খুলে|চালু করে) (?:তারপর |এরপর )?((?:স্ক্রল|scroll|ভিডিও|play|প্লে|পজ|pause|নিচে|উপরে|বামে|ডানে|প্রথম|দ্বিতীয়|দ্বিতীয়).{0,130})$").matcher(s);
        if(appMove.matches()){
            DirectCommand subsequent=parseCore(appMove.group(2));
            if(subsequent!=null&&java.util.Arrays.asList("down","up","down_long","up_long","left","right","play_video","pause_video","video_index","video_title").contains(subsequent.action))return new DirectCommand("app_action",appMove.group(1),appMove.group(2));
        }
        if(n.matches("(?:যেকোনো|যে কোনো|একটা|একটি) ভিডিও(?:তে|টা|টি)? (?:প্লে করো|ক্লিক করো|চালাও|ট্যাপ করো|খুলে দাও)"))return new DirectCommand("video_index","1");

        if(n.matches("(?:স্ক্রল(?:টা|টি)?|scroll) (?:করে )?(?:নিচে|নিচের দিকে|down)(?: যাও| "+END+")?"))return new DirectCommand("down","");
        if(n.matches("(?:স্ক্রল(?:টা|টি)?|scroll) (?:করে )?(?:উপরে|উপরের দিকে|up)(?: যাও| "+END+")?"))return new DirectCommand("up","");
        if(n.matches("(?:স্ক্রিনটা |স্ক্রিন |পেজটা )?(?:আরেকটু |একটু |আরও |আরো )?(?:নিচে|নিচের দিকে) (?:নামিয়ে দাও|নামিয়ে দাও|স্ক্রল করে দাও|স্ক্রল করো|যাও)"))return new DirectCommand("down","");
        if(n.matches("(?:স্ক্রিনটা |স্ক্রিন |পেজটা )?(?:আরেকটু |একটু |আরও |আরো )?(?:উপরে|উপরের দিকে) (?:উঠিয়ে দাও|উঠিয়ে দাও|স্ক্রল করে দাও|স্ক্রল করো|যাও)"))return new DirectCommand("up","");
        if(n.matches("(?:এই |ওই |এটা |ওটা )?(?:ভিডিও(?:টা|টি)?(?:তে|র মধ্যে|র উপর|র উপরে)? )?(?:প্লে করে দাও|চালিয়ে দাও|চালিয়ে দাও|ক্লিক করে প্লে করে দাও|ক্লিক করে চালাও|প্লে দাও)"))return new DirectCommand("play_video","");
        if(n.matches("(?:সার্চ|সাচ|ষাট) (?:আইকনে|আইকনটা|আইকন|বাটনে|বাটনটা|অপশনে) (?:ট্যাপ|ক্লিক|চাপ) (?:করো|করে দাও|দাও)"))return new DirectCommand("tap","search");
        // Media controls and explicit bounded auto-feed requests.
        if(n.matches(".*(?:অটো স্ক্রল|auto scroll|অটো নেক্সট|auto next|নিজে নিজে স্ক্রল|স্বয়ংক্রিয় স্ক্রল).*(?:বন্ধ করো|বন্ধ|stop|থামাও|থামো)$")||n.matches("(?:আর স্ক্রল করো না|স্ক্রল বন্ধ করো|stop auto scroll|stop auto next)"))return new DirectCommand("feed_stop","");
        Matcher interval=Pattern.compile("^(?:প্রতি|every) ([0-9০-৯]{1,3}) (?:সেকেন্ডে?|seconds?)(?: পর| পরে)? (?:পরের ভিডিও|পরের রিলস?|স্ক্রল ডাউন|next video|next reel)(?: "+END+"| চালাও| দেখাও)?$").matcher(n);
        if(interval.matches()){int seconds=0;for(char c:interval.group(1).toCharArray())seconds=seconds*10+Character.digit(c,10);if(seconds>=10&&seconds<=300)return new DirectCommand("feed_timer",String.valueOf(seconds));}
        if(n.matches(".*(?:ভিডিও|রিলস?|video|reel).*(?:শেষ হলে|শেষ হওয়ার পর|শেষ হওয়ার পর|শেষ হলেই|শেষ হয়ে গেলে|শেষ হয়ে গেলে|ends|finishes).*(?:পরের|পরবর্তীর|স্ক্রল|next).*")||n.matches(".*(?:একটা করে|একটি করে|এক এক করে|একটার পর একটা).*(?:ভিডিও|রিলস?|স্ক্রল).*")||n.matches("(?:অটো নেক্সট|auto next)(?: চালু করো)?"))return new DirectCommand("feed_end","");
        if(n.matches("(?:পরের|পরবর্তী|নেক্সট) (?:ভিডিও|রিলস?)(?:টা|টি)?(?: চালাও|প্লে করো|দেখাও|স্ক্রল করো)?|next video|next reel"))return new DirectCommand("down","");
        if(n.matches("(?:প্লে|play|ভিডিও চালাও|ভিডিওটা চালাও|ভিডিও প্লে করো|ভিডিওটা প্লে করো|এটা প্লে করো|এই ভিডিও(?:টা)? (?:চালাও|প্লে করো|প্লে করে দাও)|play video|resume video)"))return new DirectCommand("play_video","");
        if(n.matches("(?:পজ|পজ করো|পজ করে দাও|pause|pause video|ভিডিও পজ করো|ভিডিওটা পজ করো|ভিডিও থামাও)"))return new DirectCommand("pause_video","");
        Matcher video=Pattern.compile("(?i)^(?:এই |ওই |এখানে |ওখানে )?(প্রথম|এক নম্বর|১(?: নম্বর)?|1(?: নম্বর)?|দ্বিতীয়|দ্বিতীয়|দুই নম্বর|২(?: নম্বর)?|2(?: নম্বর)?|তৃতীয়|তৃতীয়|তিন নম্বর|৩(?: নম্বর)?|3(?: নম্বর)?|first|second|third) (?:ভিডিও|video)(?:টা|টি)?(?:র মধ্যে|তে|র উপরে)? (?:ক্লিক(?: করে প্লে)? করো|ক্লিক করে দাও|ক্লিক করো|প্লে করো|প্লে করে দাও|চালাও|চালিয়ে দাও|চালিয়ে দাও|খুলে দাও|play|open)$").matcher(n);
        if(n.matches("(?:উপরের|ওপরের|সবার উপরের|সবার ওপরের|প্রথম) ভিডিও(?:টা|টি)?(?:তে|র মধ্যে)? (?:ক্লিক করো|ট্যাপ করো|প্লে করো|ক্লিক করে প্লে করো|খুলে দাও|চালাও)"))return new DirectCommand("video_index","1");
        if(video.matches()){String v=video.group(1);return new DirectCommand("video_index",v.matches("প্রথম|এক নম্বর|১.*|1.*|first")?"1":v.matches("দ্বিতীয়|দ্বিতীয়|দুই নম্বর|২.*|2.*|second")?"2":"3");}
        if(n.matches("(?:এই |ওই )?(?:ভিডিও(?:টা|টি)?(?:র মধ্যে|তে|র উপরে)?|video) (?:ক্লিক করো|ক্লিক করে দাও|ক্লিক করে প্লে করো|ট্যাপ করো|খুলে দাও)"))return new DirectCommand("video_index","0");
        // Explicit app + one visible control, or explicit prompt for a supported generation app.
        Matcher appTap=Pattern.compile("(?i)^(.{1,80}?)(?: অ্যাপ(?:টা)?)? (?:ওপেন করে|খুলে|চালু করে) (.{1,100}?) (?:চাপো|ক্লিক করো|ট্যাপ করো)$").matcher(s);
        if(appTap.matches())return new DirectCommand("app_tap",appTap.group(1),appTap.group(2));
        Matcher insideTap=Pattern.compile("(?i)^(.{1,80}?)(?: অ্যাপে| অ্যাপের মধ্যে| এ| তে| এর মধ্যে) (?:গিয়ে |গিয়ে |ঢুকে )?(.{1,100}?) (?:চাপো|ক্লিক করো|ক্লিক করে দাও|ট্যাপ করো|ট্যাপ করে দাও)$").matcher(s);
        if(insideTap.matches()&&!insideTap.group(1).matches("এখান|ওখান|বর্তমান|এই|স্ক্রিন|সার্চ|সার্চ বক্স|বাটন|অপশন"))return new DirectCommand("app_tap",insideTap.group(1),insideTap.group(2));
        Matcher knownInside=Pattern.compile("(?i)^((?:মেসেঞ্জার|ম্যাসেঞ্জার|টেলিগ্রাম|ফেসবুক|ইনস্টাগ্রাম|ইউটিউব|জেমিনি|জিমিনি|চ্যাটজিপিটি)(?:ে|তে)) (?:গিয়ে |গিয়ে |ঢুকে )?(.{1,100}?) (?:চাপো|ক্লিক করো|ক্লিক করে দাও|ট্যাপ করো|ট্যাপ করে দাও)$").matcher(s);
        if(knownInside.matches())return new DirectCommand("app_tap",knownInside.group(1),knownInside.group(2));
        Matcher prompt=Pattern.compile("(?i)^(?:ChatGPT|চ্যাট ?জিপিটি|চ্যাট জি পি টি|Gemini|জেমিনি|জিমিনি)(?:-তে|তে| এ| দিয়ে| দিয়ে| থেকে)? (?:ছবি বানাও|ছবি তৈরি করো|ছবি জেনারেট করো|পিক জেনারেট করো|প্রম্পট পাঠাও|prompt|generate image)(?:\\s*[:：]\\s*|\\s+)(.{1,1000})$").matcher(s);
        if(prompt.matches()){String app=s.toLowerCase(Locale.ROOT).matches("^(?:chatgpt|চ্যাট).*")?"ChatGPT":"Gemini";return new DirectCommand("app_prompt",app,s.matches("(?i).*(?:ছবি বানাও|ছবি তৈরি করো|ছবি জেনারেট করো|পিক জেনারেট করো|generate image).*")?"Generate an image: "+prompt.group(1):prompt.group(1));}
        Matcher title=Pattern.compile("(?i)^(.{1,130}?) (?:নামের |এর )?(?:ভিডিও|video)(?:টা|টি)?(?:তে|র মধ্যে|র উপর|র উপরে)? (?:ক্লিক করে প্লে করো|ক্লিক করে প্লে করে দাও|ক্লিক করে চালাও|প্লে করো|প্লে করে দাও|চালাও|চালিয়ে দাও|চালিয়ে দাও|খুলে দাও|ক্লিক করো|ক্লিক করে দাও|ট্যাপ করো)$").matcher(s);
        if(title.matches()&&!title.group(1).matches("এই|ওই|এটা|ওটা"))return new DirectCommand("video_title",title.group(1));
        // Conversational imperative variants, including common Bangla speech-recognition variants.
        String tail="(?: (?:করো|কর|করে দাও|করে দেও|করে দিন|দাও|দেও|দিন|করুন|করবে|করবা|করে দিবা|করে দিবে|করে দেবে))?";
        if(n.matches("(?:(?:এই|বর্তমান) (?:অ্যাপ(?:টা|ে|ের মধ্যে)?|স্ক্রিন(?:টা|ে)?) |এখানে |ওখানে )?(?:একটু |আরো |আরও )?(?:স্ক্রল(?: ডাউন)?|scroll(?: down)?|নিচে(?:র দিকে)?(?: স্ক্রল)?|নিচের দিকে যাও|পরের (?:রিলস?|ভিডিও)(?: দেখাও)?)"+tail))return new DirectCommand("down","");
        if(n.matches("(?:(?:এই|বর্তমান) (?:অ্যাপ(?:টা|ে|ের মধ্যে)?|স্ক্রিন(?:টা|ে)?) |এখানে |ওখানে )?(?:একটু |আরো |আরও )?(?:স্ক্রল আপ|scroll up|উপরে(?:র দিকে)?(?: স্ক্রল)?|উপরের দিকে(?: স্ক্রল)?|আগের (?:রিলস?|ভিডিও)(?: দেখাও)?)"+tail))return new DirectCommand("up","");
        if(n.matches("(?:নিচে যাও|নিচের দিকে যাও|স্ক্রিনটা নিচে নামাও|নিচে নামাও|স্ক্রিন নিচে নামাও)"))return new DirectCommand("down","");
        if(n.matches("(?:উপরে যাও|উপরের দিকে যাও|স্ক্রিনটা উপরে উঠাও|উপরে উঠাও|স্ক্রিন উপরে নিয়ে যাও)"))return new DirectCommand("up","");
        if(n.matches("(?:সার্চ বক্স|সার্চ বার|সার্চ অপশন|সার্চ)(?:টা|ে)? (?:খুলে দাও|ওপেন করো|ক্লিক করো|চাপো|ট্যাপ করো)"))return new DirectCommand("tap","search");
        Matcher busy=Pattern.compile("^([0-9০-৯]{1,3}) মিনিট(?:ের জন্য)? (?:বিজি|ব্যস্ত) মোড চালু করো$").matcher(n);
        if(busy.matches()){StringBuilder digits=new StringBuilder();for(char ch:busy.group(1).toCharArray())digits.append(Character.digit(ch,10));int m=Integer.parseInt(digits.toString());if(m>=5&&m<=120)return new DirectCommand("busy_on",String.valueOf(m));}
        if(n.matches("(?:busy mode on|বিজি মোড চালু করো|ব্যস্ত মোড চালু করো|কল সাইলেন্ট করো)"))return new DirectCommand("busy_on","30");
        if(n.matches("(?:busy mode off|বিজি মোড বন্ধ করো|ব্যস্ত মোড বন্ধ করো|কল বিজি মোড বন্ধ করো)"))return new DirectCommand("busy_off","");
        if(n.matches("(?:busy mode status|বিজি মোড স্ট্যাটাস|ব্যস্ত মোডের অবস্থা)"))return new DirectCommand("busy_status","");
        if(n.matches("back|go back|ব্যাক( করো| কর)?|পিছনে যাও|পেছনে যাও"))return new DirectCommand("back","");
        if(n.matches("home|go home|হোম(ে যাও)?|হোম স্ক্রিনে যাও"))return new DirectCommand("home","");
        if(n.matches("(?i)scroll (?:all the way )?to bottom|scroll down fully|একেবারে নিচে যাও|পুরো নিচে স্ক্র[ো]?ল(?: "+END+")?|ফুল স্ক্র[ো]?ল ডাউন(?: "+END+")?"))return new DirectCommand("down_long","");
        if(n.matches("(?i)scroll (?:all the way )?to top|scroll up fully|একেবারে উপরে যাও|পুরো উপরে স্ক্র[ো]?ল(?: "+END+")?"))return new DirectCommand("up_long","");
        if(n.matches("swipe left|বামে (?:সোয়াইপ|সোয়াইপ)(?: "+END+")?"))return new DirectCommand("left","");
        if(n.matches("swipe right|ডানে (?:সোয়াইপ|সোয়াইপ)(?: "+END+")?"))return new DirectCommand("right","");
        if(n.matches("scroll(?: down)?|স্ক্র[ো]?ল(?: ডাউন)?(?: "+END+")?|স্কুল ডাউন(?: "+END+")?|নিচে(?:র দিকে)? (?:স্ক্র[ো]?ল "+END+"|যাও)|পরের (?:রিলস?|ভিডিও)(?: দেখাও)?|next reel"))return new DirectCommand("down","");
        if(n.matches("scroll up|স্ক্র[ো]?ল আপ(?: "+END+")?|উপর(?:ে|ের দিকে) (?:স্ক্র[ো]?ল "+END+"|যাও)|আগের (?:রিলস?|ভিডিও)(?: দেখাও)?"))return new DirectCommand("up","");
        Matcher chat=Pattern.compile("(?i)^(?:এই চ্যাটে|এই মেসেজ বক্সে|এখানে মেসেজ|current chat) (.{1,500}?) (?:লিখে পাঠাও|লিখে পাঠিয়ে দাও|লিখে পাঠিয়ে দাও|লিখে সেন্ড করো|send it)$").matcher(s);
        if(chat.matches())return new DirectCommand("send_text",chat.group(1));
        if(n.matches("send message|send this message|মেসেজ(?:টা)? (?:পাঠাও|পাঠিয়ে দাও|পাঠিয়ে দাও|সেন্ড করো)|সেন্ড করো"))return new DirectCommand("send","");
        if(n.matches("সার্চ করো|সার্চ দাও|search|click search|click the search button|tap search|সার্চে ক্লিক করো|সার্চ বাটনে ক্লিক করো|সার্চ বাটন চাপো|(?:search|সার্চ)(?: এ| বক্সে| বাটনে| আইকনে| অপশনে)? (?:ট্যাপ করো|ক্লিক করো|চাপো|ট্যাপ করে দাও|ক্লিক করে দাও)"))return new DirectCommand("tap","search");
        // Named app search, including "অ্যাপে গিয়ে <query> লিখে সার্চ দাও".
        Matcher named=Pattern.compile("(?i)^(.{1,60}?)(?: অ্যাপে| অ্যাপের মধ্যে| অ্যাপটা খুলে| অ্যাপ খুলে| এ| তে|ে) (?:গিয়ে |গিয়ে |ঢুকে |ওপেন করে |খুলে )?(.{1,350}?) (?:লিখে )?"+SEARCH+"(?: "+END+")?$").matcher(s);
        if(named.matches()&&!named.group(1).matches("(?i)(?:এখান|ওখান|সার্চ বার|সার্চ বক্স|এই|বর্তমান|স্ক্রিন)")){
            String app=named.group(1),query=named.group(2);
            if(app.matches("(?i)(?:ইউটিউব|ইউটুব|youtube)"))return new DirectCommand("youtube_search",query);
            if(app.matches("(?i)(?:গুগল|google)"))return new DirectCommand("web_search",query);
            if(app.matches("(?i)(?:টেলিগ্রাম|ফেসবুক|ইনস্টাগ্রাম|হোয়াটসঅ্যাপ|হোয়াটসঅ্যাপ|telegram|facebook|instagram|whatsapp)"))return new DirectCommand("app_search",app.matches("[\\p{IsBengali}]+")?app+"ে":app,query);
            // General app names must include the explicit word app; don't treat a query ending with য়ে as an app.
            if(s.startsWith(app+" অ্যাপ"))return new DirectCommand("app_search",app,query);
        }
        Matcher natural=Pattern.compile("(?i)^(?:হোয়াটসঅ্যাপে?|হোয়াটসঅ্যাপে?|whatsapp(?: এ)?) (.{1,80}?)(?:কে| কে| এর কাছে) (?:মেসেজ|ম্যাসেজ|message)(?: করে দাও| পাঠাও| পাঠিয়ে দাও| পাঠিয়ে দাও| দাও| পাঠিয়ে দেও| পাঠিয়ে দিবা)?[:：, ]+(.{1,500})$").matcher(s);
        if(natural.matches())return new DirectCommand("whatsapp_draft",natural.group(1),natural.group(2));
        natural=Pattern.compile("(?i)^(?:টেলিগ্রামে?|telegram(?: এ)?) @([A-Za-z0-9_]{5,32})(?:কে| কে)? (?:মেসেজ|message)(?: পাঠাও| দাও| করে দাও)?[:：, ]+(.{1,500})$").matcher(s);
        if(natural.matches())return new DirectCommand("telegram_draft",natural.group(1),natural.group(2));
        natural=Pattern.compile("^(?:এসএমএস|SMS|sms) (.{1,80}?)(?:কে| কে| এর কাছে)?\\s*[:：]\\s*(.{1,500})$").matcher(s);
        if(natural.matches())return new DirectCommand("message_draft",natural.group(1),natural.group(2));
        Matcher m=Pattern.compile("(?i)^(?:youtube(?: এ|তে)?|ইউটিউবে?|ইউটিউব এ)\\s+(.{1,400}?)\\s+"+SEARCH+"(?: "+END+")?$").matcher(s);
        if(m.matches())return new DirectCommand("youtube_search",m.group(1));
        m=Pattern.compile("(?i)^(?:youtube search|search youtube for|ইউটিউবে "+SEARCH+"(?: "+END+")?)\\s+(.{1,400})$").matcher(s);
        if(m.matches())return new DirectCommand("youtube_search",m.group(1));
        m=Pattern.compile("(?i)^(?:google(?: এ|তে)?|গুগলে?|web search)\\s+(.{1,400}?)(?:\\s+"+SEARCH+"(?: "+END+")?)?$").matcher(s);
        if(m.matches()&&(n.contains("সার্চ")||n.contains("খুঁজ")||n.startsWith("web search")||n.startsWith("google")))return new DirectCommand("web_search",m.group(1));
        // "click to open" refers to a visible control, not an installed app name.
        Matcher tapOpen=Pattern.compile("(?i)^(.{1,80}?) (?:ক্লিক|ট্যাপ) করে (?:ওপেন করো|ওপেন করে দাও|খুলে দাও|চালু করো)$").matcher(s);
        if(tapOpen.matches())return new DirectCommand("tap",tapOpen.group(1));
        m=Pattern.compile("(?i)^(.{1,80}?)(?: অ্যাপ(?:স|টা|টি|সটা)?)? (?:ওপেন করে দাও|ওপেন করে দেও|ওপেন করে দিবা|ওপেন করে দিবে|ওপেন করে দিও|ওপেন করে দিন|ওপেন করে দে|খুলে দাও|খুলে দেও|খুলে ফেলো|চালু করে দাও|ওপেন করো|ওপেন কর|চালু করো|খোলো|খুলুন|ওপেন|open)$").matcher(s);
        if(m.matches())return new DirectCommand("open_app",m.group(1));
        m=Pattern.compile("(?i)^(?:অ্যাপ(?:স)? ওপেন করো|অ্যাপ(?:স)? খুলে দাও|ওপেন করো|চালু করো) (.{1,80})$").matcher(s);
        if(m.matches())return new DirectCommand("open_app",m.group(1));
        if(n.matches("(?i)(?:brightness up|increase brightness|ব্রাইটনেস বাড়াও|আলো বাড়াও)"))return new DirectCommand("brightness","up");
        if(n.matches("(?i)(?:brightness down|decrease brightness|ব্রাইটনেস কমাও|আলো কমাও)"))return new DirectCommand("brightness","down");
        if(n.matches("(?i)(?:volume up|increase volume|ভলিউম বাড়াও|আওয়াজ বাড়াও)"))return new DirectCommand("volume","up");
        if(n.matches("(?i)(?:volume down|decrease volume|ভলিউম কমাও|আওয়াজ কমাও)"))return new DirectCommand("volume","down");
        if(n.matches("(?i)(?:flashlight on|torch on|টর্চ অন করো|টর্চ জ্বালাও|ফ্ল্যাশলাইট অন করো)"))return new DirectCommand("flashlight","on");
        if(n.matches("(?i)(?:flashlight off|torch off|টর্চ বন্ধ করো|ফ্ল্যাশলাইট বন্ধ করো)"))return new DirectCommand("flashlight","off");
        Matcher timerMin=Pattern.compile("(?i)^(?:set )?(?:a )?timer (?:for )?([0-9০-৯]{1,3}) (?:minutes?|mins?|মিনিট)$").matcher(n);
        if(timerMin.matches()){StringBuilder d=new StringBuilder();for(char ch:timerMin.group(1).toCharArray())d.append(Character.digit(ch,10));int mins=Integer.parseInt(d.toString());if(mins>=1&&mins<=1440)return new DirectCommand("timer",String.valueOf(mins*60));}
        Matcher timerSec=Pattern.compile("(?i)^(?:set )?(?:a )?timer (?:for )?([0-9০-৯]{1,4}) (?:seconds?|secs?|সেকেন্ড)$").matcher(n);
        if(timerSec.matches()){StringBuilder d=new StringBuilder();for(char ch:timerSec.group(1).toCharArray())d.append(Character.digit(ch,10));int secs=Integer.parseInt(d.toString());if(secs>=1&&secs<=86400)return new DirectCommand("timer",String.valueOf(secs));}
        m=Pattern.compile("(?i)^(?:open|launch|ওপেন "+END+"|খুলে দাও|চালু "+END+")\\s+(.{1,80})$").matcher(s);
        if(m.matches())return new DirectCommand("open_app",m.group(1));
        m=Pattern.compile("(?i)^(.{1,80}?)(?: অ্যাপ(?:স|টা|টি|সটা)?)?\\s+(?:ওপেন|চালু|খুলে)\\s*"+END+"$").matcher(s);
        if(m.matches())return new DirectCommand("open_app",m.group(1));
        m=Pattern.compile("(?i)^(?:call|dial|কল "+END+"|ফোন "+END+")\\s+(.{1,100})$").matcher(s);
        if(m.matches())return new DirectCommand("call",m.group(1));
        m=Pattern.compile("^(.{1,100}?)(?:কে| কে| এর নম্বরে| নম্বরে| নাম্বারে)?\\s+(?:কল|ফোন)\\s*"+END+"$").matcher(s);
        if(m.matches())return new DirectCommand("call",m.group(1));
        m=Pattern.compile("(?i)^(?:telegram|টেলিগ্রামে?)\\s+@([A-Za-z0-9_]{5,32})\\s*[:：]\\s*(.{1,500})$").matcher(s);
        if(m.matches())return new DirectCommand("telegram_draft",m.group(1),m.group(2));
        m=Pattern.compile("(?i)^(?:whatsapp|হোয়াটসঅ্যাপে?|হোয়াটসঅ্যাপে?)\\s+(.{1,80}?)\\s*[:：]\\s*(.{1,500})$").matcher(s);
        if(m.matches())return new DirectCommand("whatsapp_draft",m.group(1),m.group(2));
        m=Pattern.compile("(?i)^(টেলিগ্রামে?|telegram(?: এ)?|ফেসবুকে?|facebook(?: এ)?|ইনস্টাগ্রামে?|instagram(?: এ)?|হোয়াটসঅ্যাপে?|হোয়াটসঅ্যাপে?|whatsapp(?: এ)?)\\s+(.{1,300}?)\\s+"+SEARCH+"(?: "+END+")?$").matcher(s);
        if(m.matches())return new DirectCommand("app_search",m.group(1),m.group(2));
        m=Pattern.compile("^(?:(?:এখানে|ওখানে|এই অ্যাপে|এই অ্যাপের মধ্যে|বর্তমান অ্যাপে|সার্চ বারে|সার্চ বক্সে|সার্চ অপশনে) )?(?:গিয়ে |গিয়ে )?(.{1,350}?)\\s+লিখে\\s+"+SEARCH+"(?: "+END+")?$").matcher(s);
        if(m.matches())return new DirectCommand("search",m.group(1));
        m=Pattern.compile("^(?:সার্চ বারে|সার্চ বক্সে|সার্চ অপশনে|এখানে|ওখানে|এই অ্যাপে|এই অ্যাপের মধ্যে|বর্তমান অ্যাপে)\\s+(?:গিয়ে |গিয়ে )?(.{1,350}?)\\s+"+SEARCH+"(?: "+END+")?$").matcher(s);
        if(m.matches())return new DirectCommand("search",m.group(1));
        m=Pattern.compile("(?i)^(?:search(?: for)?|"+SEARCH+"(?: "+END+")?)\\s*[:：]?\\s+(.{1,400})$").matcher(s);
        if(m.matches())return new DirectCommand("search",m.group(1));
        m=Pattern.compile("^(.{1,400}?)\\s+"+SEARCH+"(?: "+END+")?$").matcher(s);
        if(m.matches())return new DirectCommand("search",m.group(1));
        m=Pattern.compile("(?i)^(?:(?:এখানে|ওখানে|সার্চ বক্সে) )?(?:type|write|লিখো|লিখে দাও|টাইপ করো|টাইপ করে দাও)\\s*[:：]?\\s+(.{1,500})$").matcher(s);
        if(m.matches())return new DirectCommand("type",m.group(1));
        m=Pattern.compile("^(.{1,500}?)\\s+(?:লিখো|লিখে দাও|টাইপ করো|টাইপ করে দাও)$").matcher(s);
        if(m.matches())return new DirectCommand("type",m.group(1));
        m=Pattern.compile("(?i)^(?:tap|click|ট্যাপ করো|ক্লিক করো)\\s+(.{1,80})$").matcher(s);
        if(m.matches())return new DirectCommand("tap",m.group(1).toLowerCase(Locale.ROOT));
        m=Pattern.compile("^(.{1,80}?)\\s+(?:ট্যাপ করো|ক্লিক করো|ক্লিক করে দাও|ক্লিক করে ওপেন করো|ক্লিক করে খুলে দাও|ট্যাপ করে দাও|চাপো|চাপ দাও|ক্লিক দাও|ট্যাপ দাও)$").matcher(s);
        if(m.matches())return new DirectCommand("tap",m.group(1).toLowerCase(Locale.ROOT));
        // Hinglish CommandParser variants
        m=Pattern.compile("(?i)^(?:whatsapp|হোয়াটসঅ্যাপ|হোয়াটসঅ্যাপ)\\s+(?:karo|bhejo|send)\\s+(.{1,80}?)\\s+ko\\s+(.{1,500})$").matcher(s);
        if(m.matches())return new DirectCommand("whatsapp_send",m.group(1).trim(),m.group(2).trim());
        m=Pattern.compile("(?i)^sms\\s+(?:bhejo|send|karo)\\s+(.{1,80}?)\\s+ko\\s+(.{1,500})$").matcher(s);
        if(m.matches())return new DirectCommand("sms_send",m.group(1).trim(),m.group(2).trim());
        m=Pattern.compile("(?i)^youtube\\s+(?:par|pe|mein|me)\\s+(.{1,350}?)\\s+search(?:\\s+karo)?$").matcher(s);
        if(m.matches())return new DirectCommand("youtube_search",m.group(1).trim());
        m=Pattern.compile("(?i)^(.{1,100}?)\\s+(?:ko|ke)\\s+(?:call|phone|dial)\\s+(?:karo|do|lagao)$").matcher(s);
        if(m.matches())return new DirectCommand("call",m.group(1).trim());
        m=Pattern.compile("(?i)^(.{1,80}?)\\s+(?:kholo|chalu karo|open karo)$").matcher(s);
        if(m.matches())return new DirectCommand("open_app",m.group(1).trim());
        if(n.matches("(?i)(?:.{1,40}\\s+)?(?:band karo|app band karo|অ্যাপ বন্ধ করো|close app)$"))return new DirectCommand("home","");
        if(n.matches("(?i)(?:volume\\s+(?:badhao|tez karo|zyada karo)|awaz\\s+badhao)"))return new DirectCommand("volume","up");
        if(n.matches("(?i)(?:volume\\s+(?:kam karo|ghatao|slow karo)|awaz\\s+kam karo)"))return new DirectCommand("volume","down");
        if(n.matches("(?i)(?:torch|flashlight)\\s+on(?:\\s+karo)?"))return new DirectCommand("flashlight","on");
        if(n.matches("(?i)(?:torch|flashlight)\\s+off(?:\\s+karo)?"))return new DirectCommand("flashlight","off");
        if(n.matches("(?i)(?:wifi|wi-fi)\\s*(?:on|off|panel|settings)?(?:\\s+karo)?"))return new DirectCommand("settings","wifi");
        if(n.matches("(?i)bluetooth\\s*(?:settings|on|off|panel)?(?:\\s+karo)?"))return new DirectCommand("settings","bluetooth");
        return null;
    }
    private static boolean nonCommand(String n){
        if(n.matches(".*(?:করো না|করবে না|করতে হবে না|করিস না|don't|do not|বলেছিলাম|বলেছিল|বললাম যে|করতে বললে|উদাহরণ|example).*"))return true;
        boolean explicitSearch=n.matches(".*(?:সার্চ|search|অনুসন্ধান|খুঁজে|খুজে) (?:করো|করে দাও|দাও|দেও|করুন|করে দেও)$");
        return !explicitSearch&&n.matches(".*(?:কীভাবে|কিভাবে|পারবে কি|পারো কি|করতে পারো|করতে পারবে|how to|can you).*");
    }
    static boolean safeStable(DirectCommand c,String raw){
        if(c==null||raw==null||raw.contains("?")||nonCommand(raw.toLowerCase(Locale.ROOT)))return false;
        String n=raw.trim().toLowerCase(Locale.ROOT).replaceAll("[।.!]+$","");
        if(java.util.Arrays.asList("down","up","down_long","up_long","left","right","back","home","play_video","pause_video","video_index","video_title","tap","tap_relative","open_app","app_tap","app_action").contains(c.action))
            return n.matches(".*(?:করো|কর|দাও|দেও|দিবে|দিবা|দে|দিও|খোলো|চালাও|যাও|চাপো|ওপেন|open|play|pause|scroll down|scroll up|swipe left|swipe right|back|home)$")||n.matches("(?i)^(?:aqeel[, ]+|akil[, ]+|আকিল[, ]+|aqeel[, ]+|আকিল[, ]+)?(?:open|launch|tap|click) .{1,80}$");
        if(java.util.Arrays.asList("search","app_search","youtube_search","web_search").contains(c.action))
            return n.matches(".*"+SEARCH+"(?: "+END+")$");
        return false;
    }
    static float[] relativePoint(String raw){
        String n=raw==null?"":raw.trim().toLowerCase(Locale.ROOT);
        if(n.matches("মাঝখানে|মাঝে|মধ্যেখানে|মধ্যখানে|center|centre"))return new float[]{.5f,.5f};
        if(n.matches("উপরে বামে|উপরের বামে|top left"))return new float[]{.2f,.2f};
        if(n.matches("উপরে ডানে|উপরের ডানে|top right"))return new float[]{.8f,.2f};
        if(n.matches("নিচে বামে|নিচের বামে|bottom left"))return new float[]{.2f,.8f};
        if(n.matches("নিচে ডানে|নিচের ডানে|bottom right"))return new float[]{.8f,.8f};
        if(n.matches("বাম পাশে|middle left"))return new float[]{.2f,.5f};
        if(n.matches("ডান পাশে|middle right"))return new float[]{.8f,.5f};
        if(n.matches("ওপরের মাঝখানে|উপরের মাঝখানে|top center"))return new float[]{.5f,.2f};
        if(n.matches("নিচের মাঝখানে|bottom center"))return new float[]{.5f,.8f};
        return null;
    }
    /** Model may map colloquial phrasing, but its action and arguments must be evidenced by the exact user transcript. */
    static DirectCommand validatedTouch(String raw,String action,String value){
        if(raw==null||raw.trim().isEmpty()||raw.length()>5000)return null;
        String n=raw.toLowerCase(Locale.ROOT).replace("স্ক্রোল","স্ক্রল");
        if(nonCommand(n)||n.matches(".*(?:কমান্ড|command|বলতে গেলে|বলছি যে|করছে না|করতেছে না|করতেসে না|করছে না কেন|কেন).*"))return null;
        boolean request=n.matches(".*(?:করো|কর|করে দাও|করে দেও|দাও|দেও|দিবা|দিবে|করবে|করুন|চাপো|যাও|দেখাও|লিখো|নামাও|উঠাও|প্লিজ|please)[।.!? ]*$");
        if(!request)return null;
        boolean down=n.matches(".*(?:স্ক্রল ডাউন|scroll down|স্কুল ডাউন|নিচে|নিচের দিকে|পরের রিল|পরের ভিডিও).*");
        boolean up=n.matches(".*(?:স্ক্রল আপ|scroll up|উপরে|উপরের দিকে|আগের রিল|আগের ভিডিও).*");
        if(action.equals("scroll_down")&&down&&!up)return new DirectCommand("down","");
        if(action.equals("scroll_up")&&up&&!down)return new DirectCommand("up","");
        if(action.equals("back")&&n.matches(".*(?:পিছনে|পেছনে|ব্যাক|go back).*"))return new DirectCommand("back","");
        if(action.equals("home")&&n.matches(".*(?:হোম|home).*"))return new DirectCommand("home","");
        if(action.equals("play_video")&&n.matches(".*(?:প্লে|চালাও|play).*")&&!n.matches(".*(?:পজ|pause|থামাও).*"))return new DirectCommand("play_video","");
        if(action.equals("pause_video")&&n.matches(".*(?:পজ|pause|থামাও).*"))return new DirectCommand("pause_video","");
        if(value==null||value.trim().isEmpty()||value.length()>500)return null;
        String normalized=java.text.Normalizer.normalize(raw,java.text.Normalizer.Form.NFC).toLowerCase(Locale.ROOT);
        String v=java.text.Normalizer.normalize(value,java.text.Normalizer.Form.NFC).toLowerCase(Locale.ROOT);
        if(!normalized.contains(v))return null;
        if(action.equals("search_current")&&n.matches(".*(?:সার্চ|search|অনুসন্ধান|খুঁজে|খুজে).*")){String q=QueryText.clean(value);return q.isEmpty()?null:new DirectCommand("search",q);}
        if(action.equals("video_title")&&n.matches(".*(?:ভিডিও|video).*")&&n.matches(".*(?:প্লে|চালাও|ক্লিক|ট্যাপ|play|click).*"))return new DirectCommand("video_title",value);
        if(action.equals("tap")&&n.matches(".*(?:ট্যাপ|ক্লিক|চাপো|tap|click).*"))return new DirectCommand("tap",value);
        if(action.equals("type_text")&&n.matches(".*(?:লিখে|লিখো|টাইপ|type|write).*"))return new DirectCommand("type",value);
        return null;
    }

}
