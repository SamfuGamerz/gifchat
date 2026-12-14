# GIF Chat (Fabric, Minecraft 26.3)

Client-side mod: server par kuch install nahi karna.
Mod wale players ko GIF animate hota dikhta hai; baaki ko "[gif:https://...]" text dikhega.

## Setup
1. JDK 25.  2. klipy.com/developers se free API key.
3. `gradle wrapper --gradle-version 9.6.0` phir `./gradlew build`  (agar Gradle version error de to 9.8.0 try karo)
4. build/libs/gifchat-1.0.0.jar + Fabric API (26.3) ko .minecraft/mods mein daalo.
5. Game ek baar chalao -> config/gifchat.json mein "klipyApiKey" daalo.

## Use
/gif              -> GIF browser (search bar + categories + grid)
/gif goku         -> seedha "goku" search ke saath khulta hai
/gifurl           -> browser "paste link" mode mein
Browser mein: GIF par click = send, mouse wheel / Prev-Next = pages, Enter = search/send link.

## Logo badalna
Apna logo (square PNG, 128x128) in dono jagah replace karo, same naam se:
- src/main/resources/assets/gifchat/textures/gui/logo.png   (GIF screen ke top-left mein dikhta hai)
- src/main/resources/assets/gifchat/icon.png                (Mod Menu / mod list mein dikhta hai)

## Jar bina install kiye banana (GitHub se)
1. github.com par free account -> New repository (naam: gifchat).
2. Is folder ki saari files (".github" folder samet) upload karo.
3. Repo ke "Actions" tab mein "build" chalega (2-3 min). Khatam hone par run kholo -> neeche "Artifacts" -> gifchat-jar download karo.
