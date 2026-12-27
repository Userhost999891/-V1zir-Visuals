# Third-party notices

Aesthetic Visuals is original work, apart from the components below, which are used under their own licences.

## Bundled in the mod's jar

### MCEF Modern (Browser HUD)
- The Browser HUD runs on **MCEF Modern** (Minecraft Chromium Embedded Framework) by **DimasKama**, bundled
  unmodified inside the mod's jar (Fabric jar-in-jar), so nothing has to be installed separately. Two of its methods
  are changed only while the game runs, by Mixin (its jar stays as it is): the copy of a painted page into the game
  sends only the part that changed, and quitting the game no longer waits without limit for Chromium.
- MCEF was originally created by **montoyo**, then rewritten by the **CinemaMod Group**, then rewritten again as MCEF
  Modern by DimasKama.
- Licence: GNU Lesser General Public License v2.1 (LGPL-2.1). The licence text ships in its jar
  (`LICENSE_mcef-modern`). Source: https://github.com/DimasKama/mcef-modern
- MCEF Modern uses **java-cef** (JCEF, BSD licence) and **jcefmaven** by FriwiDev (Apache License 2.0). For 64-bit
  Windows the mod's jar carries jcefmaven's build of the **Chromium Embedded Framework** for it (`jcef-natives-windows-amd64`,
  unmodified: CEF, BSD licence; Chromium, BSD-style licences, whose notices ship inside that archive), unpacked on
  the first use of the browser; on other systems it is downloaded from jcefmaven's mirrors on first use.

### JLayer
- MP3 decoding for the player's own UI sounds: **JLayer** 1.0.1 (JavaZOOM), LGPL-2.1, bundled unmodified.

## Assets

### Twemoji (emoji in Messages)
- Emoji graphics: **Twemoji**, Copyright 2019 Twitter, Inc and other contributors (now maintained at
  https://github.com/jdecked/twemoji). Licensed under **CC-BY 4.0**: https://creativecommons.org/licenses/by/4.0/
- Changes: the 32 px images were laid out in one atlas (`assets/v1zir/textures/font/emoji.png`), drawn in Messages.

### Emoji data
- Sequences, names and categories from **emoji-data** by Cal Henderson (https://github.com/iamcal/emoji-data), MIT
  licence.
- Shortcodes (Discord-style names such as `:sob:` and `:skull:`) from **emojibase-data** by Miles Johnson
  (https://github.com/milesj/emojibase), MIT licence.

## FFmpeg (video wallpapers)

The mod ships `v1zir/ffmpeg/windows-x86_64/ffmpeg.exe`: **FFmpeg 7.1.5** (https://ffmpeg.org), unchanged, built as a
small static program for 64-bit Windows that only reads video files, licensed under the **GNU Lesser General Public
License, version 2.1 or later** (its text ships as `v1zir/ffmpeg/LICENSE-ffmpeg-LGPL-2.1.txt`). Its source is FFmpeg's
git tag `n7.1.5` (commit `3a0867c2bfda4a4d4309ca1a8cbdc6175e67f587`); `tools/ffmpeg/build.sh` in this repository
configures and builds it exactly so. The mod runs it as a separate program to decode video wallpapers into frames;
it does not link to it, and it can be replaced with any other ffmpeg. FFmpeg is a trademark of Fabrice Bellard,
originator of the FFmpeg project.
- AV1 videos are decoded by **dav1d 1.5.1** (https://code.videolan.org/videolan/dav1d), unchanged, built into that
  ffmpeg.exe: Copyright (c) 2018-2019, VideoLAN and dav1d authors, **BSD 2-Clause licence** (its text ships as
  `v1zir/ffmpeg/LICENSE-dav1d-BSD-2-Clause.txt`). Source: dav1d's git tag `1.5.1` (commit
  `42b2b24fb8819f1ed3643aa9cf2a62f03868e3aa`).

## Code adapted from bkclient

Parts of Aesthetic Visuals are adapted from **bkclient**, Copyright (c) 2026 bkclient, used under its licence, which
allows using, copying, modifying and distributing the project on condition that the copyright notice and the licence
text are included and that modified versions name bkclient as the original author and say that they were changed. The
licence text (in Polish, as published) ships as `LICENSE-bkclient.txt`, in this repository and in the mod's jar.

**These parts were changed**: rewritten for this mod's code, rendering and settings, not copied as they were.

| Part of Aesthetic Visuals | Adapted from bkclient's | Changes |
| --- | --- | --- |
| `util/Tween` (time-based tweens on cubic Bézier curves) | `Animation` and `Easing` | One class; Newton's method with a bisection fallback; only the three curves used. |
| Target HUD styles **Classic** and **Card** | `TargetHud` (its two layouts and their animations) | Drawn with this mod's panels, fonts and theme colours (Glass included); settings renamed; the Aesthetic style is unchanged. |
| **TNT Timer** | `TNTTimer` (the time over lit TNT, sized by distance, with the TNT beside it) | The theme's panel; a fuse bar, colours from white to red and a glow in the last second; TNT minecarts; range, scale and toggles. |
| **Pets** | `Pet` and its render mixin (the animals and variants, following and orbiting, and adding the pet to the frame's entities) | Dog breeds, frog types and rabbit coats; babies; walkers keep to the ground while you jump; a sitting pet stays put until you walk off; placement by side and ahead. |
| **Window Screen** (`module/impl/hud/WindowScreenModule`, `render/window`) | `WindowScreen`, `WindowCapture`, `Win32Input` and `WindowEmbedder`'s window search (the app's window found by its file, drawn into a bitmap by PrintWindow or copied off it, shown on a panel in the world, the aim traced onto it and clicks and moves posted to the app's input window) | The app picked from a list of the apps open; the picture turned to RGBA on the capture thread and handed over without allocating per frame; drawn with this mod's world pipeline, smooth and with rounded corners, in a glass frame with the theme's rim; placed in front of you when turned on; only the window's inside is drawn (a framed window's title bar left out) and clicks are mapped onto the window that takes the input, so framed apps line up too; no Process text setting. Window HUD (`module/impl/hud/WindowHudModule`), the same app on the HUD, enlarged with a click and used with the chat open, the list of apps cut to those with a window Alt+Tab would show, and the game kept in front of an app it clicks, are this mod's own. |
| **Staff List** (`module/impl/hud/StaffListModule`, `BkStaff`, `StaffRanks`) | `StaffList` and `StaffRankMatcher` (staff found on the player list by the rank in their team's prefix, then its suffix, then the listed name; the rank words in Polish, English and Russian, small capitals and the rank glyphs of servers' packs; the name as listed; the rows, their order, limit, colours and animations) | Drawn with this mod's bkclient HUD; no vanish detection (it asks the server about hidden players); what was found is kept until a player's prefix, suffix or listed name changes; a preview only in the HUD editor. |
| **Chunk Animator** (`render/world/ChunkAnimation`) | `ChunkAnimator` and its mixins (a section moved by its own model-view matrix on the game's renderer; on Sodium's, an offset per section in its chunk shader) | Its own code: the time a section comes in is the one the game and Sodium keep for their chunk fade (no times of its own, no uniforms per region); sections that load close by stay still; Rise, Drop and Slide with Smooth, Bounce and Back. |
| Pop Chams style **Cubes** | `PopChams` and `PopCubeParticles` (the cubes' flight, delay, spin and shrinking) | The cubes are cut from the body's own surface (this mod's capture) and lit by how their faces turn; theme or custom colours. |
| Kill Effects **Scatter** and **Gravity** | `BodyDissolveParticles` (the motes, their drift or throw, gravity, bounces and lifetimes) | The motes start at the body's own cells and keep some of their colour; speeds in blocks per second; drawn with this mod's glow. |
| Kill Effects **Dismember** | `DismemberedBody` (the throw, spin, gravity, bounces and friction of the pieces) | The pieces are made of the body's coloured cells (any mob breaks into chunks, a player or mannequin into limbs), lit by how they turn. |
| Kill Effects **Lightning** and **Frag** (the default) | `KillEffects` (its Lightning column), `FragScanRenderer`, `FragEffectParticles` and its Frag sounds and vignette | Drawn with this mod's glow and a shader of its own for the scan (bkclient's was not in its source); the game's own sounds instead of bkclient's; a vignette drawn instead of bkclient's picture. This mod's earlier lightning is now Forked Lightning. |
| **Emotes** | `Emotes`, `EmoteWheelScreen`, `EmoteManager`, `EmoteAnimation` and `EmotePoseApplier` (the wheel, playback, fades, cancelling on movement, keyframe sampling and posing) | The emotes and their keyframes are this mod's own, written in code (bkclient's animation files are not used); the wheel's design (a ring of glass pills round a disc with your player doing the emote pointed at) is this mod's own. |
| Target ESP modes **Souls**, **Circles**, **Ring 2**, **Ghost Orbits**, **Glass Ghosts**, **Ring Band**, **Crystal Ring**, **Cubes** and **Gravity** | `TargetESP`, `TargetCubesRenderer`, `TargetGravityRenderer` and `CrystalRenderer`, ported as they are | Drawn with this mod's glow meshes and the theme's two colours; speeds in seconds instead of per frame; Glass Ghosts and Crystal Ring without bkclient's lens and light post-processing; its texture Marker designs and Frag Scan are not included. |
| **Nametags** | `SimpleNametags`, `NameTagCache`, `NameTagEntry` and `NameTagAnimations` (the pill, its layout, colours, health chip, items with enchantments and durability, their animations) | Drawn on the screen over the world instead of as a billboard in it; this mod's fonts and item drawing; no friends, voice chat icon or server health sources; size by distance is this mod's (bkclient's DistanceScale was not in the source). |
| The HUD's **bkclient** design (the only one): panels, header tabs, rows, badges and animations of **Keybinds**, **Potions**, **Armor** and the Target HUD, the new **Cooldowns**, **World Info** and **Player Info** | `HudTheme`, `HudElement`, `HudList`, `HudHeaderOptions`, `HudValueRow`, `KeyBinds`, `Effects`, `ArmorHud`, `Cooldowns`, `CooldownSnapshot`, `InlineElement`, `InlineValue` and `AnimatedNumber` (the design: sizes, spacing, colours, the joined header, the rows and badges, the rings, the show, hide and row animations) | Only the design is taken: the words, names and time formats on the HUD and its fonts and icons are this mod's own; drawn with this mod's SDF shapes and glass, the joined header a melted shape of this mod's shaders (bkclient's were not in its source), always centred; this mod's modules, settings and HUD editor. |
| The **Dynamic Island** | `DynamicDock`, `IslandStatus`, `DefaultStatus`, `NotificationStatus` and `MusicStatus` (the design: the pill with the clock and connection beside it, the liquid bubble, the notification ring and wash, the music cover, words and equaliser, their sizes and animations) | This mod's events, words, fonts, icons and logo; the pill and bubble are melted shapes of this mod's shaders (bkclient's were not in its source); no docking of HUD elements, lyrics or expanded player; the clock stays white with a shadow; the name shines in the theme's colours (this mod's shader). |
| **Radar** | `RadarHud` (the design: the square with its cross, rings and arrow ahead, the faces with their rims and health bars, the labels, the projection) | This mod's renderer, faces and settings; no friends list (everyone has the red rim). |
| **Chat** (the game's chat as bubbles) | `CustomChat` and `CustomChatModule` (the design: the bubbles, which side and colour, their sizes, entry animation and fade, the scrolling, the input pill and send button) | This mod's fonts, icons and words; the game's own chat lines and text field, drawn anew; the messages' colours kept; closed, the last ten seconds only; no emoji picker or direct messages. |
| **Inventory** (its look) | The design of bkclient's HUD panels (`HudTheme`) | Simpler than bkclient's elements: no header and no slot tiles; the grid, dots, counts and flashes are this mod's (bkclient's InventoryHud was not in its source). |
| **Characters** (turning into one) and the Bedrock model loader (`render/model`) | `CharacterCosmeticRenderer`, `CharacterPose`, `BedrockModel`, `ImportedCosmeticCube`, `BedrockAnimation`, `AnimationVector`, `ProceduralWingPose` and the vertex layout of `CosmeticRenderer` (the geometry and animation parsing, imported boxes and bone tints, texture frames, the posing, the wings' procedural beat, the idle, walk and attack blending, the head following the look, the fit to a player's height, drawing the character in place of the player model without its features) | No emissive or holy parts and no sound cues; drawn through the game's render command queue; the click GUI previews go through the game's entity renderer instead of bkclient's preview renderer; this mod's Characters module and tab. |
| **Model pets** (Big Cat, Capybara, Guinea Pig, Bamboo Panda, Perch, Piggy, Dragon, Owl) | bkclient's pet cosmetics (`CosmeticFeatureRenderer`: the pet at the body's side with its idle animation) | Part of this mod's Pets module and tab; its own size fit, side setting and gentle float. |
| **Cosmetics** from bkclient (hats, wings, backpacks, ears, tails, paws, stockings and animal heads; `render/model/Wearables`, `WearablesFeature`) | `CosmeticCatalog`, `CosmeticEntry`, `CosmeticSlot`, `CosmeticFeatureRenderer` (each slot's and mount's placing on the body, the backpack's room for wings and armour and its giving way to an elytra, the flight and elytra blend of the wings) and `CosmeticRenderer` (the choice of the idle clip, the frames of the Wota wings' texture) | Drawn through the game's render command queue; part of this mod's Cosmetics module and tab, beside its own cosmetics; other players too when the module says so; hats, heads and ears can give way to a helmet; the flight blend eases by time; the tab's cards show each cosmetic through the game's entity renderer instead of bkclient's preview renderer. Melee weapons, emissive and holy parts, cosmetic sounds and the inspect key are not included. |

### Models, textures and animations from bkclient

The **characters** (32 models with their textures and idle, walk and attack animations, in
`assets/v1zir/bedrock/characters` and `assets/v1zir/textures/characters`), the **model pets** (8 models with their
textures and animations, in `assets/v1zir/bedrock/pets` and `assets/v1zir/textures/pets`) and the **cosmetics** (139
items with bkclient's catalog, models, textures and animations, in `assets/v1zir/cosmetics`) are bkclient's files,
Copyright (c) 2026 bkclient, used under its licence (`LICENSE-bkclient.txt`). Changed: renamed and minified (the JSON
written without spaces), the catalog cut to the cosmetics this mod draws (its melee weapons, characters and pets
are elsewhere or not included, and its five backpacks with real brands' logos are left out); the content is as
published.

The **capes** in `assets/v1zir/textures/capes` are pictures from
bkclient's cape folders (`custom` and `team`), Copyright (c) 2026 bkclient, used under its licence. Changed: renamed;
the capes of Mojang and Microsoft, those with real brands' or other clients' logos and bkclient's own animated cape
are left out. They wave on this mod's own cape chain (CapeChain), written to move as bkclient's capes move (with
bkclient's Gravity setting as Cape gravity); keeping the cape from folding and swaying it sideways apart from the rest,
settling on its own, are this mod's own. bkclient's cape code itself is not used (it is the WaveyCapes mod's, by tr7zw, whose licence does not allow putting it in another mod). The characters depict internet meme characters; their names
are shown as they are commonly known.

## Code adapted from LiquidGlassMC

The Glass style's liquid glass is adapted from **LiquidGlassMC** (ReGlass) 1.0.0 by **RedxAx and Okil6**,
used under the **MIT licence**, whose text ships as `LICENSE-LiquidGlassMC.txt`, in this repository and in the mod's
jar. (Its own licence file leaves the copyright line as the template's placeholder; the holders are named as the mod
names its authors.)

| Part of Aesthetic Visuals | Adapted from LiquidGlassMC's | Changes |
| --- | --- | --- |
| The liquid glass of one shape (`shaders/core/gui_reglass.fsh`, `Render2D.reglass`), which the click GUI, the hotbar, the inventories, the widgets, the HUD and the chat are drawn with | `liquid_glass_gui.fsh` (the rounded box's distance and normal, the refraction through a rounded edge with its dispersion, the Fresnel and glare along the rim, the hover light and the growth on hover and focus) with its default settings (`ReGlassConfig`) | One widget per quad in the game's GUI renderer instead of every widget of a screen in one full-screen pass (no melting of neighbouring widgets, no shadows, which it leaves off by default); blended over what is under it; the world behind is this mod's backdrop blur (its quarter-size step) instead of its 12 pixel Gaussian; panes with text on them are frosted in the middle (blurred further, their brightness held where text reads) and the bending edge is narrower on small shapes; joined shapes take their distance and normal from this mod's own outlines. |
| Hover and focus easing (`render/ui/GlassFade`) | `LiquidGlassUniforms` (each widget's hover and focus eased by its box over 0.12 and 0.18 seconds) | Boxes not drawn for a second are forgotten. |
| The Glass style's buttons, sliders, text fields, inventory panel, slots, slot highlight, and the pause menu and inventories leaving the world clear (`gui/custom/CustomUi`, `ScreenMixin`) | `DrawContextMixin`, `SliderWidgetMixin`, `EditBoxMixin`, `SearchBarGlass`, `AbstractContainerScreenMixin`, `ContainerGlass` and `ScreenMixin` (the shapes, sizes, radii and tints of each, the slider's knob cutting its track) | Drawn through this mod's Custom UI with its SDF labels; the slider's track cut in two pieces with square ends instead of a subtracted distance field; the slot highlight fades on this mod's spring; only the pause menu and the inventories this mod restyles leave the world clear; the hotbar and the chat are this mod's own designs drawn with the same glass; no creative tabs, recipe book or loading screen glass. |
