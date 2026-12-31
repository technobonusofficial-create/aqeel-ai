package com.cybertitanium.myra;

/** Accept both incremental and cumulative transcription updates. No execution from partial audio. */
final class TranscriptBuffer {
    private String value="", alternate="";
    void add(String part){
        if(part==null||part.isEmpty())return;
        if(part.equals(value))return;
        if(part.startsWith(value)){value=part;alternate=part;return;}
        if(value.isEmpty()){value=part;alternate=part;return;}
        // Gemini usually returns deltas, including the leading inter-word whitespace.
        // Keep those verbatim, but tolerate full-phrase updates missing a leading space.
        if(!alternate.isEmpty()&&!Character.isWhitespace(alternate.charAt(alternate.length()-1))&&!Character.isWhitespace(part.charAt(0))
            &&Character.isLetterOrDigit(part.charAt(0)))alternate+=" ";
        alternate+=part;value+=part;
        if(alternate.length()>5000)alternate=alternate.substring(0,5000);
        if(value.length()>5000)value=value.substring(0,5000);
    }
    String text(){return value;}
    String spaced(){return alternate;}
    boolean empty(){return value.trim().isEmpty();}
    void clear(){value="";alternate="";}
}
