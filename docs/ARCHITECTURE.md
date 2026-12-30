# Architecture

## Rule: input expresses intent

Key and mouse callbacks emit `CombatAction`; they do not directly damage entities or start animations. The server-authoritative combat controller validates stamina, state transitions, timing and targets. Animation and camera code observe accepted combat state.

## Planned packages

```text
com.vividmove
├── combat       state machine, combos, stamina and hit validation
├── config       shared config schema and migrations
├── network      semantic client intents and server snapshots
├── platform     Fabric/NeoForge boundary
└── client
    ├── animation  Player Animation Library integration
    ├── input      key mappings and input buffering
    ├── camera     lock-on and camera behavior
    └── hud        stamina, stance and target feedback
```

## Cross-version policy

Do not scatter Minecraft-version checks through combat code. Put changed game APIs behind small adapters under `compat/<minecraft version>` once real implementation begins. Packet payloads and saved configuration need explicit schema versions from the first playable build.

