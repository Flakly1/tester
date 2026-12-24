MineBounds Advisor 0.2.0 (Minecraft Java 26.4, Fabric)
Shows suggestions on screen. It never clicks, types, moves or sends commands.
Builds on GitHub. Not yet tested in game.

BUILD (needs a computer and JDK 25, from adoptium.net)
  1. Unzip.
  2. Open a terminal in the mbadvisor folder.
  3. Windows:   gradlew.bat build
     Mac/Linux: sh gradlew build
  4. The mod is build/libs/mbadvisor-0.2.0.jar
  If the build fails, send the whole error.

INSTALL
  Install Fabric Loader for 26.4, then put the jar and Fabric API (0.169.4+26.4 or newer for 26.4) in your mods folder.

COMMANDS (handled on your computer only)
  /mb rank H          /mb mine H         /mb prestige 1
  /mb shards 8.05k    /mb gems 44.4k     /mb weight 100
  /mb enchant x mine      (toggles whether it's equipped)
  /mb boost 60 XP booster (0 minutes removes it)
  /mb hide
  /mb record          (start/stop recording)

NEXT STEP: run /mb record, open /enchants and your booster menu, close them,
run /mb record again, and send config/mbadvisor-record.txt.
