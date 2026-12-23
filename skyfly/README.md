# SkyFly

Client-side Fabric mod for Minecraft 26.3. While you or others sleep through the night, the sun,
moon and stars fly across the sky and reach morning as everyone gets up.

- The server does not need the mod. Fabric API is not needed either.
- Only the sky you see changes. On the server it stays night until everyone gets up.
- The dark overlay is hidden while the sky flies, so you can watch from bed.
- If someone gets up and the night is not skipped, the sky flies back.
- On other servers it starts with the "Sleeping through this night" message. If a server hides or
  rewords that message, the sky flies after the skip instead.
- `/time set` stays instant.

## Settings

`config/skyfly.properties` is created the first time you join a world. Restart after editing it.

| Setting | Default | Meaning |
| --- | --- | --- |
| `enabled` | `true` | Turns the effect on or off |
| `seconds` | `5` | How long the night takes to pass, from 1 to 60. Never under 5 while sleeping |
| `during_sleep` | `true` | `false` waits until everyone has got up |

## If it does not work

Search `logs/latest.log` for `SkyFly`. It logs a line when you join a world and another for each
time skip it sees.

## Building

Needs JDK 25 or newer.

    ./gradlew build

The jar appears in `build/libs/`.
