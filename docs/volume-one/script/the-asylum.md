# The Asylum: every word of it

Hiro, the two guides and the eight trials.

Taken from the code of commit `73bb94f4`, class by class, in the order the code holds it. Under each class is what it
was for; an *italic* line is the method or list the lines under it came from. `%s` and `…` stand for a name or a number
the game filled in. How the player met all this is in the player pages beside this folder.

## Asylum

The Asylum (Trello #257): where a fighter wakes after spending their last life against the Wither or the End's finale (combat/BossLives.lastLight). A pale place between, in its own dimension, and a trial set by the universe: is this one worthy to go back? Each fallen player gets a wing of their own (tools/draft-asylum.py draws it) with Hiro waiting in it, and eight trials, each shut by a veil of white glass until it is passed:
- the Bells: four bells play a tune; ring it back, three times, longer and faster each time;
- the Lamps: light the five lamps as the west wall shows, though every lever flips its neighbours too;
- the Lit Path: a light runs across a dark floor once and is gone; cross where it went;
- the Leap: a pit from wall to wall and five stones standing in it;
- the Weights: four plates held down at once, the chest one weight short: put down something you carry;
- the Unlit Maze: a new maze for every stay, and blind inside it;
- the Riddle: the one in black asks; a wrong answer earns a wait and a new riddle;
- the Two Doors: two guides, one who always lies, one question between them.

Past the doors Hiro waits by a column of light. Stepping into it sends them home with nothing they were given: no power, no Power Level or Mastery, no skills, class or ranks (unmake); what they carry, they keep, and their lives in both fights are whole again. Powers don't answer in the Asylum (Dampening.dampened) and nothing hurts there. Every answer comes from the stay's seed, so no two wings are alike.

*enter*

- You wake on cold white stone. Nothing hurts. Somewhere ahead, bells are waiting, and seven more trials after them.

*say*

- A Stone From Home
- Hiro
- The One in White
- The One in Black
- Trial one. Listen first, then ring them back. Three times, and more each time.
- Trial two. Look behind you. Each lever flips its neighbours too.
- Trial three. Watch where the light runs. It runs once.
- Trial four. Only the stones. Run at the long ones.
- Trial five. Four plates. The chest is one short; you aren't.
- Trial six. A hand on one wall, and don't let go.
- Trial seven. He has a question for you. Listen to every word.
- Trial eight. One of them always lies. You get one question. Ask it well.
- The bells fall quiet. Listen again.
- The bells answer you. Then they begin again, with more to it.
- The dark lets go of you at the edge where you started.
- The veil melts, and what you put down finds its way back to you.
- The stone gives under you, and you're back at the edge.
- The doorway lets you through. Light ahead, and Hiro beside it.
- You step through and you're back in the room with the two of them. Something about them has changed.
- You open your eyes at home. Whatever woke in you is gone; whatever you carried is still with you.
- %s has left you. Someone else may find it now.
- You're let out of the Asylum as you were.

*weight*

- A Stone From Home

*home*

- You open your eyes at home. Whatever woke in you is gone; whatever you carried is still with you.
- %s has left you. Someone else may find it now.
- You're let out of the Asylum as you were.

*rooms*

- waking (Hiro hasn't spoken)
- I, the Bells
- II, the Lamps
- III, the Lit Path
- IV, the Leap
- V, the Weights
- VI, the Unlit Maze
- VII, the Riddle
- VIII, the Two Doors

## AsylumData

Who is in the Asylum (Trello #257) and how far each has come: a wing of their own (a slot along x), which rooms they have opened, and their puzzles' answers. Kept through restarts, so logging out halfway leaves you where you were.

## AsylumTalk

What is said in the Asylum, in the dialogue box: Hiro (who waits for the fallen and won't pass a trial for them), the one in black (who asks the Riddle), and the two guides at the Two Doors, the one in white and the one in black, one of whom always lies. Every line and every riddle is our own.

*greeting*

- White stone, cool air, no wounds. A man in glasses is watching you as if he has been waiting a long time.
- There you are. Breathe. You're not dead. Not exactly.
- When your last chance ran out, your power went off inside you, all of it at once. Everyone who fought beside you felt it. Then it brought you here.
- You'll have questions.
- Where am I?
- Between. People call it the Asylum. Those who burn too bright come here to cool down.
- Who are you?
- Hiro. I bend time a little, and I turn up where I'm needed. Today that's here.
- Did we win?
- I don't know yet. Nobody here gets to watch. That is one of the rules.
- There is a way back, but it isn't given. Eight trials, one behind each veil. Whatever made this place wants to know if you're worth sending home.
- I can't pass them for you. That rule isn't mine either. I can tell you what I've seen others do.
- And the hard part. Whatever woke in you won't come home with you. No power, no level, no training. You go back as you were before it found you.
- What you carry, you keep. Things are simpler than people.
- The first veil is open. Listen in the next room. I'll be close.

*hint*

- The bells play a tune. Ring it back the same way, and they'll play it again with more to it. Three times.
- Each time they play faster. Lose your place and they play the same tune again once you're still.
- Turn round. The wall behind you shows how the lamps should be.
- But none of these levers keeps to itself. Each flips its own lamp and the ones either side. Think before you pull.
- When you reach the edge, a light will run across that floor once. It doesn't wait, and it doesn't leave a trail for long.
- Only the stones it touched will hold you. Step wrong and you'll be back at the edge to watch it run again.
- There's no floor between here and the far side. Just those stones.
- Run at the long ones. If you fall, the dark lets go of you back here. It's never killed anyone. It only feels like it might.
- Four plates, all held down at once. The chest is one weight short.
- You aren't. Put down something you carry. The room gives back what isn't its own.
- Nobody has ever seen their way through that one. Once you're inside, you won't see much at all.
- Keep a hand on one wall and follow it. It's slow. It works.
- He has a question for you. Go and let him ask it.
- If you're wrong he makes you wait, and then he asks something else. Listen to every word. They mean what they say.
- Two of them and two doors. One of them always tells the truth and the other never does.
- Don't trust the robes. Here an angel lies as easily as a devil. You get one question between them. Ask it well.

*farewell*

- You made it. All eight. Not everyone does.
- Your friends are still out there. They saw the light you made. People will talk about it.
- Out there you start again with only what you carry. Maybe something wakes in you again someday. It has a way of doing that.
- Step into the light when you're ready. I'll stay for the next one.

*not yet*

- Not yet. Your question is waiting further on.
- Not yet. I'll have something to ask you when you get to me.

*after*

- Go on. He's waiting for you by the light.
- You chose well. Or you were lucky. Go on.

*guide*

- Ask, and I will answer. I answer everyone the same way.
- One question. Make it a good one. I've heard all the bad ones.
- You have had your question. The doors are waiting.
- You've had your question. Choose.
- the pale door
- the dark door
- What will you ask?
- Which door leads back?
- Which door would the other one say leads back?
- They would tell you ….
- Do you always tell the truth?
- Then think. I'll be here.
- Take your time. I have all of it.

*asked*

- Every one of me you make, you leave behind you. You laid a line of me all the way here.
- I can be broken without a touch, kept without a hand, and given without letting go of anything.
- I have a bed I never sleep in and a mouth I never feed. I am always leaving, and never gone.
- I am always on my way and I never arrive. The moment I'm here, I go by another name.
- I'm yours only until you share me. Once you do, I belong to everyone.
- I fill a room and take up none of it. I came through every veil with you, and nobody had to open one for me.
- Pour more of me into a room and you see less of it. You walked through me a moment ago.

*riddle*

- Go on, then. I'll be at the doors before you are.
- Sit with being wrong a while. Then come back, and I'll ask you something else.
- Before the doors, a question. Answer it and I'll let you by. Answer it wrong and you wait.

*riddle wait*

- Not yet. You haven't finished being wrong.

## Lines kept in the language file

*asylum title*

- The Last Light

*asylum epigraph*

- Some of us are given three chances. Fewer of us notice when we spend them.

*asylum*

- In the bone room and under the dragon, and nowhere else, Isaac painted three small pale faces at the shoulder of everyone fighting, a few more of them cracked in each canvas. I believe they are chances: that in those two fights each of you is given three and no more, however often you go back. In his other canvases people fall with no faces beside them, so I think a fall anywhere else costs none.
- One canvas shows the third face cracking. The fighter does not simply fall: the gift burns out of them all at once, in a light like the ring round his black sun. It strikes the thing they were fighting, though not enough to end it, and everyone beside them is lit by it and stronger. In the next canvas they are gone from the field.
- Then a room, white and quiet, and the same person waking in it unhurt, while a young man in glasses watches them patiently and does not help. Isaac painted eight panes of glass in that place, each with something behind it: bells, lamps, a path of light, a gap to leap, weights, a maze without light, a riddle, and two doors with a stranger at each. Nothing in that room holds a weapon, and nobody in it is using a gift. He never painted the answers.
- The last canvas of the set shows them walking out of a column of light. Everything they carried is still on their back, and the three faces at their shoulder are whole again, but the gift is gone from them, as if it had never woken. Whatever that place is, it seems to want them to begin again rather than end.
