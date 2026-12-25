# Item Drop Tweaks

Client-side [Fabric](https://fabricmc.net/) mod for Minecraft **1.21.11**.
Makes dropped items look the way you want: smaller, calmer, tidier. It is
purely visual and never tells you more than vanilla does.

## Features

- **Scale and shadow scaling** — down to half of vanilla, never bigger
- **Spin speed and bobbing** — slow them down or freeze them
  entirely; spin can also go faster
- **Pile spread** — pull the copies closer together
- Purely client-side: works on any server, no gameplay changes, no network
  packets

Every default matches vanilla exactly, so a fresh install changes nothing
until you move a slider.

## Configuration

In game via **Mods → Item Drop Tweaks → ⚙** (requires Mod Menu).
Every setting applies instantly, no restart needed.

| Tab | Group | Options |
|---|---|---|
| General | — | Mod on/off |
| Item Drops | Scale Settings | Scale, scale shadow |
| | Animation Settings | Spin speed, bob speed, bob height |
| | Pile Settings | Copy spread |

Available in **English** and **German** — the screen follows your game
language.

Settings live in `config/itemdroptweaks.json`. Invalid values are clamped
to valid ranges on load, and a broken file falls back to the defaults.

## Fair by design

Size, pile spread, bob height and bob speed only go **down** from vanilla. A
bigger item could stick out next to a door or a narrow wall and give away what
is behind it, so the mod doesn't allow it. The limit also applies to values
typed into the config file. Items never get smaller than half either, tiny drops
would be as good as hidden.

Every setting applies to **all** items alike. There are no names, counts, rules
for single items or enchantments, and drops can't be hidden: all of that would
tell you more about loot on the ground than other players can see. Items never
glow in the dark either.

## Requirements

- Minecraft **1.21.11**
- **Fabric Loader 0.20.1** or newer
- [YetAnotherConfigLib](https://modrinth.com/mod/yacl)
- [Mod Menu](https://modrinth.com/mod/modmenu) *(optional — needed for the
  settings button)*

## License

[Apache License 2.0](LICENSE). The source is open so server admins can
verify the mod does nothing beyond rendering.
