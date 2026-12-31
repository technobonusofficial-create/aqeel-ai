package com.cybertitanium.myra;
final class LaunchPolicy {
    static final String OPEN="open",WAIT="wait",RETRY="retry",TIMEOUT="timeout";
    static String decide(String target,String current,String before,String own,int attempt,boolean retried){
        if(target!=null&&!target.isEmpty()&&target.equals(current))return OPEN;
        if(attempt>=12)return TIMEOUT;
        if(!retried&&attempt>=2&&(current==null||current.isEmpty()||current.equals(before)||current.equals(own)))return RETRY;
        return WAIT;
    }
}
