# ROYAL RAGE — Unity Android Game Starter

Third-person action game project targeting Android.

## Gameplay systems in this repository
- Third-person camera-relative movement with mobile joystick input support.
- Three-hit melee combo (light, heavy and finisher) with combo timeout.
- Hero Animator bridge that feeds locomotion speed, grounded state and vertical velocity, and triggers attack and dodge states.
- Enemy health plus a two-phase boss with telegraphed area-slam attack.
- Ten-step superpower progression.
- Ability controller, projectile attacks, jump boost, flight toggle, speed boost and teleport.
- Enemy chase/attack AI with an Animator bridge for locomotion and attack triggers; boss has a separate slam trigger.
- Story mission progression with saved active-mission resume and configured power unlock rewards.
- Local progress saving with PlayerPrefs.
- Hero health with timed invulnerability windows and local two-player duel round manager.
- Dodge dash ability with cooldown and brief damage immunity, exposed as a mobile HUD action.
- Mission-specific checkpoint triggers that cannot complete the wrong mission.
- Tracked enemy-defeat objective: the gang-clear mission advances only after all spawned gang enemies and the boss are defeated.
- Configurable enemy max-health initialization, including the boss health refill.
- Runtime ROYAL RAGE main menu, story launch flow, three selectable hero styles and NativeGallery-powered Android/iOS photo picker with saved photo preview.
- Landscape-left orientation and full-screen phone display are enforced at runtime and in Android build settings.
- Procedural Chennai-inspired greybox scene generator with street blocks, storefronts, player, enemy group and three sample mission markers.
- Mobile pause/resume overlay with time-freeze and safe time-scale reset when the HUD unloads.
- Temporary on-screen mobile touch HUD (direction buttons, punch, jump, power, dodge and pause), with hero/boss health bars, boss-defeated state, gang defeat counter, combo readout, timed mission-completion banner and campaign-clear message.
- Prototype street encounter now spawns a high-health boss as the final gang enemy.
- Player photo preview hook (not 3D face mapping).

## Planned powers
1. Super Punch
2. Fire Blast
3. Lightning Strike
4. Super Jump
5. Flight
6. Laser Eyes
7. Energy Blast
8. Super Speed
9. Teleportation
10. Ultimate Rage

## Unity setup
Use Unity 2022.3 LTS or newer. Copy the Assets folder into a Unity 3D project.

1. Create a Player with CharacterController, ThirdPersonHeroController, HeroAnimationDriver, PowerUnlockProgression, HeroCombatController, PowerAbilityController, HeroJumpAbility, HeroSpeedAbility, HeroTeleportAbility, and HeroFlightAbility.
2. Assign the camera transform to the player controller and configure ThirdPersonCamera.
3. Create an attack point child transform and assign it to HeroCombatController.
4. Add EnemyHealth, CharacterController, and EnemyChaseAI to enemy prefabs; assign the player as target.
5. Add MobileGameControls to a scene object and wire joystick/button UI events to its public methods.
6. Assign projectile and particle prefabs to the power controller. Configure layers to prevent the player from hitting themselves.
7. Add StoryMissionManager, author mission entries in the Inspector, and connect mission UI events.
8. Add an Animator and Animator Controller to enemy models. Create float `Speed`, bool `Grounded`, and triggers `Attack` and `BossSlam`; use `Attack` for gang attacks and `BossSlam` for the boss wind-up/slam. The generated greybox enemies have no animation clips by default.
9. Add a humanoid Animator and Animator Controller to the hero model. Create float parameters `Speed` and `VerticalSpeed`, bool `Grounded`, and triggers `Attack`, `Dodge`, `Power`, and `Hit`. Use these parameters in a locomotion blend tree and combat state transitions; the driver sends the gameplay values and triggers.

## Run the greybox prototype
1. Open a Unity 3D project and copy this repository's `Assets/Scripts` folder into it.
2. Create an empty scene object named `PrototypeBootstrap` and attach `RoyalRagePrototypeBootstrap`.
3. Press Play. The main menu appears. Select a hero, optionally import a photo, then choose START GAME to create the Chennai-inspired street, procedural hero, enemy capsules, checkpoints and touch HUD.
4. On desktop use WASD/arrow keys and J to punch; the on-screen POWER button activates the current unlocked ability. On Android, use the on-screen directional and action buttons. Chain punches within the combo window for a stronger third-hit finisher. The final street enemy is a boss: watch its warning flash and move out of slam range.

This is a greybox made from Unity primitives for testing gameplay flow. It is not final art or a detailed Chennai city model.

## Android build
Switch the Unity project to Android in Build Settings, install Android Build Support (SDK, NDK and OpenJDK), set package ID and orientation, then build an APK.

## Current status and limitations
This repository contains gameplay scripts and integration hooks, not a finished playable game. It still needs the actual Unity scene, detailed Chennai-inspired 3D environment, hero/enemy models, authored animation clips and Animator Controller, polished UI prefabs, polished mission presentation, dodge animation/VFX, full mission content, sound, device testing and a Unity Android build. The sample gang-clear objective now counts actual enemy defeats; mission completion is surfaced with a timed HUD banner and campaign-clear message. Full authored mission content and polished UI are still needed. Enemy and boss animation bridge scripts are wired, but actual enemy/boss models, clips and Animator Controllers still need to be supplied. Character selection currently changes the prototype hero material; custom photo import uses NativeGallery and applies the selected image as a material texture preview, not identity-matched 3D face mapping. The menu uses temporary OnGUI controls rather than final polished Canvas UI. No APK is included yet.


## Prototype visual pass (December 2026)
- Street-gang enemies now use procedural humanoid meshes built from Unity primitives, with distinct gang colours and moving limb poses.
- The final boss has a larger armored silhouette, shoulder armor and a glowing chest core; its slam wind-up drives a raised-arm pose.
- Gang attacks drive a short procedural attack pose.
- Hero power activations now emit runtime particle bursts with distinct colours for punch, fire, lightning, laser, energy blast and Ultimate Rage.
- These are lightweight prototype visuals. They are not final authored 3D character assets, motion-capture animations, or production VFX. Unity compilation, play testing and Android APK packaging still need to be completed in a Unity environment.
