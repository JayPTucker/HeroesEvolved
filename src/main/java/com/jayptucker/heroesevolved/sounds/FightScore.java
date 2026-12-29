package com.jayptucker.heroesevolved.sounds;

/**
 * How the recording a boss is fought to is laid out ({@code tools/music/fight.py} makes them so; {@code client/sound/BossMusic} plays them): a stretch for each part of the fight, which begins on a great
 * blow, has bars of its own before it comes to those that go round, and goes round until the next part begins; and after the last of them how it ends. Everything is in seconds into the recording.
 * {@code guynorman/GuyScore}, {@code keeper/KeeperScore}, {@code turning/DirectorScore} and {@code signal/SignalScore} are those there are.
 *
 * @param change a part comes in on the next of these after it has begun in the fight: a bar, or a beat where a bar is long
 * @param down   he is down: the last blow, and what rings after it, to {@code end}
 */
public record FightScore(double change, Stretch[] parts, double down, double end) {
    /** It begins at {@code begins}, and goes round from {@code last} to {@code first}. The recording goes on past {@code last} with the same bars as after {@code first}, for one to cross over into the other. */
    public record Stretch(double begins, double first, double last) {}

    /** What {@link Follower#at} is told in place of a part: he isn't being fought; he is down. */
    public static final int NONE = 0, DOWN = -1;

    /** Counted in bars, as the scripts do: {@code parts} are where each begins, how many bars it has before it goes round, and how many go round. */
    public static FightScore of(double bar, double change, int down, double end, int[]... parts) {
        Stretch[] all = new Stretch[parts.length];
        for (int i = 0; i < all.length; i++) all[i] = new Stretch(bar * parts[i][0], bar * (parts[i][0] + parts[i][1]), bar * (parts[i][0] + parts[i][1] + parts[i][2]));
        return new FightScore(change, all, bar * down, end);
    }

    /** The great blows it may come in on. (Nothing else in it is anybody's moment: he does what he does when he does it.) */
    public FilmMarks marks() {
        double[] blows = new double[parts.length + 1];
        for (int i = 0; i < parts.length; i++) blows[i] = parts[i].begins;
        blows[parts.length] = down;
        return new FilmMarks(blows, new double[0]);
    }

    /** Which part is heard, and where in the recording that should be: asked once a tick. */
    public static final class Follower {
        private final FightScore score;
        private int part = NONE;
        private double was = Double.NaN;

        public Follower(FightScore score) { this.score = score; }

        /** The part of it that is heard: {@link #NONE}, 1 and on, or {@link #DOWN}. */
        public int part() { return part; }

        public void silent() { part = NONE; was = Double.NaN; }

        /** The fight is in its part {@code now} (or he is {@link #DOWN}) and {@code heard} is heard, or NaN for nothing: where it should be, or NaN for nothing. */
        public double at(int now, double heard) {
            if (now > score.parts.length) now = score.parts.length;
            boolean silent = Double.isNaN(heard);
            // (Whoever comes when he is down already hears no blow.)
            if (now == NONE || now == DOWN && silent) { silent(); return Double.NaN; }
            if (silent || part == NONE || now != part && (now == DOWN || Math.floor(heard / score.change + 1e-6) != Math.floor(was / score.change + 1e-6))) {
                part = now;
                return was = now == DOWN ? score.down : score.parts[now - 1].begins;
            }
            was = heard;
            if (part == DOWN) return heard;
            Stretch on = score.parts[part - 1];
            if (heard >= on.last) was = on.first + (heard - on.last) % (on.last - on.first);
            return was;
        }
    }
}
