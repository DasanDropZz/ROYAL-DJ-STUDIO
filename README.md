# ROYAL RAGE — Unity Android Starter

This repository has been repurposed from ROYAL DJ STUDIO into **ROYAL RAGE**.

## Current scope
- Unity 3D Android starter structure.
- Third-person movement and follow camera.
- Basic melee combat and enemy health.
- Power unlock progression for the 10 planned hero powers.
- Player photo selection hook (preview only).

## Planned game
A Chennai-inspired open-world action game with offline Story Mode, 1v1 combat, free roaming, side missions, and progressive superpower unlocks.

### Power progression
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
1. Create a Unity 3D project (Unity 2022.3 LTS or newer).
2. Copy `Assets/Scripts` into the project.
3. Create a Player object with a CharacterController and attach `ThirdPersonHeroController`.
4. Add a camera and attach `ThirdPersonCamera`, assigning the player as target.
5. Add `HeroCombatController` to the player and assign an attack point.
6. Add `EnemyHealth` to enemy objects.
7. Add `PowerUnlockProgression` to the player and connect the UI later.

## Important
This is a starter codebase, **not a finished game or APK**. The photo creator currently selects and previews an image; identity-preserving 3D face mapping, models, animations, Chennai world assets, missions, audio, and final Android build remain to be implemented.
