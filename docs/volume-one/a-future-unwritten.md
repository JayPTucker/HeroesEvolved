# A Future Unwritten

This expansion introduced deeper trees, shared power reactions, and the original Hourglass Annex rescue. [The Last Signal](the-bunker.md) is the current campaign. What is below is what is left of it: every power's tree has been made again since ([skill trees](../skill-trees.md)), with three of its Cryokinesis techniques kept.

## Build choices and progression

Only one capstone can be learned in a power's build, and a second once the power has Evolved (Level 20); capstones open at Power Level 18. **Respecialize** refunds all purchases and restores the original actions, while retaining earned points and action cooldowns. Taking or dealing damage prevents immediate respecialization; wait ten seconds after combat. The screen shows the server's purchase result rather than assuming a click succeeded.

Discovering each shared reaction for the first time grants two training points to the current power. Training is capped at two extra points per power (one discovery). Discovery flags persist across restart and replay, so repeating an operation or changing a build cannot farm the same reward.

## Its Cryokinesis techniques

- **Rime Loom:** weave a sixteen-block temporary ice path. Suspension Stitch reaches twenty-four blocks and makes ascending stairs when aimed upward. The ice lasts twelve seconds and uses existing terrain restoration.
- **Stillheart Cocoon:** preserve yourself or a friendly creature; players must be teammates or crouching to consent. The occupant cannot act, takes 80% less ordinary damage, and heals when the shell opens. Players are held for three seconds, other creatures for six. Shift targets yourself. Second Spring gives back the health they went in with and six more, and nothing harmful comes out with them. It does not prevent administrative or other invulnerability-bypassing deaths.
- **Brittle Constellation:** four foes share a star. Break one of them out of the ice, and what was in it goes through all four.

## Shared reactions

- **Brittle Fan:** Geokinesis hits a frozen enemy, consumes the frozen setup, and sends ice fragments through a small forward fan behind them.
- **Rime Circuit:** electricity consumes a frozen target's setup to arc to up to three nearby visible enemies.
- **Thermal Shock:** fire meets a frozen enemy. The ice goes to steam all at once, hurts whatever is within three blocks and blinds it for two seconds.
- **Steam Veil:** fire that strikes water, ice or snow raises a cloud for six seconds. Mobs can't pick out anybody inside it.
- **Firestorm:** a flyer's tornado or a runner's whirlwind that goes through a ring of fire catches alight.

Reactions have target limits and a short recovery interval. Secondary reaction hits cannot trigger another reaction recursively. Ordinary PvP, team, and cover rules still apply to the damaging searches.

## The paintings

Precognition, the power that painted these canvases, was removed from the game in November 2026. The bunker's receiver now hands over The Last Signal canvas the first time it records the call. The artwork for the original Annex vision now also depicts the sleepers and hot copper relay of The Last Signal. Copies of the current painting share an identity and update when the sleepers are safe. Older *Unfinished Hour* canvases keep their own map identity and stay as they were last drawn. Artwork sources and provenance are in the [artwork notes](../artwork/README.md).

## Verification

The gameplay suite covers expanded prerequisites, capstone exclusivity, respecialization, bounded circuits, consumed reactions, delayed damage, cocoon restrictions, locked paintings and one-use intention cancellation. The Hourglass Annex itself was retired in December 2026: it can no longer be entered, and anyone a save still leaves inside is brought home on login. The discoveries above are kept.

Useful commands:

```powershell
.\gradlew.bat runGameTestServer --init-script tools/rewind-gametest.init.gradle
.\gradlew.bat runClient --init-script tools/skill-ui-preview.init.gradle
.\tools\verify-effect-geometry.ps1
python tools/verify-skill-content.py
.\gradlew.bat build
```

The preview fixtures and high-resolution artwork sources are excluded from the mod JAR.
