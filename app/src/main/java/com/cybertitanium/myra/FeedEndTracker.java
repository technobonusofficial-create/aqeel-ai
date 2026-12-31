package com.cybertitanium.myra;
/** Conservative playback-boundary detector. Never advances for a manual early pause. */
final class FeedEndTracker {
    long previous=-1,lastDuration=-1;String item="";boolean near=false,playingBefore=false;
    boolean observe(String id,long position,long duration,boolean playing,boolean stopped){
        if(duration<1000||position<0)return false;
        if(!item.equals(id)||lastDuration!=duration){reset();item=id;lastDuration=duration;}
        long edge=Math.min(1000,Math.max(300,duration/12));
        boolean loop=near&&playingBefore&&playing&&previous>duration-edge&&position<Math.min(1500,duration/4);
        boolean ended=near&&playingBefore&&stopped&&position>=duration-edge;
        if(playing&&position>=duration-edge)near=true;
        if(!playing&&!stopped)near=false;
        previous=position;playingBefore=playing||near;
        return loop||ended;
    }
    void reset(){previous=-1;lastDuration=-1;item="";near=false;playingBefore=false;}
}
