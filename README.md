# Clan KDR Tracker (Fabric, Minecraft 26.3)

Client-side mod for Stray PvP (eu.stray.gg / na.stray.gg). Shows kills / deaths / KDR of YOUR clan members only.

## Get the jar (GitHub)
1. Create a new GitHub repo and upload ALL files from this folder (keep the .github folder).
2. Open the "Actions" tab -> "Build mod jar" -> wait for the green check.
3. Open the finished run -> "Artifacts" -> download kdr-tracker-jar -> unzip -> put kdr-tracker-1.1.0.jar in your mods folder (together with Fabric API 0.160.6+26.3).

## Use
- /kdr gui     - main window: Start War / End War buttons, Leaderboard, History, Best KDR tabs
- /kdr start   - start war (resets stats, detects your clan via /guild who <you>)
- /kdr end     - end war
- /kdr reset, /kdr hud, /kdr status
- /kdr guild <name> - set your clan manually
- /kdr add <nick> / remove <nick> - force a player in/out of your clan list
