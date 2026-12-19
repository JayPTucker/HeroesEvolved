# Warning from a future self

Sometimes the present fails to hold. A narrow violet breach flickers behind the owner of Space-Time Manipulation on
quiet, open ground: a future self can only come back through a gift that travels in time. A distant,
broken cry leaks through, with a low thunderclap, before the opening fails.

One Minecraft day later, a larger breach opens behind that same person. Their view turns smoothly toward it for a
moment. Someone wearing their own skin reaches an arm through and calls out a fragmented warning about Sylar and the
Ender Dragon. White beams catch the visitor and drag them back through. The tear pinches shut with a flash and a boom
audible up to ten chunks away. Nearby players can see the breach and the visitor and hear it close, but the words are
for the one they came for: only they see them, in the dialogue box.

It comes once. There is no key to press, reward to collect or choice that can lock the story. The visitor's words are a
clue. The Guide's **Following leads** topic explains how to recognize the encounter without explaining the finale.

| Moment | What happens |
| --- | --- |
| Omen | Three attempts to open a violet seam over roughly four seconds, distant cries and thunder |
| Wait | One Minecraft day (24,000 ticks); sleeping can advance the calendar |
| Arrival | A breach four to six blocks behind its recipient; a brief, smooth turn of their own head |
| Warning | Their double reaches out and says three short, original lines over roughly nine seconds, in the dialogue box, to them alone |
| Withdrawal | Light draws the struggling visitor back; the breach snaps shut at twelve seconds |
| Aftermath | The double, view control and chunk ticket clear; it never comes to this person again |

The world makes its first random selection after two days of running time and looks again each game day after that.
Only the owner of Space-Time Manipulation (awakened, at any Power Level) can be chosen. It waits for a quiet moment to
begin: creative and spectator players, sleepers, passengers, people in water, fire or recent combat, and people in an
awakening, pod or prologue are passed over. The opening needs loaded, unobstructed space behind them. It waits rather
than cutting a hole in terrain, and it requires the Overworld.

The waiting encounter survives death, logout and server restarts. If its recipient is unavailable, busy or unsafe when
it comes due, it waits for a suitable moment. Once it has begun, jumping, being hit or stepping into water doesn't stop
it; leaving does (logging out, dying, walking more than 24 blocks away, leaving the Overworld, another scene taking
you). A warning left before the visitor speaks is played again when they are available; once the first words are
spoken it counts as heard and never comes again. With daylight frozen or turned backward, one day of game ticks also
makes the warning due. An appointment made for someone who doesn't own Space-Time Manipulation (in a world from before
this rule, or whose power has gone) is dropped unheard.

Operators can use **Admin → Story → Future-self warning** to start the omen, play the warning immediately, inspect its
current state, cancel it or reset the record. Cancel consumes the saved encounter so it cannot resume later; reset
permits another natural selection. **Cancel all events** includes waiting recipients who are offline.

The same tools are available under `/heroesevolved futurewarning omen|now|status|cancel|reset <player>` and require
operator permission. A refused start says why: the player doesn't own Space-Time Manipulation, one is already playing,
they are busy or unsafe, or the space behind them is blocked (try standing on dry, open Overworld ground).

Run the gameplay tests with `gradlew.bat runGameTestServer --init-script tools/structure-gametest.init.gradle
-PtestPackages=story/future`. Run the photographed encounter and real admin-button checks with `gradlew.bat runClient
--init-script tools/future-warning-preview.init.gradle`; photographs land in `build/future-warning-preview/screenshots/`.
