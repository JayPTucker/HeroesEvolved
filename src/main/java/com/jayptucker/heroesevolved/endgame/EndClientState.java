package com.jayptucker.heroesevolved.endgame;

/** Common-side data only; native phase mixins can read this without loading any Minecraft client classes on a server. */
public final class EndClientState {
    private static EndView view=EndView.EMPTY;
    /** Boss ticks since the last view, at the pace its own time runs ({@code rate}: 0 stopped, 1/n slowed); {@code stale} counts the client's own. */
    private static float elapsed,rate=1;
    private static int stale;
    /**
     * How far what was drawn stood from the last view's word, made up a fifth a tick instead of at once: views come four times a
     * second and as often as not a tick early or late, and his reveal, his death and all that is drawn on them would hop with each.
     */
    private static float slip;
    private static final float MADE_UP=.2F,SLIP=3;
    public static EndView view(){return view;}
    public static float age(float partial){return view.stageAge()+since(partial)+slip*(1-MADE_UP*partial);}
    /** Ticks since the last view arrived, for poses that run on between packets. */
    public static float since(float partial){return elapsed+partial*rate;}
    public static void accept(EndView value){
        // Slowed, the server's whole ticks lag what is already drawn by a part of one, or by a little over one when a view
        // comes late (a fifth, five times over, is already more than 1): go on from there, never back.
        float ahead=view.stageAge()+elapsed+slip-value.stageAge();
        boolean same=value.stage()==view.stage();
        elapsed=rate<1&&same&&ahead>0&&ahead<2?ahead:0;
        slip=rate>=1&&same&&Math.abs(ahead)<SLIP?ahead:0;
        view=value;stale=0;
    }
    /**
     * A client tick. {@code pace} is how fast the boss's own time runs here (client/ClientMobTime.rate), so its pose stops and
     * slows with the fight; the scripted beats (the fall, the change, his death) run on whatever time does.
     */
    public static void tick(float pace){
        rate=view.stage()==EndBattle.DRAGON||view.stage()==EndBattle.SYLAR?Math.clamp(pace,0F,1F):1;
        elapsed+=rate;slip*=1-MADE_UP;if(++stale>100)clear();
    }
    public static void clear(){view=EndView.EMPTY;elapsed=slip=0;stale=0;rate=1;}
    private EndClientState(){}
}
