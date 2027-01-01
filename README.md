# Donut Host 0.1 (Fabric, Minecraft 1.21.11)

NOT YET COMPILED OR TESTED. Expect to fix build errors on the first try.

## Build
Online: put this folder in a new GitHub repository (include the .github folder),
open Actions > build > Run workflow, then download "donuthost-jar".
On your PC: install JDK 21 and Gradle 9.5, then run `gradle build`. Jar is in build/libs.

## Install
Install Fabric Loader for 1.21.11, then put Fabric API and the donuthost jar in your mods folder.

## Use
Right Shift opens the menu. Change keys in Options > Controls > Key Binds.

## Auctions
Players pay you with /pay. Each player's payments add up and the highest total wins.
Refund everyone else: Auction tab > Next refund, then press Enter in chat.
Say the rules in chat before you start, including that losers are refunded.

## Stream chat
Viewers type: !join TheirMinecraftName
YouTube: create a "YouTube Data API v3" key in Google Cloud Console. Paste it with your live link. Never show the key on stream.
It is stored as plain text in config/donuthost.json. The free daily quota covers only a few hours of chat.
TikTok: run the TikFinity desktop app (third party, not made by TikTok), connect it to your live, then press Connect.

## Limits
- Client side only: other players do not see the overlay. Announce events in chat yourself.
- The mod never sends chat, gives items or moves money. It only fills in refund commands.
- Chat and /pay message formats are guesses. Check them and edit Chat.java.
- The money total counts only /pay messages, not shop sales or auction house sales.

## DonutSMP rules (rules.donutsmp.net)
Gambling mods are banned, and there is no list of approved mods: use at your own risk.
Never charge an entry fee, and never require a follow, sub or donation to join.
