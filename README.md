# SkyFly

Client-side Fabric mod for Minecraft 26.3. While you or others sleep through the night, the sun,
moon and stars fly across the sky and reach morning as everyone gets up.

- The server does not need the mod. Fabric API is not needed either.
- Only the sky you see changes, unless you turn on `sleep_in_day`. On the server it stays night until
  everyone gets up.
- The dark overlay is hidden while the sky flies, so you can watch from bed.
- If someone gets up and the night is not skipped, the sky flies back.
- On other servers it starts with the "Sleeping through this night" message. If a server hides or
  rewords that message, the sky flies after the skip instead.
- `/time set day` stays instant.

## Settings

With [Mod Menu](https://modrinth.com/mod/modmenu) installed, open Mods, pick SkyFly and press the settings
button. Changes apply as soon as you leave the screen. Mod Menu is optional.

You can also edit `config/skyfly.properties`, which is created the first time you join a world. Restart
after editing it.

| Setting | Default | Meaning |
| --- | --- | --- |
| `enabled` | `true` | `true` turns the effect on, anything else turns it off |
| `seconds` | `5` | How long the night takes to pass, from 1 to 60. Never under 5 while sleeping |
| `during_sleep` | `true` | `false` waits until everyone has got up |
| `sleep_in_day` | `false` | `true` lets you use beds by day, which takes you to nightfall. Single-player only |

`sleep_in_day` really moves the time in your world. It is ignored on servers and in worlds open to
others. If your file was made by an older version, add the line `sleep_in_day=true` yourself.

## If it does not work

Search `logs/latest.log` for `SkyFly`. It logs a line when you join a world and another for each
time skip it sees.

Report bugs on the [issues page](https://github.com/ADD3M/skyfly/issues). Include your SkyFly, Minecraft
and Fabric Loader versions, whether you were in single-player or on a server, any shaders, and your
`latest.log`. Logs can contain your username and server address, so remove anything private first.

## Building

Needs JDK 25 or newer.

    sh gradlew build

On Windows, use `gradlew.bat build`. The jar appears in `build/libs/`.

## Credits

Idea, direction and testing by ADD3M. Code written with Claude, an AI assistant.
